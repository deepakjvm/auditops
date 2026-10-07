# AuditOps Client (Frontend)

Frontend web application for the Adjectus Audit Operations Management Platform. Built with React 19, Vite, React-Admin (`ra-core`), Shadcn UI primitives, Tailwind CSS v4, Lucide icons, and Apache ECharts.

---

## 🚀 Quick Start

### 1. Installation
```bash
cd client
pnpm install
```

### 2. Development
```bash
pnpm dev
```
The application starts at `http://localhost:5173`.

### 3. Production Build & Typecheck
```bash
# Typecheck
pnpm typecheck

# Build for production
pnpm demo:build
```
The output bundle will be placed in `client/dist/`.

---

## 🏛️ Architecture

- **`src/demo/`**: Core application source code.
  - `admin/`: Admin Executive Dashboard, KPI analytics, PM portfolio monitoring.
  - `dashboard/`: PM & Auditor dashboards.
  - `audits/`, `pending/`, `scheduled/`, `assigned/`, `completed/`, `cancelled/`: Audit lifecycle management.
  - `proformas/`: Proforma invoice creation and batch auditor assignment.
  - `pm-billing/`, `completed-billing/`: Billing and accounts clearance.
  - `employees/`, `auditor/`, `vendors/`, `clients/`, `cities/`: Master data resources.
  - `authProvider.ts`: Role-based authentication (`ROLE_ADMIN`, `ROLE_PROJECT_MANAGER`, `ROLE_AUDITOR`).
  - `dataProvider.ts`: Custom REST data provider communicating with Spring Boot backend API (`/api/*`).
- **`src/components/admin/`**: Admin UI framework components (Lists, Forms, DataTables, Filters, Views).
- **`src/components/ui/`**: Base Shadcn/Radix UI primitive components.
- **`src/components/rich-text-input/`**: TipTap WYSIWYG editor integration.
- **`src/hooks/`**: Shared custom hooks (`useMobile`, `usePwaInstall`).
- **`src/lib/`**: Helpers, formatters, i18n configurations, and validators.

---

## ☁️ Deployment

- **Automated**: Pushes to `main` trigger `.github/workflows/deploy-client-s3.yml` which builds the bundle and deploys to AWS S3 & invalidates CloudFront.
- **Manual CLI**:
  ```bash
  # Deploy to S3 & CloudFront
  pnpm deploy
  ```
