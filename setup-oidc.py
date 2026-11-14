#!/usr/bin/env python3
"""One-time setup for AWS IAM OpenID Connect (OIDC) and Role for GitHub Actions CI/CD."""

import json
import re
import subprocess
import sys


def run_cmd(cmd: list, check: bool = True, capture_output: bool = True) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, check=check, text=True, capture_output=capture_output)


def get_git_repo() -> str:
    """Extract owner/repo from git remote origin."""
    try:
        res = run_cmd(["git", "config", "--get", "remote.origin.url"])
        url = res.stdout.strip()
        # Handles git@github.com:owner/repo.git or https://github.com/owner/repo.git
        match = re.search(r"github\.com[:/]([^/]+/[^/.]+?)(?:\.git)?$", url)
        if match:
            return match.group(1)
    except Exception:
        pass
    return "deepakjvm/auditops"


def main():
    print("=" * 65)
    print(" AWS IAM OIDC Trust Setup for GitHub Actions")
    print("=" * 65)

    # 1. Check AWS identity and session
    print("\n[1/4] Verifying AWS session...")
    try:
        identity_res = run_cmd(["aws", "sts", "get-caller-identity"])
        identity = json.loads(identity_res.stdout)
        account_id = identity["Account"]
        caller_arn = identity["Arn"]
        print(f"  ✓ Connected to AWS Account: {account_id}")
        print(f"  ✓ Authenticated Identity:   {caller_arn}")
    except subprocess.CalledProcessError as e:
        print("\n[!] Error: Unable to authenticate with AWS.")
        if "expired" in (e.stderr or e.stdout).lower():
            print("    Your AWS session has expired. Please run 'aws login' first.")
        else:
            print(f"    Details: {e.stderr or e.stdout}")
        sys.exit(1)

    repo = get_git_repo()
    print(f"  ✓ GitHub Repository:        {repo}")

    # 2. Check or create OIDC Provider for GitHub Actions
    print("\n[2/4] Checking OIDC Provider (token.actions.githubusercontent.com)...")
    oidc_arn = f"arn:aws:iam::{account_id}:oidc-provider/token.actions.githubusercontent.com"
    providers_res = run_cmd(["aws", "iam", "list-open-id-connect-providers"])
    providers_data = json.loads(providers_res.stdout)
    existing_arns = [p["Arn"] for p in providers_data.get("OpenIDConnectProviderList", [])]

    if oidc_arn in existing_arns:
        print(f"  ✓ OIDC Provider already exists: {oidc_arn}")
    else:
        print("  Creating GitHub OIDC Provider...")
        run_cmd([
            "aws", "iam", "create-open-id-connect-provider",
            "--url", "https://token.actions.githubusercontent.com",
            "--client-id-list", "sts.amazonaws.com",
            "--thumbprint-list",
            "6938fd4d98bab03faadb97b34396831e3780aea1",
            "1c58a3a8518e8759bf075b76b750d4f8d264fcd9"
        ])
        print(f"  ✓ Created OIDC Provider: {oidc_arn}")

    # 3. Create or update IAM Role with Trust Policy
    role_name = "github-actions-audit-ops-deploy-role"
    print(f"\n[3/4] Configuring IAM Role '{role_name}'...")

    trust_policy = {
        "Version": "2012-10-17",
        "Statement": [
            {
                "Effect": "Allow",
                "Principal": {
                    "Federated": oidc_arn
                },
                "Action": "sts:AssumeRoleWithWebIdentity",
                "Condition": {
                    "StringEquals": {
                        "token.actions.githubusercontent.com:aud": "sts.amazonaws.com"
                    },
                    "StringLike": {
                        "token.actions.githubusercontent.com:sub": [
                            f"repo:{repo}:*",
                            f"repo:{repo.split('/')[0]}*/{repo.split('/')[1]}*:*",
                            f"repo:{repo.split('/')[0]}@*/*"
                        ]
                    }
                }
            }
        ]
    }

    try:
        run_cmd(["aws", "iam", "get-role", "--role-name", role_name])
        print(f"  Role '{role_name}' already exists. Updating trust policy...")
        run_cmd([
            "aws", "iam", "update-assume-role-policy",
            "--role-name", role_name,
            "--policy-document", json.dumps(trust_policy)
        ])
    except subprocess.CalledProcessError:
        print(f"  Creating role '{role_name}'...")
        run_cmd([
            "aws", "iam", "create-role",
            "--role-name", role_name,
            "--assume-role-policy-document", json.dumps(trust_policy),
            "--description", f"GitHub Actions deployment role for {repo}"
        ])

    role_arn = f"arn:aws:iam::{account_id}:role/{role_name}"
    print(f"  ✓ IAM Role configured: {role_arn}")

    # 4. Attach deployment permissions policy
    print("\n[4/4] Attaching deploy permissions policy...")
    policy_name = "GitHubActionsDeployPolicy"

    deploy_policy = {
        "Version": "2012-10-17",
        "Statement": [
            {
                "Sid": "ECRPermissions",
                "Effect": "Allow",
                "Action": [
                    "ecr:GetAuthorizationToken",
                    "ecr:BatchCheckLayerAvailability",
                    "ecr:GetDownloadUrlForLayer",
                    "ecr:BatchGetImage",
                    "ecr:InitiateLayerUpload",
                    "ecr:UploadLayerPart",
                    "ecr:CompleteLayerUpload",
                    "ecr:PutImage",
                    "ecr:DescribeRepositories"
                ],
                "Resource": "*"
            },
            {
                "Sid": "ECSPermissions",
                "Effect": "Allow",
                "Action": [
                    "ecs:DescribeServices",
                    "ecs:DescribeTasks",
                    "ecs:ListTasks",
                    "ecs:UpdateService",
                    "ecs:RegisterTaskDefinition",
                    "ecs:DescribeTaskDefinition"
                ],
                "Resource": "*"
            },
            {
                "Sid": "IAMPassRole",
                "Effect": "Allow",
                "Action": "iam:PassRole",
                "Resource": [
                    f"arn:aws:iam::{account_id}:role/audit-ops-*",
                    f"arn:aws:iam::{account_id}:role/ecsTaskExecutionRole"
                ]
            },
            {
                "Sid": "S3FrontendAndStorage",
                "Effect": "Allow",
                "Action": [
                    "s3:ListBucket",
                    "s3:GetObject",
                    "s3:PutObject",
                    "s3:DeleteObject"
                ],
                "Resource": [
                    "arn:aws:s3:::*audit-ops*",
                    "arn:aws:s3:::*audit-ops*/*",
                    "arn:aws:s3:::*proforma*",
                    "arn:aws:s3:::*proforma*/*"
                ]
            },
            {
                "Sid": "EC2NetworkPermissions",
                "Effect": "Allow",
                "Action": [
                    "ec2:DescribeNetworkInterfaces",
                    "ec2:DescribeSubnets",
                    "ec2:DescribeVpcs"
                ],
                "Resource": "*"
            },
            {
                "Sid": "CloudFrontManagement",
                "Effect": "Allow",
                "Action": [
                    "cloudfront:CreateInvalidation",
                    "cloudfront:GetInvalidation",
                    "cloudfront:GetDistribution",
                    "cloudfront:GetDistributionConfig",
                    "cloudfront:UpdateDistribution"
                ],
                "Resource": "*"
            }
        ]
    }

    run_cmd([
        "aws", "iam", "put-role-policy",
        "--role-name", role_name,
        "--policy-name", policy_name,
        "--policy-document", json.dumps(deploy_policy)
    ])
    print(f"  ✓ Attached inline policy '{policy_name}'")

    print("\n" + "=" * 65)
    print(" ✅ Setup Complete!")
    print("=" * 65)
    print("\nNext step: Add this secret to your GitHub repository:")
    print("  Go to: https://github.com/" + repo + "/settings/secrets/actions")
    print("\n  Secret Name:  AWS_ROLE_ARN")
    print(f"  Secret Value: {role_arn}\n")


if __name__ == "__main__":
    main()
