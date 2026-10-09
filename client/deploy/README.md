# AWS S3 & CloudFront Deployment Guide for React Client

This guide explains how to deploy the React single-page application (SPA) in `client/` to AWS S3 and CloudFront with production-grade security, caching, and client-side routing.

---

## Architecture Overview

```
 [User Browser]
       │  (HTTPS)
       ▼
 [CloudFront CDN] ── (SPA Error Routing: 403/404 -> /index.html with HTTP 200)
       │
       │  Origin Access Control (OAC - SigV4 signed requests)
       ▼
 [Private S3 Bucket]
       ├── index.html (Cache-Control: max-age=0, must-revalidate)
       ├── sw.js, manifest.webmanifest (Cache-Control: max-age=0, must-revalidate)
       └── assets/ (Cache-Control: max-age=31536000, immutable)
```

### Key Highlights
- **100% Private S3 Bucket**: All public access is blocked. Only CloudFront can read files using **Origin Access Control (OAC)**.
- **Client-Side SPA Routing**: Custom error responses map 403 & 404 status codes back to `/index.html` (HTTP 200), allowing browser refreshes and direct navigation to deep links (e.g. `/auditor/due/123`) without 404 errors.
- **Optimized Caching**:
  - `assets/*` (hashed JS, CSS, fonts, images) are cached for 1 year (`max-age=31536000, immutable`).
  - `index.html`, `sw.js`, and `manifest.webmanifest` are set to `max-age=0, must-revalidate` so users always get updates immediately.
- **Automatic Invalidation**: Every deployment invalidates CloudFront's cache (`/*`) so new releases go live instantly.

---

## Step 1: Authenticate with AWS CLI

Ensure your AWS session is active before running deployment commands:

```bash
# Reauthenticate your AWS session (if expired)
aws login
# Or if using AWS SSO profile:
aws sso login --profile deepak
```

Verify your credentials:
```bash
aws sts get-caller-identity --profile deepak
```

---

## Step 2: Provision Infrastructure (One-Time Setup)

To automatically create the S3 bucket, CloudFront OAC, S3 bucket policy, and CloudFront distribution:

From repository root:
```bash
./deploy-client.py infra
```
Or from the `client/` directory:
```bash
pnpm run infra:deploy
# or
npm run infra:deploy
```

This will:
1. Deploy the CloudFormation stack defined in `client/deploy/cloudformation.yml`.
2. Retrieve the generated S3 bucket name and CloudFront distribution ID.
3. Automatically write these values into `client/.env.deploy` for future deployments.

---

## Step 3: Configure Backend API Endpoint

Before deploying, specify the backend API endpoint your client should connect to:

Edit `client/.env.deploy` (or `client/.env.production`):
```bash
VITE_API_URL=https://api.yourdomain.com/api
# Or Application Load Balancer DNS:
# VITE_API_URL=http://audit-ops-alb-123456789.ap-south-1.elb.amazonaws.com/api
```

---

## Step 4: Build & Deploy Application

From repository root:
```bash
./deploy-client.py deploy
```
Or from the `client/` directory:
```bash
pnpm run deploy
# or
npm run deploy
```

The script performs:
1. Builds the Vite production bundle (`dist/`) with root base path (`/`) and `VITE_API_URL`.
2. Syncs hashed assets to S3 with immutable cache headers.
3. Syncs `index.html` & PWA service worker with `must-revalidate` headers.
4. Cleans up old deleted assets (`--delete`).
5. Creates a CloudFront cache invalidation (`/*`).
6. Outputs the live CloudFront URL (e.g. `https://dXXXXXXXXXXXXX.cloudfront.net`).

---

## Step 5: Continuous Deployment (GitHub Actions)

A GitHub Actions workflow is provided at `.github/workflows/deploy-client-s3.yml`.

### Setup in GitHub:
Add the following in your GitHub Repository settings (**Settings** -> **Secrets and variables** -> **Actions**):

#### Secrets:
- `AWS_ACCESS_KEY_ID`: IAM access key with permissions to S3 & CloudFront.
- `AWS_SECRET_ACCESS_KEY`: IAM secret key.

#### Variables:
- `AWS_REGION`: `ap-south-1` (or your chosen region).
- `S3_BUCKET`: The S3 bucket name (from `client/.env.deploy`).
- `CLOUDFRONT_DISTRIBUTION_ID`: The CloudFront distribution ID (from `client/.env.deploy`).
- `VITE_API_URL`: Backend API endpoint URL.

---

## Custom Domain & SSL (Future Migration)

When you're ready to point a custom domain (e.g. `app.yourdomain.com`):
1. Request a public certificate in AWS Certificate Manager (**ACM**) in the **`us-east-1` (N. Virginia)** region (CloudFront requires ACM certificates to be in `us-east-1`).
2. Add the `Aliases` and `ViewerCertificate` (referencing your ACM Certificate ARN) in `client/deploy/cloudformation.yml`.
3. Create a Route 53 `A` Alias record pointing to the CloudFront distribution domain name.
