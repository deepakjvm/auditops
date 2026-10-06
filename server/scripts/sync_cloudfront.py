#!/usr/bin/env python3
"""Sync CloudFront distribution to proxy /api/* to the ECS Fargate task (Zero ALB, Pure HTTPS)."""

import json
import os
import socket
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


def run_cmd(cmd: list, check: bool = True, capture_output: bool = False) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, check=check, text=True, capture_output=capture_output)


def get_backend_domain(public_ip: str, aws_region: str) -> str:
    """Resolve or construct the public EC2 DNS hostname for an IPv4 address."""
    try:
        host, _, _ = socket.gethostbyaddr(public_ip)
        if host and "compute.amazonaws.com" in host:
            return host
    except Exception:
        pass
    ip_dashed = public_ip.replace(".", "-")
    return f"ec2-{ip_dashed}.{aws_region}.compute.amazonaws.com"


def sync_cloudfront(public_ip: str, aws_region: str = None, aws_profile: str = None) -> bool:
    server_dir = Path(__file__).resolve().parent.parent
    root_dir = server_dir.parent
    client_env_file = root_dir / "client" / ".env.deploy"

    client_env = load_env_file(client_env_file)
    aws_region = aws_region or os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or client_env.get("AWS_REGION", "ap-south-1")
    if aws_profile is None:
        aws_profile = os.getenv("AWS_PROFILE") or client_env.get("AWS_PROFILE", "")

    dist_id = os.getenv("CLOUDFRONT_DISTRIBUTION_ID") or client_env.get("CLOUDFRONT_DISTRIBUTION_ID")
    if not dist_id:
        print("Note: CLOUDFRONT_DISTRIBUTION_ID not found in client/.env.deploy or environment. Skipping CloudFront sync.")
        return False

    backend_domain = get_backend_domain(public_ip, aws_region)
    origin_id = "ECSBackendOrigin"

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print(f"\nChecking CloudFront distribution {dist_id} for backend origin...")
    print(f"Target Backend Host: {backend_domain}:8080")

    # 1. Fetch current distribution config
    get_res = run_cmd(
        aws_base_cmd + ["cloudfront", "get-distribution-config", "--id", dist_id],
        check=False,
        capture_output=True
    )
    if get_res.returncode != 0:
        print(f"Warning: Could not fetch CloudFront distribution config: {get_res.stderr.strip()}")
        return False

    data = json.loads(get_res.stdout)
    etag = data["ETag"]
    config = data["DistributionConfig"]

    # 2. Check if already configured
    existing_origin = next((o for o in config["Origins"].get("Items", []) if o.get("Id") == origin_id), None)
    has_api_behavior = any(b.get("PathPattern") == "/api/*" for b in config.get("CacheBehaviors", {}).get("Items", []))

    if existing_origin and existing_origin.get("DomainName") == backend_domain and has_api_behavior:
        print(f"CloudFront {dist_id} is already configured to route /api/* to {backend_domain}:8080.")
        return True

    print(f"Updating CloudFront distribution {dist_id} with backend origin '{backend_domain}'...")

    # 3. Add or update Origin
    backend_origin = {
        "Id": origin_id,
        "DomainName": backend_domain,
        "OriginPath": "",
        "CustomHeaders": {"Quantity": 0},
        "CustomOriginConfig": {
            "HTTPPort": 8080,
            "HTTPSPort": 443,
            "OriginProtocolPolicy": "http-only",
            "OriginSslProtocols": {
                "Quantity": 1,
                "Items": ["TLSv1.2"]
            },
            "OriginReadTimeout": 30,
            "OriginKeepaliveTimeout": 5
        },
        "ConnectionAttempts": 3,
        "ConnectionTimeout": 10,
        "OriginShield": {"Enabled": False}
    }

    origins = [o for o in config["Origins"].get("Items", []) if o.get("Id") != origin_id]
    origins.append(backend_origin)
    config["Origins"]["Items"] = origins
    config["Origins"]["Quantity"] = len(origins)

    # 4. Add or update CacheBehavior for /api/*
    api_behavior = {
        "PathPattern": "/api/*",
        "TargetOriginId": origin_id,
        "TrustedSigners": {"Enabled": False, "Quantity": 0},
        "TrustedKeyGroups": {"Enabled": False, "Quantity": 0},
        "ViewerProtocolPolicy": "redirect-to-https",
        "AllowedMethods": {
            "Quantity": 7,
            "Items": ["GET", "HEAD", "OPTIONS", "PUT", "POST", "PATCH", "DELETE"],
            "CachedMethods": {
                "Quantity": 3,
                "Items": ["GET", "HEAD", "OPTIONS"]
            }
        },
        "SmoothStreaming": False,
        "Compress": True,
        "LambdaFunctionAssociations": {"Quantity": 0},
        "FunctionAssociations": {"Quantity": 0},
        "FieldLevelEncryptionId": "",
        "CachePolicyId": "4135ea2d-6df8-44a3-9df3-4b5a84be39ad",       # Managed-CachingDisabled
        "OriginRequestPolicyId": "b689b0a8-53d0-40ab-baf2-68738e2966ac"  # Managed-AllViewerExceptHostHeader
    }

    behaviors = [b for b in config.get("CacheBehaviors", {}).get("Items", []) if b.get("PathPattern") != "/api/*"]
    behaviors.append(api_behavior)
    config["CacheBehaviors"] = {
        "Quantity": len(behaviors),
        "Items": behaviors
    }

    # 5. Remove custom error responses 403 & 404 to avoid masking API error responses
    config["CustomErrorResponses"] = {"Quantity": 0}

    # Write temporary file
    temp_file = Path("/tmp/cf_sync_config.json")
    with open(temp_file, "w", encoding="utf-8") as f:
        json.dump(config, f, indent=2)

    update_res = run_cmd(
        aws_base_cmd + [
            "cloudfront", "update-distribution",
            "--id", dist_id,
            "--distribution-config", f"file://{temp_file}",
            "--if-match", etag,
            "--query", "Distribution.Status",
            "--output", "text"
        ],
        check=False,
        capture_output=True
    )

    if update_res.returncode != 0:
        print(f"Warning: CloudFront distribution update failed:\n{update_res.stderr.strip()}")
        return False

    print(f"CloudFront distribution update submitted (Status: {update_res.stdout.strip()}).")
    print(f"Requests to https://{client_env.get('CLOUDFRONT_DOMAIN', dist_id)}/api/* will route to {backend_domain}:8080.")
    return True


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("Usage: sync_cloudfront.py <PUBLIC_IP> [AWS_REGION] [AWS_PROFILE]")
        sys.exit(1)
    ip = sys.argv[1]
    region = sys.argv[2] if len(sys.argv) > 2 else (os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or "ap-south-1")
    prof = sys.argv[3] if len(sys.argv) > 3 else os.getenv("AWS_PROFILE", "")
    sync_cloudfront(ip, region, prof)
