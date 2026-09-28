#!/usr/bin/env python3
"""Root CLI entrypoint to manage Spring Boot deployment on AWS ECS Fargate."""

import sys
import subprocess
from pathlib import Path


def main():
    root_dir = Path(__file__).resolve().parent
    scripts_dir = root_dir / "server" / "scripts"

    action = sys.argv[1] if len(sys.argv) > 1 else "deploy"

    if action in ("deploy", "up"):
        script = scripts_dir / "deploy_backend.py"
        res = subprocess.run([sys.executable, str(script)] + sys.argv[2:])
        sys.exit(res.returncode)

    elif action in ("provision", "infra"):
        script = scripts_dir / "provision_ecs.py"
        res = subprocess.run([sys.executable, str(script)] + sys.argv[2:])
        sys.exit(res.returncode)

    elif action == "build":
        script = scripts_dir / "build_image.py"
        res = subprocess.run([sys.executable, str(script)] + sys.argv[2:])
        sys.exit(res.returncode)

    elif action in ("destroy", "down"):
        script = scripts_dir / "destroy_ecs.py"
        res = subprocess.run([sys.executable, str(script)] + sys.argv[2:])
        sys.exit(res.returncode)

    elif action in ("pause", "stop", "resume", "start", "status", "info", "logs"):
        script = scripts_dir / "manage_ecs.py"
        res = subprocess.run([sys.executable, str(script)] + sys.argv[1:])
        sys.exit(res.returncode)

    else:
        print("Usage: ./deploy-backend.py [deploy|provision|build|pause|stop|resume|start|status|logs|destroy]")
        print("")
        print("Commands:")
        print("  deploy         - Full deploy: build Docker image, push to ECR, update ECS (default)")
        print("  provision      - Provision ALB, ECS cluster, and ECR via CloudFormation")
        print("  build          - Build & push Docker image only (local Docker or AWS CodeBuild)")
        print("  pause / stop   - Scale tasks to 0 (pauses Fargate compute charges)")
        print("  resume / start - Resume task to 1 (wakes up backend)")
        print("  status         - View ALB URL, health status, and running tasks")
        print("  logs           - Tail CloudWatch logs from the running Spring Boot container")
        print("  destroy        - Delete ECS service, cluster, ALB, and stack completely ($0 cost)")
        sys.exit(1)


if __name__ == "__main__":
    main()
