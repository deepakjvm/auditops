#!/usr/bin/env python3
"""Manage RDS PostgreSQL state: pause, stop, resume, start, status, snapshot."""

import os
import sys
import subprocess
from datetime import datetime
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

    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_rds.get("AWS_REGION", "ap-south-1")
    aws_profile = os.getenv("AWS_PROFILE") or env_rds.get("AWS_PROFILE", "deepak")
    db_instance_id = os.getenv("DB_INSTANCE_IDENTIFIER") or env_rds.get("DB_INSTANCE_IDENTIFIER", "audit-ops-production-postgres")

    action = sys.argv[1] if len(sys.argv) > 1 else "status"

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    if action in ("pause", "stop"):
        verb = "Pausing" if action == "pause" else "Stopping"
        print(f"{verb} RDS instance '{db_instance_id}'...")
        res = run_cmd(
            aws_base_cmd + [
                "rds", "stop-db-instance",
                "--db-instance-identifier", db_instance_id,
                "--query", "DBInstance.[DBInstanceIdentifier,DBInstanceStatus]",
                "--output", "table"
            ],
            check=False,
        )
        if res.returncode == 0:
            print("\nInstance is stopping. Compute charges ($0.0176/hr) are now paused!")
            print("You only pay for the 20GB storage (~$2.30/month or ~$0.07/day).")
            print("To wake it back up: ./deploy-rds.py resume (or start)")
        else:
            print(f"\nFailed to {action} RDS instance '{db_instance_id}'. Check status: ./deploy-rds.py status")
            sys.exit(res.returncode)

    elif action in ("resume", "unpause", "start"):
        verb = "Resuming" if action in ("resume", "unpause") else "Starting"
        print(f"{verb} RDS instance '{db_instance_id}'...")
        res = run_cmd(
            aws_base_cmd + [
                "rds", "start-db-instance",
                "--db-instance-identifier", db_instance_id,
                "--query", "DBInstance.[DBInstanceIdentifier,DBInstanceStatus]",
                "--output", "table"
            ],
            check=False,
        )
        if res.returncode == 0:
            print("\nInstance is starting up. It will be accessible again in ~1-2 minutes.")
        else:
            print(f"\nFailed to {action} RDS instance '{db_instance_id}'. Check status: ./deploy-rds.py status")
            sys.exit(res.returncode)

    elif action in ("status", "info"):
        print(f"Checking RDS instance '{db_instance_id}' status...")
        res = run_cmd(
            aws_base_cmd + [
                "rds", "describe-db-instances",
                "--db-instance-identifier", db_instance_id,
                "--query", "DBInstances[0].[DBInstanceIdentifier,DBInstanceStatus,Endpoint.Address,Endpoint.Port]",
                "--output", "table"
            ],
            check=False,
        )
        if res.returncode != 0:
            print(f"Instance '{db_instance_id}' not found or error occurred.")

    elif action == "snapshot":
        default_snap = f"audit-ops-postgres-snapshot-{datetime.now().strftime('%Y%m%d-%H%M%S')}"
        snapshot_name = sys.argv[2] if len(sys.argv) > 2 else default_snap
        print(f"Creating manual snapshot '{snapshot_name}' for '{db_instance_id}'...")
        res = run_cmd(
            aws_base_cmd + [
                "rds", "create-db-snapshot",
                "--db-instance-identifier", db_instance_id,
                "--db-snapshot-identifier", snapshot_name,
                "--query", "DBSnapshot.[DBSnapshotIdentifier,Status]",
                "--output", "table"
            ],
            check=False,
        )
        if res.returncode == 0:
            print("Snapshot creation initiated. Snapshots cost only ~$0.095/GB/month (~$0.05/mo for a test DB).")
        else:
            print(f"\nFailed to create snapshot for '{db_instance_id}'.")
            sys.exit(res.returncode)

    else:
        print("Usage: manage_rds.py [pause|stop|resume|start|status|snapshot [name]]")
        sys.exit(1)


if __name__ == "__main__":
    main()
