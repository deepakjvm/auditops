#!/usr/bin/env python3
"""Provision AWS RDS PostgreSQL database using CloudFormation."""

import os
import sys
import secrets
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
    project_name = os.getenv("PROJECT_NAME") or env_rds.get("PROJECT_NAME", "audit-ops")
    environment = os.getenv("ENVIRONMENT") or env_rds.get("ENVIRONMENT", "production")
    db_name = os.getenv("DB_NAME") or env_rds.get("DB_NAME", "adjectus_production")
    db_username = os.getenv("DB_USERNAME") or env_rds.get("DB_USERNAME", "audit_ops_admin")
    db_password = os.getenv("DB_PASSWORD") or env_rds.get("DB_PASSWORD", "")
    db_instance_class = os.getenv("DB_INSTANCE_CLASS") or env_rds.get("DB_INSTANCE_CLASS", "db.t4g.micro")
    postgres_version = os.getenv("POSTGRES_VERSION") or env_rds.get("POSTGRES_VERSION", "16.12")
    allowed_cidr = os.getenv("ALLOWED_CIDR") or env_rds.get("ALLOWED_CIDR", "0.0.0.0/0")
    vpc_id = os.getenv("VPC_ID") or env_rds.get("VPC_ID", "")
    subnet_ids = os.getenv("SUBNET_IDS") or env_rds.get("SUBNET_IDS", "")

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print("=" * 60)
    print(" Provisioning AWS RDS PostgreSQL Database (Python)")
    print("=" * 60)
    print(f"Stack Name:        {stack_name}")
    print(f"AWS Region:        {aws_region}")
    print(f"AWS Profile:       {aws_profile}")
    print(f"Database Name:     {db_name}")
    print(f"Master Username:   {db_username}")
    print(f"Instance Class:    {db_instance_class} (Free Tier Eligible)")
    print(f"Engine Version:    PostgreSQL {postgres_version}")
    print(f"Public Access:     Allowed from {allowed_cidr}")
    print("=" * 60)

    # 1. Verify credentials
    print("Verifying AWS credentials...")
    try:
        ident_res = run_cmd(aws_base_cmd + ["sts", "get-caller-identity", "--query", "Account", "--output", "text"], capture_output=True)
        print(f"Authenticated as AWS Account: {ident_res.stdout.strip()}")
    except subprocess.CalledProcessError as e:
        print("\nError: Unable to authenticate with AWS.")
        if e.stderr:
            print(e.stderr.strip())
        print("Please authenticate using: aws login (or aws sso login)")
        sys.exit(1)

    # 2. Generate secure DB password if not provided
    if not db_password:
        print("Generating secure master database password...")
        db_password = secrets.token_hex(12)

    # 3. Detect Default VPC
    if not vpc_id:
        print("Detecting default VPC...")
        vpc_res = run_cmd(
            aws_base_cmd + [
                "ec2", "describe-vpcs",
                "--filters", "Name=isDefault,Values=true",
                "--query", "Vpcs[0].VpcId",
                "--output", "text"
            ],
            capture_output=True
        )
        vpc_id = vpc_res.stdout.strip()
        if not vpc_id or vpc_id == "None":
            print(f"Error: No default VPC found in region {aws_region}.")
            sys.exit(1)
    print(f"Using VPC: {vpc_id}")

    # 4. Detect Subnets
    if not subnet_ids:
        print(f"Detecting subnets in VPC {vpc_id}...")
        subnets_res = run_cmd(
            aws_base_cmd + [
                "ec2", "describe-subnets",
                "--filters", f"Name=vpc-id,Values={vpc_id}",
                "--query", "Subnets[*].SubnetId",
                "--output", "text"
            ],
            capture_output=True
        )
        subnets = subnets_res.stdout.split()
        if not subnets:
            print(f"Error: No subnets found for VPC {vpc_id}.")
            sys.exit(1)
        subnet_ids = ",".join(subnets)
    print(f"Using Subnet IDs: {subnet_ids}")

    template_file = server_dir / "deploy" / "rds-postgres.yml"
    if not template_file.exists():
        print(f"Error: Template file {template_file} not found.")
        sys.exit(1)

    print(f"\nDeploying RDS PostgreSQL stack '{stack_name}'...")
    print("Note: RDS instance creation typically takes ~5 to 8 minutes...")
    deploy_cmd = aws_base_cmd + [
        "cloudformation", "deploy",
        "--template-file", str(template_file),
        "--stack-name", stack_name,
        "--parameter-overrides",
        f"ProjectName={project_name}",
        f"Environment={environment}",
        f"DBName={db_name}",
        f"DBUsername={db_username}",
        f"DBPassword={db_password}",
        f"DBInstanceClass={db_instance_class}",
        f"PostgresVersion={postgres_version}",
        f"VpcId={vpc_id}",
        f"SubnetIds={subnet_ids}",
        f"AllowedCidr={allowed_cidr}",
        "--capabilities", "CAPABILITY_IAM",
        "--no-fail-on-empty-changeset",
    ]
    res = run_cmd(deploy_cmd, check=False)
    if res.returncode != 0:
        print(f"CloudFormation deployment failed with code {res.returncode}")
        sys.exit(res.returncode)

    print("\nFetching RDS stack outputs...")
    db_endpoint = run_cmd(
        aws_base_cmd + [
            "cloudformation", "describe-stacks",
            "--stack-name", stack_name,
            "--query", "Stacks[0].Outputs[?OutputKey=='DBEndpointAddress'].OutputValue",
            "--output", "text"
        ],
        capture_output=True
    ).stdout.strip()

    db_port = run_cmd(
        aws_base_cmd + [
            "cloudformation", "describe-stacks",
            "--stack-name", stack_name,
            "--query", "Stacks[0].Outputs[?OutputKey=='DBEndpointPort'].OutputValue",
            "--output", "text"
        ],
        capture_output=True
    ).stdout.strip()

    jdbc_url = run_cmd(
        aws_base_cmd + [
            "cloudformation", "describe-stacks",
            "--stack-name", stack_name,
            "--query", "Stacks[0].Outputs[?OutputKey=='JDBCConnectionString'].OutputValue",
            "--output", "text"
        ],
        capture_output=True
    ).stdout.strip()

    # Save to server/.env.rds
    rds_env_file = server_dir / ".env.rds"
    content = f"""# Auto-generated RDS configuration
AWS_PROFILE={aws_profile}
AWS_REGION={aws_region}
STACK_NAME={stack_name}
VPC_ID={vpc_id}
SUBNET_IDS={subnet_ids}
DB_HOST={db_endpoint}
DB_PORT={db_port}
DB_NAME={db_name}
DB_USERNAME={db_username}
DB_PASSWORD={db_password}
SPRING_DATASOURCE_URL={jdbc_url}
SPRING_DATASOURCE_USERNAME={db_username}
SPRING_DATASOURCE_PASSWORD={db_password}
"""
    with open(rds_env_file, "w", encoding="utf-8") as f:
        f.write(content)
    os.chmod(rds_env_file, 0o600)

    print("\n" + "=" * 60)
    print(" RDS PostgreSQL Database Ready!")
    print("=" * 60)
    print(f"Endpoint (Host): {db_endpoint}")
    print(f"Port:            {db_port}")
    print(f"Database:        {db_name}")
    print(f"Username:        {db_username}")
    print(f"Password:        {db_password}")
    print(f"JDBC URL:        {jdbc_url}")
    print("=" * 60)
    print(f"Saved credentials securely to: {rds_env_file}")
    print("\nDirect psql connection string:")
    print(f'  psql "postgresql://{db_username}:{db_password}@{db_endpoint}:{db_port}/{db_name}"')
    print("\nTo run Spring Boot locally against RDS:")
    print(f'  export DB_HOST="{db_endpoint}"')
    print(f'  export DB_PORT="{db_port}"')
    print(f'  export DB_NAME="{db_name}"')
    print(f'  export DB_USERNAME="{db_username}"')
    print(f'  export DB_PASSWORD="{db_password}"')
    print("  mvn spring-boot:run")
    print("=" * 60)


if __name__ == "__main__":
    main()
