#!/usr/bin/env python3
"""Root CLI entrypoint to manage React Client S3 & CloudFront deployment."""

import sys
import subprocess
from pathlib import Path


def main():
    root_dir = Path(__file__).resolve().parent
    scripts_dir = root_dir / "client" / "scripts"

    action = sys.argv[1] if len(sys.argv) > 1 else "deploy"

    action_map = {
        "infra": scripts_dir / "provision_infra.py",
        "provision": scripts_dir / "provision_infra.py",
        "deploy": scripts_dir / "deploy_s3.py",
        "build-and-deploy": scripts_dir / "deploy_s3.py",
        "status": scripts_dir / "status_client.py",
        "info": scripts_dir / "status_client.py",
        "destroy": scripts_dir / "destroy_infra.py",
        "down": scripts_dir / "destroy_infra.py",
        "domain": scripts_dir / "attach_custom_domain.py",
        "cert": scripts_dir / "attach_custom_domain.py",
    }

    if action not in action_map:
        print("Usage: ./deploy-client.py [infra|deploy|status|domain|destroy]")
        print("")
        print("Commands:")
        print("  infra    - Provision S3 & CloudFront via CloudFormation")
        print("  deploy   - Build and deploy React client to S3 & invalidate CloudFront (default)")
        print("  status   - View S3 bucket, CloudFront domain, invalidation status, and live URL")
        print("  domain   - Configure custom domain & SSL certificate on AWS CloudFront")
        print("  destroy  - Empty S3 bucket and delete CloudFormation stack (zero-cost teardown)")
        sys.exit(1)

    script_to_run = action_map[action]
    res = subprocess.run([sys.executable, str(script_to_run)] + sys.argv[2:])
    sys.exit(res.returncode)


if __name__ == "__main__":
    main()
