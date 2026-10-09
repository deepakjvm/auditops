#!/usr/bin/env python3
"""Check status of AWS S3 & CloudFront Frontend deployment."""

import json
import os
import subprocess
import sys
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


def run_cmd(cmd: list, check: bool = False, capture_output: bool = True) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, check=check, text=True, capture_output=capture_output)


def main():
    script_dir = Path(__file__).resolve().parent
    client_dir = script_dir.parent

    env_deploy = load_env_file(client_dir / ".env.deploy")

    stack_name = os.getenv("STACK_NAME") or env_deploy.get("STACK_NAME", "audit-ops-frontend-stack")
    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_deploy.get("AWS_REGION", "ap-south-1")
    aws_profile = os.getenv("AWS_PROFILE") if os.getenv("AWS_PROFILE") is not None else env_deploy.get("AWS_PROFILE", "")

    s3_bucket = os.getenv("S3_BUCKET") or env_deploy.get("S3_BUCKET", "")
    cf_dist_id = os.getenv("CLOUDFRONT_DISTRIBUTION_ID") or env_deploy.get("CLOUDFRONT_DISTRIBUTION_ID", "")
    cf_domain = os.getenv("CLOUDFRONT_DOMAIN") or env_deploy.get("CLOUDFRONT_DOMAIN", "")
    vite_api_url = os.getenv("VITE_API_URL") or env_deploy.get("VITE_API_URL", "")

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print("=" * 65)
    print(" AWS S3 & CloudFront Frontend Deployment Status")
    print("=" * 65)

    # 1. Verify AWS Identity
    caller_res = run_cmd(aws_base_cmd + ["sts", "get-caller-identity", "--output", "json"])
    if caller_res.returncode != 0:
        print("[!] AWS session inactive or expired.")
        if "expired" in caller_res.stderr.lower():
            print("    Run 'aws login' to re-authenticate with AWS.")
        else:
            print(f"    Details: {caller_res.stderr.strip()}")
        print("-" * 65)
        print("Locally Cached Configuration (.env.deploy):")
        print(f"  Stack Name:      {stack_name}")
        print(f"  S3 Bucket:       {s3_bucket or '(Not provisioned)'}")
        print(f"  CloudFront ID:   {cf_dist_id or '(Not provisioned)'}")
        print(f"  CloudFront Domain: {cf_domain or '(Not provisioned)'}")
        print(f"  Vite API URL:    {vite_api_url or '(Not set)'}")
        print("=" * 65)
        sys.exit(0)

    identity = json.loads(caller_res.stdout)
    print(f"AWS Account:      {identity.get('Account')}")
    print(f"AWS Region:       {aws_region}")
    print(f"Caller Identity:  {identity.get('Arn')}")
    print("-" * 65)

    # 2. Check CloudFormation Stack
    cf_stack_res = run_cmd(
        aws_base_cmd + [
            "cloudformation", "describe-stacks",
            "--stack-name", stack_name,
            "--output", "json"
        ]
    )

    stack_status = "NOT_FOUND"
    if cf_stack_res.returncode == 0:
        stacks_data = json.loads(cf_stack_res.stdout).get("Stacks", [])
        if stacks_data:
            stack_info = stacks_data[0]
            stack_status = stack_info.get("StackStatus", "UNKNOWN")
            outputs = {o["OutputKey"]: o["OutputValue"] for o in stack_info.get("Outputs", [])}
            s3_bucket = s3_bucket or outputs.get("S3BucketName", "")
            cf_dist_id = cf_dist_id or outputs.get("CloudFrontDistributionId", "")
            cf_domain = cf_domain or outputs.get("CloudFrontDomainName", "")

    print(f"CloudFormation Stack:  {stack_name}")
    print(f"Stack Status:          {stack_status}")

    # 3. Check S3 Bucket
    print("-" * 65)
    if s3_bucket:
        print(f"S3 Hosting Bucket:     s3://{s3_bucket}")
        # Check index.html in S3
        index_res = run_cmd(aws_base_cmd + ["s3", "ls", f"s3://{s3_bucket}/index.html"])
        if index_res.returncode == 0 and index_res.stdout.strip():
            print(f"  ✓ Latest Deployment: {index_res.stdout.strip()}")
        else:
            print("  [!] Bucket empty or index.html not yet uploaded.")
    else:
        print("S3 Hosting Bucket:     (None provisioned - run ./deploy-client.py infra)")

    # 4. Check CloudFront Distribution
    print("-" * 65)
    if cf_dist_id:
        print(f"CloudFront Distribution: {cf_dist_id}")
        dist_res = run_cmd(
            aws_base_cmd + [
                "cloudfront", "get-distribution",
                "--id", cf_dist_id,
                "--output", "json"
            ]
        )

        if dist_res.returncode == 0:
            dist_data = json.loads(dist_res.stdout).get("Distribution", {})
            status = dist_data.get("Status", "Unknown")
            domain = dist_data.get("DomainName", cf_domain)
            enabled = dist_data.get("DistributionConfig", {}).get("Enabled", False)

            # Check if /api/* behavior routes to backend
            behaviors = dist_data.get("DistributionConfig", {}).get("CacheBehaviors", {}).get("Items", [])
            has_api_origin = any(b.get("PathPattern") == "/api/*" for b in behaviors)

            print(f"  ✓ Distribution Status: {status} (Enabled: {enabled})")
            print(f"  ✓ Live Frontend URL:   https://{domain}")
            if has_api_origin:
                print(f"  ✓ Backend API Proxy:   https://{domain}/api (Routed via CloudFront)")
            else:
                print("  [i] Backend API Proxy:   Not attached yet (syncs automatically via ./deploy-backend.py)")

            # Check latest invalidation
            inval_res = run_cmd(
                aws_base_cmd + [
                    "cloudfront", "list-invalidations",
                    "--distribution-id", cf_dist_id,
                    "--max-items", "1",
                    "--output", "json"
                ]
            )
            if inval_res.returncode == 0 and inval_res.stdout.strip():
                try:
                    invals = json.loads(inval_res.stdout).get("InvalidationList", {}).get("Items", [])
                    if invals:
                        latest_inv = invals[0]
                        print(f"  ✓ Latest Invalidation: {latest_inv.get('Id')} ({latest_inv.get('Status')}) @ {latest_inv.get('CreateTime')}")
                except Exception:
                    pass
        else:
            print(f"  [!] Unable to query distribution: {dist_res.stderr.strip()}")
    else:
        print("CloudFront Distribution: (None provisioned - run ./deploy-client.py infra)")

    print("=" * 65)


if __name__ == "__main__":
    main()
