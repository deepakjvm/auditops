#!/usr/bin/env python3
"""Build container, push to ECR, and deploy to AWS ECS Fargate (Zero ALB)."""

import os
import sys
import time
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
        capture_output=True
    )
    return eni_res.stdout.strip()


def main():
    script_dir = Path(__file__).resolve().parent
    server_dir = script_dir.parent
    root_dir = server_dir.parent
    client_dir = root_dir / "client"

    env_ecs = load_env_file(server_dir / ".env.ecs")

    ecs_cluster = os.getenv("ECS_CLUSTER") or env_ecs.get("ECS_CLUSTER")
    ecs_service = os.getenv("ECS_SERVICE") or env_ecs.get("ECS_SERVICE")

    # 1. Provision if .env.ecs is missing or stack not deployed
    if not ecs_cluster or not ecs_service:
        print("ECS configuration not found. Running provision_ecs.py first...")
        provision_res = subprocess.run([sys.executable, str(script_dir / "provision_ecs.py")])
        if provision_res.returncode != 0:
            print("Provisioning failed.")
            sys.exit(provision_res.returncode)
        env_ecs = load_env_file(server_dir / ".env.ecs")
        ecs_cluster = os.getenv("ECS_CLUSTER") or env_ecs.get("ECS_CLUSTER")
        ecs_service = os.getenv("ECS_SERVICE") or env_ecs.get("ECS_SERVICE")

    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_ecs.get("AWS_REGION", "ap-south-1")
    aws_profile = os.getenv("AWS_PROFILE") if os.getenv("AWS_PROFILE") is not None else env_ecs.get("AWS_PROFILE", "")

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print("=" * 60)
    print(" Deploying Spring Boot Backend to ECS Fargate (Zero ALB)")
    print("=" * 60)
    print(f"Cluster:  {ecs_cluster}")
    print(f"Service:  {ecs_service}")
    print("=" * 60)

    # 2. Build and push Docker image
    print("\nStep 1/2: Building & pushing Docker container to ECR...")
    build_res = subprocess.run([sys.executable, str(script_dir / "build_image.py")])
    if build_res.returncode != 0:
        print("\nImage build/push failed.")
        sys.exit(build_res.returncode)

    # 3. Update ECS service with force-new-deployment
    print("\nStep 2/2: Updating ECS Fargate service...")
    run_cmd(
        aws_base_cmd + [
            "ecs", "update-service",
            "--cluster", ecs_cluster,
            "--service", ecs_service,
            "--desired-count", "1",
            "--force-new-deployment",
            "--query", "service.[serviceName,status,desiredCount,runningCount]",
            "--output", "table"
        ]
    )

    print("\nDeployment triggered on ECS.")
    print("Waiting for ECS service deployment to settle...")

    for attempt in range(36):
        time.sleep(10)
        desc_res = run_cmd(
            aws_base_cmd + [
                "ecs", "describe-services",
                "--cluster", ecs_cluster,
                "--services", ecs_service,
                "--query", "services[0].[length(deployments),runningCount]",
                "--output", "text"
            ],
            capture_output=True
        )
        parts = desc_res.stdout.strip().split()
        dep_count = int(parts[0]) if len(parts) > 0 and parts[0].isdigit() else 2
        running_count = int(parts[1]) if len(parts) > 1 and parts[1].isdigit() else 0
        print(f"[{(attempt + 1) * 10}s] Active deployments: {dep_count}, Running tasks: {running_count}")
        if dep_count == 1 and running_count >= 1:
            print("✓ Deployment complete! Service has settled.")
            break

    print("Discovering active Fargate task Public IP...")
    public_ip = ""
    for attempt in range(12):
        public_ip = get_task_public_ip(aws_base_cmd, ecs_cluster, ecs_service)
        if public_ip and public_ip != "None":
            print(f"Discovered Task Public IP: {public_ip}")
            break
        time.sleep(5)

    backend_api_url = f"http://{public_ip}:8080/api" if public_ip else "Pending (check with ./deploy-backend.py status)"
    health_url = f"http://{public_ip}:8080/actuator/health" if public_ip else ""

    # Update server/.env.ecs with discovered IP
    if public_ip:
        ecs_env_file = server_dir / ".env.ecs"
        existing = ecs_env_file.read_text(encoding="utf-8") if ecs_env_file.exists() else ""
        lines = [line for line in existing.splitlines() if not line.startswith("PUBLIC_IP=") and not line.startswith("BACKEND_API_URL=")]
        lines.append(f"PUBLIC_IP={public_ip}")
        lines.append(f"BACKEND_API_URL={backend_api_url}")
        ecs_env_file.write_text("\n".join(lines) + "\n", encoding="utf-8")

        # Sync CloudFront distribution so /api/* routes securely via HTTPS (Zero ALB)
        sync_cloudfront(public_ip, aws_region, aws_profile)

        # Set relative /api URL for frontend (immune to backend IP changes)
        if client_dir.exists():
            client_env_file = client_dir / ".env.deploy"
            if client_env_file.exists():
                client_content = client_env_file.read_text(encoding="utf-8")
                new_lines = []
                for line in client_content.splitlines():
                    if line.startswith("VITE_API_URL=") or line.startswith("# VITE_API_URL="):
                        new_lines.append("VITE_API_URL=/api")
                    else:
                        new_lines.append(line)
                client_env_file.write_text("\n".join(new_lines) + "\n", encoding="utf-8")

    client_env = load_env_file(client_dir / ".env.deploy")
    cf_domain = client_env.get("CLOUDFRONT_DOMAIN", "")

    print("\n" + "=" * 60)
    print(" Backend Deployment Successfully Finished!")
    print("=" * 60)
    if public_ip:
        print(f"Direct Task IP:       {public_ip}:8080")
        if cf_domain:
            print(f"Secure HTTPS API:     https://{cf_domain}/api")
        print(f"Direct Health Check:  {health_url}")
        print(f"Direct API (HTTP):    {backend_api_url}")
        print(f"Swagger / OpenAPI:    http://{public_ip}:8080/swagger-ui/index.html")
    else:
        print("Task is still launching. Run: ./deploy-backend.py status to get the IP.")
    print("=" * 60)
    print("\nNext step: If you haven't deployed the frontend yet, run:")
    print("  ./deploy-client.py deploy")


if __name__ == "__main__":
    main()
