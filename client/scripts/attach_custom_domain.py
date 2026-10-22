#!/usr/bin/env python3
"""Manage custom domain and SSL certificate attachment for AWS CloudFront."""

import argparse
import json
import os
import subprocess
import sys
import time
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


def save_env_var(filepath: Path, key: str, val: str):
    lines = []
    if filepath.exists():
        with open(filepath, "r", encoding="utf-8") as f:
            lines = f.readlines()
    found = False
    new_lines = []
    for line in lines:
        if line.strip().startswith(f"{key}="):
            new_lines.append(f"{key}={val}\n")
            found = True
        else:
            new_lines.append(line)
    if not found:
        if new_lines and not new_lines[-1].endswith("\n"):
            new_lines[-1] += "\n"
        new_lines.append(f"{key}={val}\n")
    with open(filepath, "w", encoding="utf-8") as f:
        f.writelines(new_lines)


def run_cmd(cmd: list, check: bool = True, capture_output: bool = True) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, check=check, text=True, capture_output=capture_output)


def get_or_request_certificate(aws_base_cmd: list, domain: str) -> tuple[str, dict]:
    """Find existing ACM certificate in us-east-1 or request a new one."""
    print(f"Checking ACM certificates in us-east-1 for '{domain}'...")
    list_cmd = aws_base_cmd + [
        "acm", "list-certificates",
        "--region", "us-east-1",
        "--output", "json"
    ]
    res = run_cmd(list_cmd, check=False)
    cert_arn = None
    if res.returncode == 0:
        data = json.loads(res.stdout)
        for c in data.get("CertificateSummaryList", []):
            if c.get("DomainName") == domain:
                cert_arn = c.get("CertificateArn")
                break

    if not cert_arn:
        print(f"Requesting new ACM certificate for '{domain}' in us-east-1...")
        req_cmd = aws_base_cmd + [
            "acm", "request-certificate",
            "--domain-name", domain,
            "--validation-method", "DNS",
            "--region", "us-east-1",
            "--output", "json"
        ]
        req_res = run_cmd(req_cmd, check=True)
        cert_arn = json.loads(req_res.stdout)["CertificateArn"]
        print(f"Certificate requested: {cert_arn}")

    # Describe certificate
    desc_cmd = aws_base_cmd + [
        "acm", "describe-certificate",
        "--certificate-arn", cert_arn,
        "--region", "us-east-1",
        "--output", "json"
    ]
    desc_res = run_cmd(desc_cmd, check=True)
    cert_data = json.loads(desc_res.stdout)["Certificate"]
    return cert_arn, cert_data


def attach_domain_to_cloudfront(aws_base_cmd: list, dist_id: str, domain: str, cert_arn: str) -> bool:
    print(f"\nFetching current CloudFront distribution config for '{dist_id}'...")
    get_res = run_cmd(aws_base_cmd + ["cloudfront", "get-distribution-config", "--id", dist_id], check=False)
    if get_res.returncode != 0:
        print(f"Error fetching CloudFront config: {get_res.stderr.strip()}")
        return False

    data = json.loads(get_res.stdout)
    etag = data["ETag"]
    config = data["DistributionConfig"]

    # Check if already attached
    current_aliases = config.get("Aliases", {}).get("Items", [])
    current_cert = config.get("ViewerCertificate", {}).get("ACMCertificateArn")

    if domain in current_aliases and current_cert == cert_arn:
        print(f"Custom domain '{domain}' and certificate are already attached to CloudFront {dist_id}.")
        return True

    print(f"Updating CloudFront distribution with domain '{domain}' and certificate...")
    if domain not in current_aliases:
        current_aliases.append(domain)

    config["Aliases"] = {
        "Quantity": len(current_aliases),
        "Items": current_aliases
    }

    config["ViewerCertificate"] = {
        "ACMCertificateArn": cert_arn,
        "Certificate": cert_arn,
        "CertificateSource": "acm",
        "SSLSupportMethod": "sni-only",
        "MinimumProtocolVersion": "TLSv1.2_2021"
    }

    temp_file = Path("/tmp/cf_domain_config.json")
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
        check=False
    )

    if update_res.returncode != 0:
        print(f"Error updating CloudFront distribution:\n{update_res.stderr.strip()}")
        return False

    print(f"CloudFront updated successfully (Status: {update_res.stdout.strip()}).")
    return True


def main():
    parser = argparse.ArgumentParser(description="Configure custom domain on AWS CloudFront & ACM.")
    parser.add_argument("--domain", default="auditops.adjectus.com", help="Custom domain name")
    parser.add_argument("--wait", action="store_true", help="Poll until ACM certificate is validated and issued")
    args = parser.parse_args()

    script_dir = Path(__file__).resolve().parent
    client_dir = script_dir.parent
    env_deploy = load_env_file(client_dir / ".env.deploy")

    aws_region = env_deploy.get("AWS_REGION", "ap-south-1")
    aws_profile = env_deploy.get("AWS_PROFILE", "")
    cf_dist_id = env_deploy.get("CLOUDFRONT_DISTRIBUTION_ID", "")
    cf_domain = env_deploy.get("CLOUDFRONT_DOMAIN", "")

    if not cf_dist_id:
        print("Error: CLOUDFRONT_DISTRIBUTION_ID not found in client/.env.deploy.")
        sys.exit(1)

    aws_base_cmd = ["aws"]
    # Check if default aws credentials work or profile is specified
    caller_test = run_cmd(aws_base_cmd + ["sts", "get-caller-identity"], check=False)
    if caller_test.returncode != 0 and aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    print("=" * 65)
    print(" AWS CloudFront Custom Domain Configuration")
    print("=" * 65)
    print(f"Custom Domain:            {args.domain}")
    print(f"CloudFront Dist ID:       {cf_dist_id}")
    print(f"CloudFront Default Host:  {cf_domain}")
    print("=" * 65)

    cert_arn, cert_data = get_or_request_certificate(aws_base_cmd, args.domain)
    save_env_var(client_dir / ".env.deploy", "CUSTOM_DOMAIN", args.domain)
    save_env_var(client_dir / ".env.deploy", "ACM_CERTIFICATE_ARN", cert_arn)

    status = cert_data.get("Status")
    print(f"\nACM Certificate Status:   {status}")
    print(f"ACM Certificate ARN:      {cert_arn}")

    validation_records = []
    for opt in cert_data.get("DomainValidationOptions", []):
        rec = opt.get("ResourceRecord")
        if rec:
            validation_records.append(rec)

    if validation_records:
        print("\n" + "-" * 65)
        print(" DNS RECORDS REQUIRED AT YOUR DOMAIN SERVICE (e.g. GoDaddy/Cloudflare):")
        print("-" * 65)
        print("1. SSL Verification Record:")
        for r in validation_records:
            print(f"   Type:  {r['Type']}")
            print(f"   Name:  {r['Name']}")
            print(f"   Value: {r['Value']}")
        print("\n2. Traffic Routing Record:")
        print("   Type:  CNAME")
        print(f"   Name:  {args.domain} (or subdomain prefix: {args.domain.split('.')[0]})")
        print(f"   Value: {cf_domain}")
        print("-" * 65 + "\n")

    if status == "PENDING_VALIDATION":
        if not args.wait:
            print("Note: The certificate is pending DNS validation.")
            print("Please add the DNS records above at your domain service.")
            print("Once added, run this script again with '--wait' or re-run:")
            print(f"  ./deploy-client.py domain --wait")
            sys.exit(0)

        print("Waiting for DNS validation to complete...")
        while status == "PENDING_VALIDATION":
            time.sleep(10)
            desc = run_cmd(
                aws_base_cmd + [
                    "acm", "describe-certificate",
                    "--certificate-arn", cert_arn,
                    "--region", "us-east-1",
                    "--output", "json"
                ],
                check=False
            )
            if desc.returncode == 0:
                cert_data = json.loads(desc.stdout)["Certificate"]
                status = cert_data.get("Status")
                print(f"Current status: {status}...")
            else:
                print("Polling failed, retrying...")

    if status == "ISSUED":
        print(f"ACM Certificate '{cert_arn}' is ISSUED! Attaching to CloudFront...")
        success = attach_domain_to_cloudfront(aws_base_cmd, cf_dist_id, args.domain, cert_arn)
        if success:
            print("\n" + "=" * 65)
            print(f" Custom domain 'https://{args.domain}' configured successfully!")
            print(" Note: CloudFront distribution changes take 3-5 minutes to deploy.")
            print("=" * 65)
        else:
            sys.exit(1)
    else:
        print(f"Certificate status is '{status}'. Cannot attach to CloudFront.")
        sys.exit(1)


if __name__ == "__main__":
    main()
