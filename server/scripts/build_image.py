#!/usr/bin/env python3
"""Build and push Spring Boot Docker image to AWS ECR.

If local Docker is available, builds and pushes directly.
If local Docker is not available, uses AWS CodeBuild in the cloud.
"""

import os
import sys
import time
import zipfile
import tempfile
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
            env_vars[key.strip()] = val.strip().strip("'\"")
    return env_vars


def run_cmd(cmd: list, check: bool = True, capture_output: bool = False, env: dict = None, cwd: Path = None) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, check=check, text=True, capture_output=capture_output, env=env, cwd=cwd)


def create_source_zip(server_dir: Path, zip_path: Path):
    """Zip the server folder excluding build artifacts and temp files."""
    exclude_dirs = {"target", ".git", ".idea", ".vscode", "logs", "__pycache__"}
    exclude_files = {".DS_Store", "app.war"}
    exclude_exts = {".iml", ".class", ".log", ".swp"}

    with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as zf:
        for root, dirs, files in os.walk(server_dir):
            dirs[:] = [d for d in dirs if d not in exclude_dirs]
            for file in files:
                if file in exclude_files or any(file.endswith(ext) for ext in exclude_exts):
                    continue
                # Also exclude .env.rds to avoid bundling secrets into source zip
                if file.startswith(".env"):
                    continue
                full_path = Path(root) / file
                rel_path = full_path.relative_to(server_dir)
                zf.write(full_path, rel_path)


def main():
    script_dir = Path(__file__).resolve().parent
    server_dir = script_dir.parent

    env_ecs = load_env_file(server_dir / ".env.ecs")

    aws_region = os.getenv("AWS_REGION") or os.getenv("AWS_DEFAULT_REGION") or env_ecs.get("AWS_REGION", "ap-south-1")
    aws_profile = os.getenv("AWS_PROFILE") if os.getenv("AWS_PROFILE") is not None else env_ecs.get("AWS_PROFILE", "")
    ecr_repo_uri = os.getenv("ECR_REPO_URI") or env_ecs.get("ECR_REPO_URI", "")
    codebuild_project = os.getenv("CODEBUILD_PROJECT") or env_ecs.get("CODEBUILD_PROJECT", "audit-ops-backend-builder")
    artifacts_bucket = os.getenv("BUILD_ARTIFACTS_BUCKET") or env_ecs.get("BUILD_ARTIFACTS_BUCKET", "")

    aws_base_cmd = ["aws", "--region", aws_region]
    if aws_profile:
        aws_base_cmd.extend(["--profile", aws_profile])

    if not ecr_repo_uri:
        print("Error: ECR_REPO_URI not found. Please run provision first.")
        sys.exit(1)

    print("=" * 60)
    print(" Building & Pushing Spring Boot Docker Image to ECR")
    print("=" * 60)
    print(f"Target ECR: {ecr_repo_uri}")
    print(f"AWS Region: {aws_region}")

    has_docker = shutil.which("docker") is not None

    if has_docker:
        print("\nLocal Docker detected! Building locally...")
        login_res = run_cmd(aws_base_cmd + ["ecr", "get-login-password"], capture_output=True)
        login_pw = login_res.stdout.strip()

        print("Logging in to Amazon ECR...")
        login_cmd = ["docker", "login", "--username", "AWS", "--password-stdin", ecr_repo_uri]
        p = subprocess.Popen(login_cmd, stdin=subprocess.PIPE, text=True)
        p.communicate(input=login_pw)
        if p.returncode != 0:
            print("ECR login failed.")
            sys.exit(p.returncode)

        image_latest = f"{ecr_repo_uri}:latest"
        print(f"Building Docker image '{image_latest}'...")
        run_cmd(["docker", "build", "-t", image_latest, "."], cwd=server_dir)

        print("Pushing image to ECR...")
        run_cmd(["docker", "push", image_latest])
        print("\nImage built and pushed successfully via local Docker!")

    else:
        print("\nNo local Docker daemon detected.")
        print("Using AWS CodeBuild in the cloud to build and push container...")

        if not artifacts_bucket:
            print("Error: BUILD_ARTIFACTS_BUCKET not found in .env.ecs.")
            sys.exit(1)

        with tempfile.NamedTemporaryFile(suffix=".zip", delete=False) as tmp_zip:
            tmp_zip_path = Path(tmp_zip.name)

        try:
            print("Packaging server source code (excluding target/ and secrets)...")
            create_source_zip(server_dir, tmp_zip_path)
            zip_size_mb = tmp_zip_path.stat().st_size / (1024 * 1024)
            print(f"Source package size: {zip_size_mb:.2f} MB")

            s3_destination = f"s3://{artifacts_bucket}/server-source.zip"
            print(f"Uploading source package to {s3_destination}...")
            run_cmd(aws_base_cmd + ["s3", "cp", str(tmp_zip_path), s3_destination])

            print(f"Starting AWS CodeBuild project '{codebuild_project}'...")
            start_res = run_cmd(
                aws_base_cmd + [
                    "codebuild", "start-build",
                    "--project-name", codebuild_project,
                    "--query", "build.id",
                    "--output", "text"
                ],
                capture_output=True
            )
            build_id = start_res.stdout.strip()
            print(f"Build started (Build ID: {build_id}). Waiting for completion...")

            # Poll CodeBuild status
            start_time = time.time()
            while True:
                status_res = run_cmd(
                    aws_base_cmd + [
                        "codebuild", "batch-get-builds",
                        "--ids", build_id,
                        "--query", "builds[0].buildStatus",
                        "--output", "text"
                    ],
                    capture_output=True
                )
                build_status = status_res.stdout.strip()
                elapsed = int(time.time() - start_time)
                print(f"[{elapsed}s] Build status: {build_status}...")

                if build_status == "SUCCEEDED":
                    print("\nAWS CodeBuild succeeded! Docker image pushed to ECR.")
                    break
                elif build_status in ("FAILED", "FAULT", "STOPPED", "TIMED_OUT"):
                    print(f"\nError: AWS CodeBuild failed with status: {build_status}")
                    # Fetch logs location
                    logs_info = run_cmd(
                        aws_base_cmd + [
                            "codebuild", "batch-get-builds",
                            "--ids", build_id,
                            "--query", "builds[0].logs.[groupName,streamName]",
                            "--output", "text"
                        ],
                        capture_output=True
                    ).stdout.strip()
                    print(f"View logs in CloudWatch: {logs_info}")
                    sys.exit(1)

                time.sleep(10)

        finally:
            if tmp_zip_path.exists():
                tmp_zip_path.unlink()

    print("=" * 60)


if __name__ == "__main__":
    main()
