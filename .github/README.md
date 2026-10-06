# CI/CD Workflows for Audit Ops (Silver)

This directory contains the GitHub Actions workflows and configuration for automated Continuous Integration (CI) and Continuous Deployment (CD) to AWS.

---

## 🏗️ Architecture & Pipelines

```
                             [ GitHub Push / PR ]
                                      │
              ┌───────────────────────┴───────────────────────┐
              ▼                                               ▼
      [ Client (React/Vite) ]                         [ Server (Spring Boot) ]
              │                                               │
   ┌──────────┴──────────┐                         ┌──────────┴──────────┐
   ▼                     ▼                         ▼                     ▼
[ CI: Typecheck ]   [ CD: S3 + CF ]             [ CI: Maven Test ]   [ CD: ECR + ECS ]
(pnpm typecheck &   (Sync to S3 bucket &        (JDK 21 + Postgres   (Build Docker, push to
 vite demo:build)    invalidate CloudFront)      service container)   ECR, update Fargate)
```

### 1. `ci.yml` (Continuous Integration)
- **Triggers**: On all pushes across branches and pull requests targeting `main`.
- **Client Job**: Sets up Node 22 and `pnpm`, installs dependencies with frozen lockfile, runs `pnpm run typecheck`, and verifies production build `pnpm run demo:build`.
- **Server Job**: Spins up a containerized PostgreSQL 16 test database, sets up JDK 21 (Temurin) with Maven caching, executes `mvn -B -f server/pom.xml test`, and validates Docker container build.

### 2. `deploy-client-s3.yml` (Frontend CD)
- **Triggers**: On push to `main` touching `client/**` or manually via `workflow_dispatch`.
- **Actions**:
  1. Authenticates to AWS via IAM OIDC (recommended) or static access keys.
  2. Builds React production bundle (`VITE_API_URL=/api` by default).
  3. Syncs static assets (`.js`, `.css`, media) with long-term immutable caching (`max-age=31536000, immutable`).
  4. Syncs entry points (`index.html`, service workers) with zero-caching (`max-age=0, must-revalidate`).
  5. Creates CloudFront cache invalidation (`/*`).

### 3. `deploy-backend-ecs.yml` (Backend CD)
- **Triggers**: On push to `main` touching `server/**`, `ecs-task-definition.json`, or manually via `workflow_dispatch`.
- **Actions**:
  1. Authenticates to AWS via IAM OIDC or static access keys.
  2. Logs into Amazon ECR (`aws-actions/amazon-ecr-login@v2`).
  3. Builds Docker container using `server/Dockerfile` with Docker Buildx and GitHub Actions layer caching.
  4. Pushes container tagged with commit SHA (`${{ github.sha }}`) and `:latest` to Amazon ECR.
  5. Forces a zero-downtime deployment on AWS ECS Fargate service (`aws ecs update-service --force-new-deployment`).
  6. Waits for ECS service stabilization (`aws ecs wait services-stable`).
  7. If Zero-ALB setup is used and `CLOUDFRONT_DISTRIBUTION_ID` is defined, queries the new task's public IP and syncs CloudFront backend origin (`python3 server/scripts/sync_cloudfront.py`).

---

## 🔐 Required GitHub Secrets & Variables

Navigate to **Repository Settings > Secrets and variables > Actions** in GitHub.

### Recommended: AWS OpenID Connect (OIDC) Authentication

No long-lived access keys required. Run the helper script locally once:
```bash
# 1. Ensure you have an active AWS session
aws login

# 2. Run the OIDC configuration helper
python3 setup-oidc.py
```
This provisions the IAM Role (`github-actions-silver-deploy-role`) with trust policy bound to your repository (`MidStein/audit-ops`).

Then configure:

#### **Repository Secrets**
| Secret Name | Description | Example / Source |
| :--- | :--- | :--- |
| `AWS_ROLE_ARN` | IAM Role ARN for GitHub Actions | `arn:aws:iam::123456789012:role/github-actions-silver-deploy-role` |

*(Optional alternative if not using OIDC)*:
- `AWS_ACCESS_KEY_ID`: IAM user access key
- `AWS_SECRET_ACCESS_KEY`: IAM user secret key

---

#### **Repository Variables** (or Secrets)
| Variable Name | Required By | Description | Example |
| :--- | :--- | :--- | :--- |
| `AWS_REGION` | Both | AWS Region | `ap-south-1` |
| `S3_BUCKET` | Client CD | S3 Bucket name for frontend static hosting | `silver-frontend-production-...` |
| `CLOUDFRONT_DISTRIBUTION_ID` | Both | CloudFront Distribution ID for CDN & API routing | `E1ABC2XYZ345` |
| `VITE_API_URL` | Client CD | API base URL (defaults to `/api` for CloudFront proxy) | `/api` |
| `ECR_REPOSITORY` | Backend CD | Amazon ECR repository name | `silver` |
| `ECS_CLUSTER` | Backend CD | Amazon ECS cluster name | `silver-cluster` |
| `ECS_SERVICE` | Backend CD | Amazon ECS service name | `silver-backend-service` |
