#!/usr/bin/env python3
"""Teardown S3 & CloudFront infrastructure created by CloudFormation."""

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
            val = val.strip().strip("'\"")
            env_vars[key.strip()] = val
    return env_vars


def run_cmd(cmd: list, check: bool = True, capture_output: bool = False) -> subprocess.CompletedProcess:
    return subprocess.run(
        cmd,
        check=check,
        text=True,
        capture_output=capture_output,
    )


def main():
    script_dir = Path(__file__).resolve().parent
    client_dir = script_dir.parent

    env_deploy = load_env_file(client_dir / ".env.deploy")

    stack_name = os.getenv("STACK_NAME") or env_deploy.get("STACK_NAME", "audit-ops-frontend-stack")
    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_deploy.get("AWS_REGION", "ap-south-1")
    aws_profile = os.getenv("AWS_PROFILE") or env_deploy.get("AWS_PROFILE", "deepak")

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print("=" * 60)
    print(" Tearing Down S3 & CloudFront Infrastructure (Python)")
    print("=" * 60)
    print(f"Stack Name:  {stack_name}")
    print(f"AWS Region:  {aws_region}")
    print(f"AWS Profile: {aws_profile}")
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

    # Fetch S3 bucket name
    bucket_res = run_cmd(
        aws_base_cmd + [
            "cloudformation", "describe-stacks",
            "--stack-name", stack_name,
            "--query", "Stacks[0].Outputs[?OutputKey=='S3BucketName'].OutputValue",
            "--output", "text"
        ],
        check=False,
        capture_output=True,
    )
    s3_bucket = bucket_res.stdout.strip()

    if s3_bucket and s3_bucket != "None":
        print(f"Emptying S3 bucket: s3://{s3_bucket}...")
        run_cmd(aws_base_cmd + ["s3", "rm", f"s3://{s3_bucket}", "--recursive"], check=False)

    print(f"Deleting CloudFormation stack: {stack_name}...")
    run_cmd(aws_base_cmd + ["cloudformation", "delete-stack", "--stack-name", stack_name])

    print("Waiting for stack deletion to complete (CloudFront disabling & deletion takes ~3-5 mins)...")
    run_cmd(aws_base_cmd + ["cloudformation", "wait", "stack-delete-complete", "--stack-name", stack_name])

    deploy_env_file = client_dir / ".env.deploy"
    if deploy_env_file.exists():
        deploy_env_file.unlink()
        print(f"Removed {deploy_env_file}")

    print("\n" + "=" * 60)
    print(" Teardown Complete! All frontend resources have been deleted.")
    print(" Zero AWS resources remain for this frontend.")
    print("=" * 60)


if __name__ == "__main__":
    main()
