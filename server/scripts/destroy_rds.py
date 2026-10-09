#!/usr/bin/env python3
"""Teardown RDS PostgreSQL stack created by CloudFormation."""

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

    env_rds = load_env_file(server_dir / ".env.rds")

    stack_name = os.getenv("STACK_NAME") or env_rds.get("STACK_NAME", "audit-ops-rds-stack")
    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_rds.get("AWS_REGION", "ap-south-1")
    aws_profile = os.getenv("AWS_PROFILE") or env_rds.get("AWS_PROFILE", "deepak")

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print("=" * 60)
    print(" Tearing Down RDS PostgreSQL Infrastructure (Python)")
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

    print(f"Deleting CloudFormation stack: {stack_name}...")
    run_cmd(aws_base_cmd + ["cloudformation", "delete-stack", "--stack-name", stack_name])

    print("Waiting for RDS instance deletion (takes ~3 to 5 minutes)...")
    run_cmd(aws_base_cmd + ["cloudformation", "wait", "stack-delete-complete", "--stack-name", stack_name])

    env_rds_file = server_dir / ".env.rds"
    if env_rds_file.exists():
        env_rds_file.unlink()
        print(f"Removed {env_rds_file}")

    print("\n" + "=" * 60)
    print(" RDS Teardown Complete! Stack deleted.")
    print(" Zero AWS RDS resources remain. Costs stopped.")
    print("=" * 60)


if __name__ == "__main__":
    main()
