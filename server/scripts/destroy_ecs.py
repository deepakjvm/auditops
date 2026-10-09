#!/usr/bin/env python3
"""Teardown ECS Fargate, ALB, and related infrastructure created by CloudFormation."""

import os
import sys
import subprocess
from pathlib import Path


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


def main():
    script_dir = Path(__file__).resolve().parent
    server_dir = script_dir.parent

    env_ecs = load_env_file(server_dir / ".env.ecs")

    stack_name = os.getenv("STACK_NAME") or env_ecs.get("STACK_NAME", "audit-ops-ecs-stack")
    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_ecs.get("AWS_REGION", "ap-south-1")
    aws_profile = os.getenv("AWS_PROFILE") or env_ecs.get("AWS_PROFILE", "deepak")
    artifacts_bucket = env_ecs.get("BUILD_ARTIFACTS_BUCKET", "")
    ecr_repo_name = "audit-ops-backend"

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print("=" * 60)
    print(" Tearing Down AWS ECS Fargate & ALB Infrastructure (Python)")
    print("=" * 60)
    print(f"Stack Name: {stack_name}")
    print(f"AWS Region: {aws_region}")
    print("=" * 60)

    # Check if stack exists
    check_res = run_cmd(
        aws_base_cmd + ["cloudformation", "describe-stacks", "--stack-name", stack_name],
        check=False,
        capture_output=True,
    )
    if check_res.returncode != 0:
        print(f"Stack '{stack_name}' does not exist or has already been deleted.")
        sys.exit(0)

    # 1. Empty artifacts S3 bucket
    if artifacts_bucket:
        print(f"Emptying artifacts bucket: s3://{artifacts_bucket}...")
        run_cmd(aws_base_cmd + ["s3", "rm", f"s3://{artifacts_bucket}", "--recursive"], check=False)

    # 2. Delete ECR images so ECR repo deletion won't fail
    print(f"Deleting images from ECR repository '{ecr_repo_name}'...")
    try:
        image_ids_res = run_cmd(
            aws_base_cmd + [
                "ecr", "list-images",
                "--repository-name", ecr_repo_name,
                "--query", "imageIds[*]",
                "--output", "json"
            ],
            check=False,
            capture_output=True
        )
        if image_ids_res.returncode == 0 and image_ids_res.stdout.strip() not in ("[]", ""):
            run_cmd(
                aws_base_cmd + [
                    "ecr", "batch-delete-image",
                    "--repository-name", ecr_repo_name,
                    "--image-ids", image_ids_res.stdout.strip()
                ],
                check=False
            )
    except Exception as e:
        print(f"Note on ECR cleanup: {e}")

    # 3. Delete CloudFormation stack
    print(f"\nDeleting CloudFormation stack '{stack_name}' (deletes ALB, ECS service, cluster)...")
    run_cmd(aws_base_cmd + ["cloudformation", "delete-stack", "--stack-name", stack_name])

    print("Waiting for stack deletion to complete (takes ~3 to 5 minutes)...")
    run_cmd(aws_base_cmd + ["cloudformation", "wait", "stack-delete-complete", "--stack-name", stack_name])

    # Clean up .env.ecs
    env_ecs_file = server_dir / ".env.ecs"
    if env_ecs_file.exists():
        env_ecs_file.unlink()
        print(f"Removed {env_ecs_file}")

    print("\n" + "=" * 60)
    print(" ECS Backend Teardown Complete! Stack deleted.")
    print(" Zero AWS ECS/ALB resources remain. Costs stopped.")
    print("=" * 60)


if __name__ == "__main__":
    main()
