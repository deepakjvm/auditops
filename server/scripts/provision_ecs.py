#!/usr/bin/env python3
"""Provision AWS ECS Fargate, ECR, and CodeBuild using CloudFormation (Zero ALB)."""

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
    root_dir = server_dir.parent
    client_dir = root_dir / "client"

    # 1. Load RDS & Client configurations
    env_rds = load_env_file(server_dir / ".env.rds")
    env_ecs = load_env_file(server_dir / ".env.ecs")
    env_client = load_env_file(client_dir / ".env.deploy")

    stack_name = os.getenv("STACK_NAME") or env_ecs.get("STACK_NAME", "audit-ops-ecs-stack")
    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_rds.get("AWS_REGION", "ap-south-1")
    aws_profile = os.getenv("AWS_PROFILE") or env_rds.get("AWS_PROFILE", "deepak")
    project_name = os.getenv("PROJECT_NAME") or env_rds.get("PROJECT_NAME", "audit-ops")
    environment = os.getenv("ENVIRONMENT") or env_rds.get("ENVIRONMENT", "production")

    # DB Connection details
    db_host = os.getenv("DB_HOST") or env_rds.get("DB_HOST", "")
    db_port = os.getenv("DB_PORT") or env_rds.get("DB_PORT", "5432")
    db_name = os.getenv("DB_NAME") or env_rds.get("DB_NAME", "adjectus_production")
    db_username = os.getenv("DB_USERNAME") or env_rds.get("DB_USERNAME", "audit_ops_admin")
    db_password = os.getenv("DB_PASSWORD") or env_rds.get("DB_PASSWORD", "")

    # Frontend CORS origin
    cf_domain = env_client.get("CLOUDFRONT_DOMAIN", "")
    frontend_origin = f"https://{cf_domain}" if cf_domain else "*"

    jwt_secret = os.getenv("JWT_SECRET") or env_ecs.get("JWT_SECRET", "")
    mail_host = os.getenv("SPRING_MAIL_HOST") or env_ecs.get("SPRING_MAIL_HOST", "")
    mail_port = os.getenv("SPRING_MAIL_PORT") or env_ecs.get("SPRING_MAIL_PORT", "587")
    mail_username = os.getenv("SPRING_MAIL_USERNAME") or env_ecs.get("SPRING_MAIL_USERNAME", "")
    mail_password = os.getenv("SPRING_MAIL_PASSWORD") or env_ecs.get("SPRING_MAIL_PASSWORD", "")

    vpc_id = os.getenv("VPC_ID") or env_rds.get("VPC_ID", "")
    subnet_ids = os.getenv("SUBNET_IDS") or env_rds.get("SUBNET_IDS", "")

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print("=" * 60)
    print(" Provisioning AWS ECS Fargate (Zero ALB - Direct Public IP)")
    print("=" * 60)
    print(f"Stack Name:      {stack_name}")
    print(f"AWS Region:      {aws_region}")
    print(f"AWS Profile:     {aws_profile}")
    print(f"Database Host:   {db_host}")
    print(f"Frontend Origin: {frontend_origin}")
    print("=" * 60)

    # Verify AWS credentials
    print("Verifying AWS credentials...")
    try:
        run_cmd(aws_base_cmd + ["sts", "get-caller-identity"], capture_output=True)
    except subprocess.CalledProcessError as e:
        print("\nError: Unable to authenticate with AWS.")
        if e.stderr:
            print(e.stderr.strip())
        print("Please authenticate using: aws login")
        sys.exit(1)

    # Detect Default VPC and Subnets if needed
    if not vpc_id:
        print("Detecting default VPC...")
        vpc_id = run_cmd(
            aws_base_cmd + [
                "ec2", "describe-vpcs",
                "--filters", "Name=isDefault,Values=true",
                "--query", "Vpcs[0].VpcId",
                "--output", "text"
            ],
            capture_output=True
        ).stdout.strip()

    if not subnet_ids:
        print(f"Detecting subnets in VPC {vpc_id}...")
        subnets_raw = run_cmd(
            aws_base_cmd + [
                "ec2", "describe-subnets",
                "--filters", f"Name=vpc-id,Values={vpc_id}",
                "--query", "Subnets[*].SubnetId",
                "--output", "text"
            ],
            capture_output=True
        ).stdout.strip()
        subnet_ids = ",".join(subnets_raw.split())

    template_file = server_dir / "deploy" / "ecs-fargate.yml"
    if not template_file.exists():
        print(f"Error: Template file {template_file} not found.")
        sys.exit(1)

    print(f"\nDeploying ECS Fargate CloudFormation stack '{stack_name}'...")
    print("This creates ECR repository, ECS Cluster, and CodeBuild builder (~1-2 mins)...")

    deploy_cmd = aws_base_cmd + [
        "cloudformation", "deploy",
        "--template-file", str(template_file),
        "--stack-name", stack_name,
        "--parameter-overrides",
        f"ProjectName={project_name}",
        f"Environment={environment}",
        f"VpcId={vpc_id}",
        f"SubnetIds={subnet_ids}",
        f"DBHost={db_host}",
        f"DBPort={db_port}",
        f"DBName={db_name}",
        f"DBUsername={db_username}",
        f"DBPassword={db_password}",
        f"FrontendOrigin={frontend_origin}",
        f"JWTSecret={jwt_secret}",
        f"MailHost={mail_host}",
        f"MailPort={mail_port}",
        f"MailUsername={mail_username}",
        f"MailPassword={mail_password}",
        "DesiredCount=0",
        "--capabilities", "CAPABILITY_NAMED_IAM",
        "--no-fail-on-empty-changeset",
    ]
    res = run_cmd(deploy_cmd, check=False)
    if res.returncode != 0:
        print(f"\nCloudFormation deploy failed with exit code {res.returncode}")
        sys.exit(res.returncode)

    print("\nFetching stack outputs...")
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
    outputs_list = json.loads(desc_res.stdout)
    outputs = {item["OutputKey"]: item["OutputValue"] for item in outputs_list}

    ecr_uri = outputs.get("ECRRepositoryUri", "")
    ecs_cluster = outputs.get("ECSClusterName", "")
    ecs_service = outputs.get("ECSServiceName", "")
    codebuild_proj = outputs.get("CodeBuildProjectName", "")
    build_bucket = outputs.get("BuildArtifactsBucketName", "")

    # Save to server/.env.ecs
    ecs_env_file = server_dir / ".env.ecs"
    content = f"""# Auto-generated ECS configuration (Zero ALB)
AWS_PROFILE={aws_profile}
AWS_REGION={aws_region}
STACK_NAME={stack_name}
VPC_ID={vpc_id}
SUBNET_IDS={subnet_ids}
ECR_REPO_URI={ecr_uri}
ECS_CLUSTER={ecs_cluster}
ECS_SERVICE={ecs_service}
CODEBUILD_PROJECT={codebuild_proj}
BUILD_ARTIFACTS_BUCKET={build_bucket}
"""
    with open(ecs_env_file, "w", encoding="utf-8") as f:
        f.write(content)
    os.chmod(ecs_env_file, 0o600)

    print("\n" + "=" * 60)
    print(" ECS Fargate Infrastructure Ready (Zero ALB)!")
    print("=" * 60)
    print(f"ECR Repository:   {ecr_uri}")
    print(f"ECS Cluster:      {ecs_cluster}")
    print(f"ECS Service:      {ecs_service}")
    print(f"CodeBuild Project:{codebuild_proj}")
    print(f"Artifacts Bucket: {build_bucket}")
    print("=" * 60)
    print(f"Configuration saved to: {ecs_env_file}")


if __name__ == "__main__":
    main()
