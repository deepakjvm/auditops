# AWS RDS PostgreSQL Deployment Guide

This guide explains how to provision, connect to, and tear down an AWS RDS PostgreSQL database for the `silver` Spring Boot backend.

---

## Cost & Free Tier Information

| Resource | Specification | Pricing / Free Tier |
| :--- | :--- | :--- |
| **Instance Type** | `db.t4g.micro` (2 vCPU, 1 GB RAM, Graviton2) | **Free** for 750 hrs/month (12-month AWS Free Tier). If outside free tier: ~$0.0176/hr (~$13/month). |
| **Storage** | 20 GB `gp3` SSD | **Free** up to 20 GB/month on Free Tier. (Outside: ~$2.30/month). |
| **Teardown** | `./deploy-rds.sh destroy` | Deletes the instance completely with zero lingering cost. |

---

## Step 1: Provision the Database

Ensure your AWS session is active (`aws login` or `aws sso login --profile deepak`).

From the project root:
```bash
./deploy-rds.sh provision
```

What this script does:
1. Detects your default VPC and subnets across Availability Zones in `ap-south-1`.
2. Generates a secure master password (if not already set in `server/.env.rds`).
3. Deploys the CloudFormation stack defined in [`server/deploy/rds-postgres.yml`](file:///home/deepak/adjectus/silver2/server/deploy/rds-postgres.yml).
4. Creates:
   - **DB Security Group**: Opens port `5432` for connections.
   - **DB Subnet Group**: Configured across your default VPC subnets.
   - **PostgreSQL 16 RDS Instance**: Configured with `db.t4g.micro`, 20GB `gp3`, publicly accessible for testing.
5. Saves all credentials and JDBC URLs into [`server/.env.rds`](file:///home/deepak/adjectus/silver2/server/.env.rds.example).

*(Note: RDS provisioning takes around 5–8 minutes while AWS provisions and initializes the database engine).*

---

## Step 2: Connect to the Database

Once provisioned, view connection details at any time:
```bash
./deploy-rds.sh status
```

### Direct `psql` connection:
```bash
psql "postgresql://silver_admin:<PASSWORD>@<DB_ENDPOINT>:5432/adjectus_production"
```

### Run Spring Boot backend locally pointing to RDS:
```bash
# Source the generated environment variables
set -a
source server/.env.rds
set +a

# Start the Spring Boot application (Flyway will automatically run all migrations on RDS)
cd server
./mvnw spring-boot:run
```

---

## Step 3: Tear Down (Stop All Costs)

When you're done testing and want to ensure no money is spent:
```bash
./deploy-rds.sh destroy
```

This immediately issues a CloudFormation stack deletion that deletes the RDS instance and security groups without creating an unwanted final snapshot, leaving zero resources and stopping all charges.
