# 🛡️ AgentTrace

> **AI Pull-Request Blast Radius & Integrity Auditor**  
> *Deterministic AST Verification meets Semantic Intent Validation for High-Velocity Engineering Teams.*

[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://adoptium.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18-blue.svg)](https://react.dev/)
[![Vite](https://img.shields.io/badge/Vite-5.4-purple.svg)](https://vitejs.dev/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16%2B-blue.svg)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker-Ready-2496ED.svg)](https://www.docker.com/)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

---

## ⚡ The Pitch: Solving the AI PR Review Crisis

Coding agents, Copilots, and LLMs have enabled engineers to produce 10x more code—but code review capacity has hit a ceiling. When automated assistants generate Pull Requests, they often introduce dangerous, silent regressions:

1. **Stripped Security Decorators:** Subtle deletion of `@Transactional`, `@PreAuthorize("hasRole('ADMIN')")`, or `@Secured`.
2. **Silently Dropped Error Boundaries:** Deletion of defensive `Objects.requireNonNull()`, input boundaries, and exception guards.
3. **Unrequested Scope Creep:** Modifying authentication configs, database connection pools, or security settings while claiming to fix an unrelated button or UI element.
4. **Phantom APIs & Hallucinations:** Calling methods and packages that do not exist or violate architectural layering.

Traditional CI linters (Checkstyle, Spotless) only check code style, while standard LLM bots leave spammy, unreliable conversational comments.

**AgentTrace is a deterministic safety gate.** It runs a two-tier verification:
* **Tier 1 (Deterministic AST Visitor):** Uses **JavaParser** to compile code diffs into Abstract Syntax Trees, detecting stripped annotations, dropped null checks, and generating a 3-column blast-radius dependency graph (`[Class] ➔ [Methods] ➔ [Endpoints]`).
* **Tier 2 (Semantic Intent Gate):** Cross-references the PR title and ticket description against the AST structural changes using **Google Gemini 1.5 Flash** or **Groq Llama 3.3 70B** to detect hidden scope creep and assign an **Intent Match Score (0–100%)**.

---

## 📐 System Architecture

```text
                     +----------------------------------------+
                     |         GitHub Pull Request            |
                     |  (Opened, Synchronized, Reopened)      |
                     +-------------------+--------------------+
                                         |
                                         | HMAC-SHA256 Webhook
                                         v
   +-----------------------------------------------------------------------+
   |                     AGENTTRACE BACKEND (Port 8080)                    |
   |                                                                       |
   |   +---------------------------------------------------------------+   |
   |   | 1. GitHubWebhookSecurityService                               |   |
   |   |    Validates X-Hub-Signature-256 against Secret Key           |   |
   |   +-------------------------------+-------------------------------+   |
   |                                   | (202 Accepted)                    |
   |                                   v                                   |
   |   +---------------------------------------------------------------+   |
   |   | 2. PrAuditOrchestrationService (Async Worker)                 |   |
   |   |    - Fetches Unified Git Diff from GitHub REST API            |   |
   |   +-------------------------------+-------------------------------+   |
   |                                   |                                   |
   |                 +-----------------+-----------------+                 |
   |                 |                                   |                 |
   |                 v                                   v                 |
   |   +---------------------------+       +---------------------------+   |
   |   | JavaAstAnalysisService    |       | AiAuditService            |   |
   |   | (JavaParser 3.26 AST)     |       | (Gemini Flash / Groq)     |   |
   |   | - Class Modification Graph|       | - Intent Match Score %    |   |
   |   | - Stripped Annotations    |       | - Scope Creep Detection   |   |
   |   | - Dropped Null Checks     |       | - Actionable Guidance     |   |
   |   +-------------+-------------+       +-------------+-------------+   |
   |                 |                                   |                 |
   |                 +-----------------+-----------------+                 |
   |                                   v                                   |
   |   +---------------------------------------------------------------+   |
   |   | 3. PostgreSQL 16+ Database Persistence                        |   |
   |   |    - audit_records                                            |   |
   |   |    - class_modification_records                               |   |
   |   |    - audit_risk_findings                                      |   |
   |   +-------------------------------+-------------------------------+   |
   |                                   |                                   |
   |                                   v (Automated Comment)               |
   |   +---------------------------------------------------------------+   |
   |   | 4. GitHubPrCommentService: Posts Audit Markdown Badge to PR   |   |
   |   +---------------------------------------------------------------+   |
   +-----------------------------------------------------------------------+
                                       |
                                       | REST API (/api/audits)
                                       v
   +-----------------------------------------------------------------------+
   |                  AGENTTRACE DASHBOARD (React + Vite)                  |
   |                                                                       |
   |  - 3D Holographic Integrity Shield Orb (Live compliance telemetry)    |
   |  - Interactive AST Blast Radius Node Graph (XYFlow)                   |
   |  - Side-by-Side Diff Inspector (Monaco Editor)                        |
   |  - Flagged Risk & Regression Register (Accordion with Guidance)       |
   |  - Webhook Simulation Cockpit (Instant test without ngrok)            |
   +-----------------------------------------------------------------------+
```

---

## 🚀 Quick Start with Docker Compose (1 Command)

### Prerequisites
* [Docker Desktop](https://www.docker.com/products/docker-desktop/) (v24+) with Docker Compose enabled.
* A free [Google Gemini API Key](https://aistudio.google.com/) (optional for local mock preview mode).

### Step 1: Clone and Configure Environment
```bash
git clone https://github.com/Tejaswaingade/AgentTrace.git
cd AgentTrace

# Copy sample configuration
cp .env.example .env
```
*(Optionally edit `.env` to supply your `GEMINI_API_KEY` and `GITHUB_TOKEN`).*

### Step 2: Launch All Services
```bash
docker compose up --build
```

The stack initializes three containers:
* 🗄️ **`postgres`**: PostgreSQL 16 on `localhost:5432` with automated schema updates.
* ☕ **`backend`**: Spring Boot 3.3.5 (Java 21) REST API on `http://localhost:8080`.
* ⚛️ **`frontend`**: Nginx-served React 18 SPA on `http://localhost:3000`.

Open your browser to:  
👉 **[http://localhost:3000](http://localhost:3000)**

---

## 💻 Local Development (Without Docker)

### Run Backend
```bash
cd backend
mvn spring-boot:run
```
*(Runs on `http://localhost:8080` with automated database seeding).*

### Run Frontend
```bash
cd frontend
npm install
npm run dev
```
*(Vite development server runs on `http://localhost:5173` with reverse proxy to `:8080`).*

---

## 🧪 Local E2E Simulation Runner (CLI)

AgentTrace includes standalone test scripts to verify the complete ingestion and scoring pipeline without needing live GitHub PRs.

### On Linux / macOS (Bash)
```bash
chmod +x scripts/simulate-pr-webhook.sh

# Run Security Regression test (strips @Transactional and deletes null check)
./scripts/simulate-pr-webhook.sh violation

# Run Clean Approved PR test
./scripts/simulate-pr-webhook.sh clean

# Run Scope Creep test
./scripts/simulate-pr-webhook.sh creep
```

### On Windows (PowerShell)
```powershell
# Run Security Regression test
.\scripts\simulate-pr-webhook.ps1 -Preset violation

# Run Clean PR test
.\scripts\simulate-pr-webhook.ps1 -Preset clean

# Run Scope Creep test
.\scripts\simulate-pr-webhook.ps1 -Preset creep
```

These scripts compute the exact GitHub HMAC-SHA256 signature, POST the payload, verify `HTTP 202 Accepted`, and query the resulting database record.

---

## 🔗 Live GitHub Webhook Setup Guide

For a dedicated end-to-end tutorial with step-by-step screenshots and auto-commenting PR workflows, see **[`docs/LIVE_GITHUB_SETUP.md`](./docs/LIVE_GITHUB_SETUP.md)**. You can also click the **"Webhook Setup"** button in the dashboard navigation bar for one-click copyable credentials and live gateway probing!

To audit real pull requests on any public or private GitHub repository:

### Option A: Using Smee.io (Recommended for Local Dev)
1. Navigate to **[smee.io](https://smee.io/)** and click **"Start a new channel"**.
2. Copy your Smee Channel URL (e.g., `https://smee.io/abc123xyz`).
3. Install and run the Smee client locally:
   ```bash
   npm install --global smee-client
   smee --url https://smee.io/abc123xyz --target http://localhost:8080/api/webhooks/github
   ```
4. In your GitHub repository:
   * Go to **Settings ➔ Webhooks ➔ Add webhook**.
   * **Payload URL:** Paste your Smee URL (`https://smee.io/abc123xyz`).
   * **Content type:** Select `application/json`.
   * **Secret:** Enter `agenttrace-development-secret` (or value of `GITHUB_WEBHOOK_SECRET`).
   * **Which events?** Choose **"Let me select individual events"** and check **"Pull requests"**.
   * Click **Add webhook**.

### Option B: Using ngrok
```bash
ngrok http 8080
```
Use `https://<your-ngrok-subdomain>.ngrok-free.app/api/webhooks/github` as your Payload URL in GitHub settings.

---

## ☁️ Free-Tier Cloud Deployment Guide

AgentTrace is architected for zero-cost deployment across free-tier providers:

### 1. Database (Neon or Supabase)
* Create a free serverless PostgreSQL database at **[Neon.tech](https://neon.tech/)** or **[Supabase](https://supabase.com/)**.
* Copy the JDBC connection string:  
  `jdbc:postgresql://<host>:5432/<dbname>?sslmode=require`

### 2. Backend Web Service (Render)
* Fork this repository to your GitHub account.
* Log into **[Render](https://render.com/)** and click **New ➔ Blueprint**.
* Select your forked repository. Render reads [`render.yaml`](./render.yaml) automatically:
  * Deploys `backend/Dockerfile` as a free web service.
  * Prompts for `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, and `GEMINI_API_KEY`.

### 3. Frontend Dashboard (Vercel)
* Log into **[Vercel](https://vercel.com/)** and click **Add New ➔ Project**.
* Select the `frontend` folder as the Root Directory.
* Framework Preset: **Vite**.
* Vercel applies [`frontend/vercel.json`](./frontend/vercel.json) to handle SPA routing rewrites and reverse-proxy `/api/*` requests to your Render backend.

---

## 📡 REST API Reference

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/webhooks/github` | Ingests GitHub PR events with HMAC-SHA256 signature verification. Responds `202 Accepted`. |
| `GET` | `/api/webhooks/github/ping` | Webhook gateway health & diagnostics probe (uptime, repo count, audits count, HMAC readiness). |
| `OPTIONS` | `/api/webhooks/github` | Pre-flight CORS handler (responds `200 OK`). |
| `GET` | `/api/audits` | Retrieves paginated PR audit summaries (`?page=0&size=20`). |
| `GET` | `/api/audits/{id}` | Deep dive for a single PR audit with AST class modifications and flagged risk findings. |
| `GET` | `/api/audits/repo?name={repo}` | Filters audit records for a specific repository. |
| `POST` | `/api/audits/seed` | Resets and seeds demo PR telemetry into PostgreSQL. |
| `POST` | `/api/audits/simulate` | Evaluates a custom PR simulation diff directly and stores findings. |

---

## 🛡️ AST Integrity Rules & Detection Engine

AgentTrace's AST visitor evaluates code diffs against strict engineering invariants:

* 🚨 **CRITICAL - Dropped Security Boundaries:** Removing `@Transactional`, `@PreAuthorize`, `@RolesAllowed`, or `@Secured` without explicit ticket approval.
* ⚠️ **WARNING - Defensive Invariant Erosion:** Deletion of `Objects.requireNonNull()`, parameter validation guards, or empty-collection checks.
* 🚨 **CRITICAL - Unrequested Scope Creep:** Modifying critical infrastructure (`SecurityConfig`, `application.yml`, Dockerfiles) in a PR whose title or description does not mention infrastructure changes.
* ⚠️ **WARNING - Phantom APIs:** Invoking method signatures or classes missing from the project classpath.

---

## 🤝 Contributing

Contributions and feedback are welcome! Please open an issue or pull request on:  
👉 **[https://github.com/Tejaswaingade/AgentTrace](https://github.com/Tejaswaingade/AgentTrace)**

---

## 📄 License

Licensed under the Apache License 2.0. See [LICENSE](LICENSE) for details.
