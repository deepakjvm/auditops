# CI/CD Workflows for Audit Ops

This directory contains the GitHub Actions workflows and configuration for automated Continuous Integration (CI) and Continuous Deployment (CD) to AWS.

---

## 🏗️ Architecture & Pipelines

The repository uses **two independent, self-gating workflows** for the frontend and backend. Each pipeline verifies the code (testing / typechecking) before deploying to AWS. If any test or build check fails, the deployment job is automatically skipped.

```
                             [ Git Push / Dispatch ]
                                        │
                ┌───────────────────────┴───────────────────────┐
                ▼                                               ▼
     [ client/** changed ]                           [ server/** changed ]
     `deploy-client-s3.yml`                          `deploy-backend-ecs.yml`
                │                                               │
                ▼                                               ▼
   [ Job 1: TypeCheck & Build ]                    [ Job 1: Postgres + Maven Test ]
        (pnpm typecheck & build)                        (JDK 21 + Postgres 16 service)
                │                                               │
                │ (passes & on deploy branch)                   │ (passes & on deploy branch)
                ▼                                               ▼
   [ Job 2: Deploy S3 + CloudFront ]               [ Job 2: Deploy ECR + ECS Fargate ]
        (Sync to S3 & invalidate CF)                    (Docker buildx, push & ECS rollout)
```

### 1. `deploy-client-s3.yml` (Frontend CI/CD)
- **Triggers**: On push to any branch touching `client/**` or manually via `workflow_dispatch`.
- **Job 1 (Test & Build)**:
  - Sets up Node 22 and `pnpm 11`.
  - Runs frozen lockfile install (`pnpm install --frozen-lockfile`).
  - Executes TypeScript Type Check (`pnpm run typecheck`).
  - Builds production bundle (`pnpm run build`) and uploads the `client/dist` artifact.
- **Job 2 (Deploy)**:
  - **Gated**: Only runs on `main` / `ci-cd-test` (or `workflow_dispatch`) if **Job 1 succeeds**.
  - Downloads the verified `client/dist` artifact (no redundant rebuilds).
  - Authenticates to AWS via IAM OIDC or static keys.
  - Syncs static assets (`.js`, `.css`, media) with long-term immutable caching (`max-age=31536000, immutable`).
  - Syncs entry points (`index.html`, service workers) with zero-caching (`max-age=0, must-revalidate`).
  - Invalidates CloudFront cache (`/*`).

### 2. `deploy-backend-ecs.yml` (Backend CI/CD)
- **Triggers**: On push to any branch touching `server/**` or manually via `workflow_dispatch`.
- **Job 1 (Test & Verification)**:
  - Provisions a containerized PostgreSQL 16 Alpine test database service.
  - Sets up JDK 21 (Temurin) with Maven caching.
  - Executes unit and integration tests (`mvn -B -f server/pom.xml test`).
- **Job 2 (Deploy)**:
  - **Gated**: Only runs on `main` / `ci-cd-test` (or `workflow_dispatch`) if **Job 1 succeeds**.
  - Authenticates to AWS via IAM OIDC or static keys.
  - Logs into Amazon ECR (`aws-actions/amazon-ecr-login@v2`).
  - Builds Docker container using `server/Dockerfile` with Docker Buildx and GitHub Actions layer caching.
  - Pushes container tagged with commit SHA (`${{ github.sha }}`) and `:latest` to Amazon ECR.
  - Forces a zero-downtime deployment on AWS ECS Fargate service (`aws ecs update-service --force-new-deployment`).
  - Waits for ECS service stabilization and settles to 1 active deployment.
  - If `CLOUDFRONT_DISTRIBUTION_ID` is defined, discovers the task's public IP and syncs CloudFront backend origin (`python3 server/scripts/sync_cloudfront.py`).
  - Invalidates CloudFront cache for `/api/*`.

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
This provisions the IAM Role (`github-actions-audit-ops-deploy-role`) with trust policy bound to your repository (`MidStein/audit-ops`).

Then configure:

#### **Repository Secrets**
| Secret Name | Description | Example / Source |
| :--- | :--- | :--- |
| `AWS_ROLE_ARN` | IAM Role ARN for GitHub Actions | `arn:aws:iam::123456789012:role/github-actions-audit-ops-deploy-role` |

*(Optional alternative if not using OIDC)*:
- `AWS_ACCESS_KEY_ID`: IAM user access key
- `AWS_SECRET_ACCESS_KEY`: IAM user secret key

---

#### **Repository Variables** (or Secrets)
| Variable Name | Required By | Description | Example |
| :--- | :--- | :--- | :--- |
| `AWS_REGION` | Both | AWS Region | `ap-south-1` |
| `S3_BUCKET` | Client CD | S3 Bucket name for frontend static hosting | `audit-ops-frontend-production-...` |
| `CLOUDFRONT_DISTRIBUTION_ID` | Both | CloudFront Distribution ID for CDN & API routing | `E1ABC2XYZ345` |
| `VITE_API_URL` | Client CD | API base URL (defaults to `/api` for CloudFront proxy) | `/api` |
| `ECR_REPOSITORY` | Backend CD | Amazon ECR repository name | `audit-ops` |
| `ECS_CLUSTER` | Backend CD | Amazon ECS cluster name | `audit-ops-cluster` |
| `ECS_SERVICE` | Backend CD | Amazon ECS service name | `audit-ops-backend-service` |
