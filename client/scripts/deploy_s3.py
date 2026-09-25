#!/usr/bin/env python3
"""Build and deploy React SPA to AWS S3 and CloudFront."""

import os
import sys
import shutil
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


def run_cmd(cmd: list, check: bool = True, capture_output: bool = False, env: dict = None, cwd: Path = None) -> subprocess.CompletedProcess:
    return subprocess.run(
        cmd,
        check=check,
        text=True,
        capture_output=capture_output,
        env=env,
        cwd=cwd,
    )


def main():
    script_dir = Path(__file__).resolve().parent
    client_dir = script_dir.parent

    # 1. Load deployment and environment files
    env_deploy = load_env_file(client_dir / ".env.deploy")
    env_prod = load_env_file(client_dir / ".env.production")
    env_local = load_env_file(client_dir / ".env")

    aws_profile = os.getenv("AWS_PROFILE") or env_deploy.get("AWS_PROFILE", "deepak")
    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_deploy.get("AWS_REGION", "ap-south-1")
    stack_name = os.getenv("STACK_NAME") or env_deploy.get("STACK_NAME", "silver-frontend-stack")
    vite_api_url = (
        os.getenv("VITE_API_URL")
        or env_deploy.get("VITE_API_URL")
        or env_prod.get("VITE_API_URL")
        or env_local.get("VITE_API_URL")
        or ""
    )

    s3_bucket = os.getenv("S3_BUCKET") or env_deploy.get("S3_BUCKET", "")
    cf_dist_id = os.getenv("CLOUDFRONT_DISTRIBUTION_ID") or env_deploy.get("CLOUDFRONT_DISTRIBUTION_ID", "")
    cf_domain = os.getenv("CLOUDFRONT_DOMAIN") or env_deploy.get("CLOUDFRONT_DOMAIN", "")

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print("=" * 60)
    print(" Deploying React Client to S3 & CloudFront (Python)")
    print("=" * 60)
    print(f"AWS Profile: {aws_profile}")
    print(f"AWS Region:  {aws_region}")

    # 2. Check AWS credentials
    print("Verifying AWS credentials...")
    try:
        run_cmd(aws_base_cmd + ["sts", "get-caller-identity"], capture_output=True)
    except subprocess.CalledProcessError as e:
        print("\nError: AWS credentials not found or expired.")
        if e.stderr:
            print(e.stderr.strip())
        print("Please authenticate using: aws login (or aws sso login)")
        sys.exit(1)

    # 3. Resolve S3 Bucket and CloudFront Distribution
    if not s3_bucket or not cf_dist_id:
        print(f"Resolving resources from CloudFormation stack '{stack_name}'...")
        try:
            desc_res = run_cmd(
                aws_base_cmd + [
                    "cloudformation", "describe-stacks",
                    "--stack-name", stack_name,
                    "--query", "Stacks[0].Outputs",
                    "--output", "json"
                ],
                capture_output=True
            )
            import json
            outputs = json.loads(desc_res.stdout)
            for item in outputs:
                if item["OutputKey"] == "S3BucketName":
                    s3_bucket = item["OutputValue"]
                elif item["OutputKey"] == "CloudFrontDistributionId":
                    cf_dist_id = item["OutputValue"]
                elif item["OutputKey"] == "CloudFrontDomainName":
                    cf_domain = item["OutputValue"]
        except Exception:
            print(f"\nError: CloudFormation stack '{stack_name}' not found.")
            print("Please provision infrastructure first using:")
            print("  python3 scripts/provision_infra.py (or ./deploy-client.py infra)")
            sys.exit(1)

    print(f"Target S3 Bucket:          s3://{s3_bucket}")
    print(f"Target CloudFront Dist ID: {cf_dist_id}")
    print(f"Target Backend API URL:    {vite_api_url if vite_api_url else '(Default / relative / fallback)'}")
    print("=" * 60)

    # 4. Build React Application
    print("\nBuilding React Application for production...")
    build_env = os.environ.copy()
    build_env["VITE_BASE_PATH"] = "/"
    if vite_api_url:
        build_env["VITE_API_URL"] = vite_api_url

    pkg_manager = "pnpm" if shutil.which("pnpm") else "npm"
    build_cmd = [pkg_manager, "run", "demo:build"]
    build_res = run_cmd(build_cmd, check=False, env=build_env, cwd=client_dir)
    if build_res.returncode != 0:
        print("\nBuild failed!")
        sys.exit(build_res.returncode)

    dist_dir = client_dir / "dist"
    index_html = dist_dir / "index.html"
    if not index_html.exists():
        print(f"Error: Build output {index_html} not found!")
        sys.exit(1)
    print("Build successful.")

    # 5. Sync to S3 with optimized cache headers
    print(f"\nUploading files to S3 bucket: s3://{s3_bucket}...")

    # Phase 5a: Sync hashed assets with 1-year immutable cache
    print("-> Syncing hashed assets (Cache-Control: max-age=31536000, immutable)...")
    sync_assets_cmd = aws_base_cmd + [
        "s3", "sync",
        str(dist_dir),
        f"s3://{s3_bucket}/",
        "--delete",
        "--exclude", "*.html",
        "--exclude", "sw.js",
        "--exclude", "workbox-*.js",
        "--exclude", "manifest.webmanifest",
        "--cache-control", "public, max-age=31536000, immutable",
    ]
    run_cmd(sync_assets_cmd)

    # Phase 5b: Sync entry points, HTML, and service worker files with no-cache
    print("-> Syncing HTML, Service Worker, and Manifest (Cache-Control: max-age=0, must-revalidate)...")
    sync_entry_cmd = aws_base_cmd + [
        "s3", "sync",
        str(dist_dir),
        f"s3://{s3_bucket}/",
        "--exclude", "*",
        "--include", "*.html",
        "--include", "sw.js",
        "--include", "workbox-*.js",
        "--include", "manifest.webmanifest",
        "--cache-control", "public, max-age=0, must-revalidate",
    ]
    run_cmd(sync_entry_cmd)
    print("S3 sync complete.")

    # 6. Invalidate CloudFront Cache
    print("\nCreating CloudFront cache invalidation...")
    inval_res = run_cmd(
        aws_base_cmd + [
            "cloudfront", "create-invalidation",
            "--distribution-id", cf_dist_id,
            "--paths", "/*",
            "--query", "Invalidation.Id",
            "--output", "text"
        ],
        capture_output=True
    )
    invalidation_id = inval_res.stdout.strip()
    print(f"Invalidation created (ID: {invalidation_id}).")

    # 7. Print Summary
    print("\n" + "=" * 60)
    print(" Deployment Successfully Completed!")
    print("=" * 60)
    if cf_domain:
        print(f"Live URL: https://{cf_domain}")
    print("=" * 60)


if __name__ == "__main__":
    main()
