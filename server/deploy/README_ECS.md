# AWS ECS Fargate Backend Deployment Guide (Zero ALB)

This guide explains how to deploy, manage, and tear down the Spring Boot backend (`server/`) on **AWS ECS Fargate** with **Direct Public IP** (completely eliminating Application Load Balancer costs).

---

## Cost Comparison

| Setup | ALB Cost | Fargate Compute | Total Est. Cost |
| :--- | :--- | :--- | :--- |
| **With ALB** | ~$18.00 / month flat | ~$7.00 / month (if running 24/7) | **~$25.00 / month** |
| **Option 1: Direct Public IP (Current)** | **$0.00** | **~$0.01 / hour** while running | **~$0.00 when stopped** |

---

## Architecture Overview

```
 [Clients / Web Browsers]
           │
           ▼ (Direct HTTP Port 8080)
 [ECS Fargate Task (Public IP, Spring Boot, Port 8080)]
           │
           ▼ (JDBC Port 5432)
 [AWS RDS PostgreSQL Database]
```

### Highlights
- **Zero ALB Cost**: Runs Fargate tasks directly in your default public VPC subnet with public IP assigned.
- **Serverless Docker Build**: Uses **AWS CodeBuild** in the cloud to build and push container images to ECR (no local Docker required).
- **Auto IP Discovery**: The Python deployment scripts automatically query the running task's public IP from AWS and update `client/.env.deploy` with `VITE_API_URL=http://<PUBLIC_IP>:8080/api`.
- **Zero-Compute Pause**: Scale the service to 0 tasks anytime with `./deploy-backend.py stop` to stop all compute charges.

---

## Available Commands

### 1. Deploy the Backend
```bash
./deploy-backend.py
# or: python3 deploy-backend.py deploy
```
1. Provisions the lightweight CloudFormation stack (`audit-ops-ecs-stack`) with ECS Cluster, ECR Repository, and CodeBuild.
2. Builds your container image (from `server/Dockerfile`) and pushes it to ECR.
3. Launches the Fargate task, discovers its public IP address, and updates `client/.env.deploy`.

---

### 2. Check Service Status & Public IP
```bash
./deploy-backend.py status
```
Displays:
- Direct Public IP address
- Health check URL (`http://<PUBLIC_IP>:8080/actuator/health`)
- API Endpoint (`http://<PUBLIC_IP>:8080/api`)

---

### 3. Tail Spring Boot Logs
```bash
./deploy-backend.py logs
```
Streams real-time container output and Spring Boot startup logs from AWS CloudWatch (`/ecs/audit-ops-backend`).

---

### 4. Pause Tasks to Save Money (Stop Compute)
```bash
./deploy-backend.py stop
```
Scales desired tasks to 0. Fargate compute charges drop to **$0.00** immediately.

To wake the backend back up:
```bash
./deploy-backend.py start
```

---

### 5. Complete Teardown (Stop All Charges)
```bash
./deploy-backend.py destroy
```
Deletes the ECS Service, Cluster, CodeBuild, and ECR repository, leaving zero ongoing AWS resources for the backend.
