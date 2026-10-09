#!/usr/bin/env python3
"""Provision AWS S3 & CloudFront Infrastructure using CloudFormation."""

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


def run_cmd(cmd: list, check: bool = True, capture_output: bool = False, env: dict = None) -> subprocess.CompletedProcess:
    return subprocess.run(
        cmd,
        check=check,
        text=True,
        capture_output=capture_output,
        env=env,
    )


def main():
    script_dir = Path(__file__).resolve().parent
    client_dir = script_dir.parent

    # Load from .env.deploy if present
    env_deploy = load_env_file(client_dir / ".env.deploy")

    stack_name = os.getenv("STACK_NAME") or env_deploy.get("STACK_NAME", "audit-ops-frontend-stack")
    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_deploy.get("AWS_REGION", "ap-south-1")
    aws_profile = os.getenv("AWS_PROFILE") or env_deploy.get("AWS_PROFILE", "deepak")
    project_name = os.getenv("PROJECT_NAME") or env_deploy.get("PROJECT_NAME", "audit-ops-frontend")
    environment = os.getenv("ENVIRONMENT") or env_deploy.get("ENVIRONMENT", "production")
    vite_api_url = os.getenv("VITE_API_URL") or env_deploy.get("VITE_API_URL", "")

    print("=" * 60)
    print(" Provisioning AWS S3 & CloudFront Infrastructure (Python)")
    print("=" * 60)
    print(f"Stack Name:   {stack_name}")
    print(f"Project Name: {project_name}")
    print(f"Environment:  {environment}")
    print(f"AWS Region:   {aws_region}")
    print(f"AWS Profile:  {aws_profile}")
    print("=" * 60)

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print("Verifying AWS credentials...")
    try:
        ident_res = run_cmd(aws_base_cmd + ["sts", "get-caller-identity", "--query", "Account", "--output", "text"], capture_output=True)
        account_id = ident_res.stdout.strip()
        print(f"Authenticated as AWS Account: {account_id}")
    except subprocess.CalledProcessError as e:
        print("\nError: Unable to authenticate with AWS CLI.")
        if e.stderr:
            print(e.stderr.strip())
        print("Please authenticate using: aws login (or aws sso login)")
        sys.exit(1)

    template_file = client_dir / "deploy" / "cloudformation.yml"
    if not template_file.exists():
        print(f"Error: CloudFormation template not found at {template_file}")
        sys.exit(1)

    print(f"\nDeploying CloudFormation stack '{stack_name}'...")
    deploy_cmd = aws_base_cmd + [
        "cloudformation",
        "deploy",
        "--template-file",
        str(template_file),
        "--stack-name",
        stack_name,
        "--parameter-overrides",
        f"ProjectName={project_name}",
        f"Environment={environment}",
        "--capabilities",
        "CAPABILITY_IAM",
        "--no-fail-on-empty-changeset",
    ]
    res = run_cmd(deploy_cmd, check=False)
    if res.returncode != 0:
        print(f"CloudFormation deployment failed with exit code {res.returncode}")
        sys.exit(res.returncode)

    print("\nFetching stack outputs...")
    s3_bucket = run_cmd(
        aws_base_cmd + [
            "cloudformation", "describe-stacks",
            "--stack-name", stack_name,
            "--query", "Stacks[0].Outputs[?OutputKey=='S3BucketName'].OutputValue",
            "--output", "text"
        ],
        capture_output=True
    ).stdout.strip()

    cf_dist_id = run_cmd(
        aws_base_cmd + [
            "cloudformation", "describe-stacks",
            "--stack-name", stack_name,
            "--query", "Stacks[0].Outputs[?OutputKey=='CloudFrontDistributionId'].OutputValue",
            "--output", "text"
        ],
        capture_output=True
    ).stdout.strip()

    cf_domain = run_cmd(
        aws_base_cmd + [
            "cloudformation", "describe-stacks",
            "--stack-name", stack_name,
            "--query", "Stacks[0].Outputs[?OutputKey=='CloudFrontDomainName'].OutputValue",
            "--output", "text"
        ],
        capture_output=True
    ).stdout.strip()

    website_url = f"https://{cf_domain}"

    print("\n" + "=" * 60)
    print(" Infrastructure Provisioned Successfully!")
    print("=" * 60)
    print(f"S3 Bucket:                  {s3_bucket}")
    print(f"CloudFront Distribution ID: {cf_dist_id}")
    print(f"CloudFront Domain:          {cf_domain}")
    print(f"Website URL:                {website_url}")
    print("=" * 60)

    # Save to .env.deploy
    deploy_env_file = client_dir / ".env.deploy"
    env_content = f"""# Auto-generated deployment configuration
AWS_PROFILE={aws_profile}
AWS_REGION={aws_region}
STACK_NAME={stack_name}
PROJECT_NAME={project_name}
ENVIRONMENT={environment}
S3_BUCKET={s3_bucket}
CLOUDFRONT_DISTRIBUTION_ID={cf_dist_id}
CLOUDFRONT_DOMAIN={cf_domain}
# Set your backend API URL if known:
{f'VITE_API_URL={vite_api_url}' if vite_api_url else '# VITE_API_URL=https://api.yourdomain.com/api'}
"""
    with open(deploy_env_file, "w", encoding="utf-8") as f:
        f.write(env_content)

    print(f"\nSaved configuration to {deploy_env_file}")
    print("You can now build and deploy using: python3 scripts/deploy_s3.py (or ./deploy-client.py deploy)")


if __name__ == "__main__":
    main()
