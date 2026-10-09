#!/usr/bin/env python3
"""Manage ECS service: pause, stop, resume, start, status, logs (Zero ALB)."""

import os
import sys
import subprocess
from pathlib import Path

from sync_cloudfront import sync_cloudfront


def load_env_file(filepath: Path) -> dict:
    env_vars = {}
    if not filepath.exists():
        return env_vars
    with open(filepath, "r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            key, val = line.split("=", 1)
            env_vars[key.strip()] = val.strip().strip("'\"")
    return env_vars


def run_cmd(cmd: list, check: bool = True, capture_output: bool = False) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, check=check, text=True, capture_output=capture_output)


def get_task_public_ip(aws_base_cmd: list, cluster: str, service: str) -> str:
    """Find the public IPv4 of the running Fargate task."""
    tasks_res = run_cmd(
        aws_base_cmd + [
            "ecs", "list-tasks",
            "--cluster", cluster,
            "--service-name", service,
            "--query", "taskArns[0]",
            "--output", "text"
        ],
        check=False,
        capture_output=True
    )
    task_arn = tasks_res.stdout.strip()
    if not task_arn or task_arn == "None":
        return ""

    desc_res = run_cmd(
        aws_base_cmd + [
            "ecs", "describe-tasks",
            "--cluster", cluster,
            "--tasks", task_arn,
            "--query", "tasks[0].attachments[0].details[?name=='networkInterfaceId'].value",
            "--output", "text"
        ],
        check=False,
        capture_output=True
    )
    eni_id = desc_res.stdout.strip()
    if not eni_id or eni_id == "None":
        return ""

    eni_res = run_cmd(
        aws_base_cmd + [
            "ec2", "describe-network-interfaces",
            "--network-interface-ids", eni_id,
            "--query", "NetworkInterfaces[0].Association.PublicIp",
            "--output", "text"
        ],
        check=False,
        capture_output=True
    )
    return eni_res.stdout.strip()


def main():
    script_dir = Path(__file__).resolve().parent
    server_dir = script_dir.parent

    env_ecs = load_env_file(server_dir / ".env.ecs")

    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_ecs.get("AWS_REGION", "ap-south-1")
    aws_profile = os.getenv("AWS_PROFILE") or env_ecs.get("AWS_PROFILE", "deepak")
    ecs_cluster = os.getenv("ECS_CLUSTER") or env_ecs.get("ECS_CLUSTER", "audit-ops-backend-cluster")
    ecs_service = os.getenv("ECS_SERVICE") or env_ecs.get("ECS_SERVICE", "audit-ops-backend-service")

    action = sys.argv[1] if len(sys.argv) > 1 else "status"

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    if action in ("pause", "stop"):
        verb = "Pausing" if action == "pause" else "Stopping"
        print(f"{verb} all ECS Fargate tasks for service '{ecs_service}' (scaling to 0)...")
        run_cmd(
            aws_base_cmd + [
                "ecs", "update-service",
                "--cluster", ecs_cluster,
                "--service", ecs_service,
                "--desired-count", "0",
                "--query", "service.[serviceName,desiredCount,runningCount]",
                "--output", "table"
            ]
        )
        print("\nTasks scaled to 0. Fargate compute charges are now paused ($0.00)!")
        print("To resume: ./deploy-backend.py resume (or start)")

    elif action in ("resume", "unpause", "start"):
        verb = "Resuming" if action in ("resume", "unpause") else "Starting"
        print(f"{verb} ECS Fargate task for service '{ecs_service}' (scaling to 1)...")
        run_cmd(
            aws_base_cmd + [
                "ecs", "update-service",
                "--cluster", ecs_cluster,
                "--service", ecs_service,
                "--desired-count", "1",
                "--query", "service.[serviceName,desiredCount,runningCount]",
                "--output", "table"
            ]
        )
        print("\nTask requested. Container will boot and obtain a public IP in ~1-2 minutes.")
        print("Run: ./deploy-backend.py status to get the new public IP address.")

    elif action in ("status", "info"):
        print("=" * 60)
        print(f" ECS Fargate Service Status: {ecs_service} (Zero ALB)")
        print("=" * 60)

        public_ip = get_task_public_ip(aws_base_cmd, ecs_cluster, ecs_service)
        if public_ip and public_ip != "None":
            print(f"Direct Public IP:    {public_ip}")
            print(f"Health Check:        http://{public_ip}:8080/actuator/health")
            print(f"Direct API (HTTP):   http://{public_ip}:8080/api")

            # Update server/.env.ecs
            ecs_env_file = server_dir / ".env.ecs"
            if ecs_env_file.exists():
                existing = ecs_env_file.read_text(encoding="utf-8")
                lines = [line for line in existing.splitlines() if not line.startswith("PUBLIC_IP=") and not line.startswith("BACKEND_API_URL=")]
                lines.append(f"PUBLIC_IP={public_ip}")
                lines.append(f"BACKEND_API_URL=http://{public_ip}:8080/api")
                ecs_env_file.write_text("\n".join(lines) + "\n", encoding="utf-8")

            # Sync CloudFront reverse proxy (/api/*)
            sync_cloudfront(public_ip, aws_region, aws_profile)

            # Ensure client/.env.deploy points to relative /api
            client_dir = server_dir.parent / "client"
            client_env_file = client_dir / ".env.deploy"
            cf_domain = ""
            if client_env_file.exists():
                client_content = client_env_file.read_text(encoding="utf-8")
                new_lines = []
                for line in client_content.splitlines():
                    if line.startswith("CLOUDFRONT_DOMAIN="):
                        cf_domain = line.split("=", 1)[1].strip()
                    if line.startswith("VITE_API_URL=") or line.startswith("# VITE_API_URL="):
                        new_lines.append("VITE_API_URL=/api")
                    else:
                        new_lines.append(line)
                client_env_file.write_text("\n".join(new_lines) + "\n", encoding="utf-8")

            if cf_domain:
                print(f"Secure HTTPS API:    https://{cf_domain}/api")
        else:
            print("Direct Public IP:    (No active running task. Scale to 1 with ./deploy-backend.py start)")
        print("-" * 60)

        run_cmd(
            aws_base_cmd + [
                "ecs", "describe-services",
                "--cluster", ecs_cluster,
                "--services", ecs_service,
                "--query", "services[0].[serviceName,status,desiredCount,runningCount,pendingCount]",
                "--output", "table"
            ],
            check=False
        )

        print("\nRunning Tasks:")
        run_cmd(
            aws_base_cmd + [
                "ecs", "list-tasks",
                "--cluster", ecs_cluster,
                "--service-name", ecs_service,
                "--output", "table"
            ],
            check=False
        )

    elif action == "logs":
        log_group = f"/ecs/audit-ops-backend"
        print(f"Fetching latest logs from CloudWatch group '{log_group}'...")
        run_cmd(
            aws_base_cmd + [
                "logs", "tail", log_group,
                "--follow"
            ],
            check=False
        )

    else:
        print("Usage: manage_ecs.py [pause|stop|resume|start|status|logs]")
        sys.exit(1)


if __name__ == "__main__":
    main()
