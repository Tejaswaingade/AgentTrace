# 🛡️ AgentTrace

> **AI Pull-Request Blast Radius & Integrity Auditor**  
> *Deterministic JavaParser AST verification meets optional LLM semantic intent validation.*

[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://adoptium.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18-blue.svg)](https://react.dev/)
[![Vite](https://img.shields.io/badge/Vite-5.4-purple.svg)](https://vitejs.dev/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16%2B-blue.svg)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker-Ready-2496ED.svg)](https://www.docker.com/)

---

## 🎯 Why AgentTrace?

Automated PRs and rapid refactors frequently introduce silent integrity regressions that style formatters miss:

1. **Dropped Security Annotations (`AT001`):** Stripping `@Transactional`, `@PreAuthorize`, `@Secured`, `@RolesAllowed`, `@Valid`, `@Validated`, or `@NotNull`.
2. **Eroded Error Boundaries (`AT002`):** Removing `Objects.requireNonNull()`, `== null` guards, or adding empty `catch {}` blocks.
3. **Unauthenticated Endpoints (`AT003`):** Adding a controller mapping without authorization where sibling endpoints require auth.
4. **Weakened Security Config (`AT004`):** Introducing `.csrf().disable()` / `csrf.disable()` or `anyRequest().permitAll()` in `SecurityConfig`.
5. **Sensitive Config Edits (`AT005`):** Modifying `application*.yml`/`properties` (`security.auth.enabled: false`, Hikari pool size) or `.agenttrace.yml` `protectedPaths`.

**Supported Languages:** Tier-1 AST analysis targets **Java (up to Java 21)** via JavaParser `3.26.2` and **Spring configuration files** (`application*.yml`, `.yaml`, `.properties`), plus arbitrary repo glob matching via `protectedPaths` in `.agenttrace.yml`.

---

## ⚡ 2-Minute CLI Quickstart (No Docker, No DB, No API Key)

**Prerequisites:** Java 21, Maven 3.9+, and Git.

```bash
git clone https://github.com/Tejaswaingade/AgentTrace.git
cd AgentTrace

# 1. Build the standalone Tier-1 CLI (~20s)
mvn -pl cli -am package -DskipTests -q

# 2. Check any local git diff range (Linux / macOS)
./cli/bin/agenttrace check main..HEAD --repo /path/to/your/java-repo

# Windows PowerShell:
.\cli\bin\agenttrace.cmd check main..HEAD --repo C:\path\to\your\java-repo
```

Supports `--format text|json|sarif|markdown`, `--fail-on critical|warning|info|none`, `--config <path>`, and `--out <file>`. See **[`docs/QUICKSTART.md`](./docs/QUICKSTART.md)** for the 5-line **GitHub Action** workflow (`action.yml`) and SARIF upload setup.

### Configure via `.agenttrace.yml` & One-Command Suppression

Copy [`.agenttrace.yml.example`](./.agenttrace.yml.example) to `.agenttrace.yml` at your repo root to customize `rules` (`enabled`, `severity`), `protectedAnnotations`, `protectedPaths`, `ignorePaths`, `failOn`, and `maxFindingsShown` (validated against [`docs/agenttrace.schema.json`](./docs/agenttrace.schema.json)).

On a Pull Request, maintainers with **write** or **admin** access (verified via GitHub's collaborator API) can accept an intentional change or false alarm in one comment:

```text
/agenttrace accept AT001 reason: Transaction moved to parent orchestrator service
```

Accepted findings no longer fail checks, remain visible on PR comments, and are tracked in the **Accepted Risks** dashboard tab.

---

## 🚀 Full Server & Dashboard with Docker Compose

### Prerequisites
* [Docker Desktop](https://www.docker.com/products/docker-desktop/) (v24+) with Docker Compose enabled.
* Optional: Gemini (`GEMINI_API_KEY`) or Groq (`GROQ_API_KEY`) API keys for Tier-2 LLM semantic intent scoring, and `GITHUB_TOKEN` for live PR diff fetching and PR comment posting (leave blank to run Tier-1 + offline heuristic mode with zero API calls).

```bash
cp .env.example .env
docker compose up --build
```

Services started:
* **`postgres`**: PostgreSQL 16 on `localhost:5432`
* **`backend`**: Spring Boot 3.3.5 REST API on `http://localhost:8080`
* **`frontend`**: Nginx-served React 18 SPA on `http://localhost:3000`

---

## 💻 Local Server Development (Without Docker)

**Prerequisites:** Java 21, Maven 3.9+, PostgreSQL 16+, Node 20+.

### Run Backend
From the **repository root** (use `-pl backend -am` so sibling module `agenttrace-core` compiles automatically):
```bash
mvn -pl backend -am spring-boot:run
```
*(Ensure PostgreSQL is running on `localhost:5432/agenttrace` matching `DATABASE_PASSWORD` in `.env` or environment variables. Set `DEMO_MODE_ENABLED=true` only if you want sample demo seeding.)*

### Run Frontend
```bash
cd frontend
npm install
npm run dev
```
*(Vite dev server runs on `http://localhost:5173` and proxies `/api` to `http://localhost:8080`.)*

---

## 🧪 Local Webhook E2E Simulation Scripts

Verify the HMAC webhook pipeline against a running backend without a live GitHub repo:

```bash
# Linux / macOS
chmod +x scripts/simulate-pr-webhook.sh
./scripts/simulate-pr-webhook.sh violation   # clean | creep | violation
```
```powershell
# Windows PowerShell
.\scripts\simulate-pr-webhook.ps1 -Preset violation   # clean | creep | violation
```

---

## 🔗 Live GitHub Webhook Setup

See **[`docs/LIVE_GITHUB_SETUP.md`](./docs/LIVE_GITHUB_SETUP.md)** for full instructions using Smee.io (`npx smee-client --url https://smee.io/<channel> --target http://localhost:8080/api/webhooks/github`) or ngrok. Select **Pull requests** plus **Issue comments** / **Pull request review comments** if using `/agenttrace accept`.

---

## ☁️ Free-Tier Cloud Deployment

1. **PostgreSQL (Neon / Supabase):** Create a database and capture the JDBC string `jdbc:postgresql://<host>:5432/<dbname>?sslmode=require`.
2. **Backend (Render):** Deploy via [`render.yaml`](./render.yaml) (`SPRING_PROFILES_ACTIVE=prod`). Configure `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, a strong `GITHUB_WEBHOOK_SECRET`, optional `AGENTTRACE_API_KEY`, `CORS_ALLOWED_ORIGINS`, `DASHBOARD_URL`, and optional `GITHUB_TOKEN`/`GEMINI_API_KEY`/`GROQ_API_KEY`.
3. **Frontend (Vercel):** Deploy `frontend/` with Vite preset. Update `destination` in [`frontend/vercel.json`](./frontend/vercel.json) to point to your Render backend URL.

---

## 📡 REST API Reference

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/webhooks/github` | Ingests HMAC-SHA256 verified `pull_request` (`202`), `issue_comment` / `pull_request_review_comment` (`/agenttrace accept`: `200`/`403`), and ignored events (`200`). |
| `GET` | `/api/webhooks/github/ping` | Gateway health, uptime, repo/audit counts, and HMAC readiness probe. |
| `OPTIONS` | `/api/webhooks/github` | CORS pre-flight handler (`200 OK`). |
| `GET` | `/api/audits` | Paginated PR audit summaries (`?page=0&size=20`, max `100`). |
| `GET` | `/api/audits/{id}` | Detailed PR audit with `classModifications` and `riskFindings`. |
| `GET` | `/api/audits/repo?name={repo}` | Audit records filtered by repository name. |
| `GET` | `/api/approvals` | Accepted risk approvals (`?repo=` optional filter). |
| `POST` | `/api/audits/seed` | Resets/seeds demo audits (returns `403` unless `DEMO_MODE_ENABLED=true`; blocked in `prod` without `AGENTTRACE_API_KEY`). |
| `POST` | `/api/audits/simulate` | Keyword-based demo simulation endpoint (returns `403` unless `DEMO_MODE_ENABLED=true`). |

*(When `AGENTTRACE_API_KEY` is configured, send `X-API-Key` or `Authorization: Bearer <key>` on `/api/audits/**` and `/api/approvals/**`.)*

---

## 📐 System Architecture

```text
GitHub PR / Comment Webhook (HMAC-SHA256)
  │
  ▼
GitHubWebhookController -> PrAuditOrchestrationService (Async) / SuppressionService
  ├── JavaAstAnalysisService (Tier1RuleEngine: JavaParser 3.26.2 AST AT001-AT005)
  ├── AiAuditService (Optional Gemini 1.5 Flash / Groq Llama 3.3 70B + Prompt Guard)
  ├── PostgreSQL Persistence (audit_records, class_modification_records, audit_risk_findings)
  └── GitHubPrCommentService + AuditReportFormatter (<25-line PR comment + collapsed details)
        │
        ▼
React 18 + Vite Dashboard (:5173 / :3000)
  - PR Audits Table & Deep-Dive Trace (?auditId=...)
  - 3D Holographic Integrity Shield, XYFlow Blast Radius Graph, Monaco Diff View
  - Risk Register & Accepted Risks Audit Log
```

---

## 📊 Benchmarks & Head-to-Head Scorecard

- **Accuracy & Latency Evaluation:** [`benchmark/RESULTS.md`](./benchmark/RESULTS.md)
- **Head-to-Head Tool Scorecard (12 PR Scenarios):** [`benchmark/h2h/SCORECARD.md`](./benchmark/h2h/SCORECARD.md)
- **Audit Reports (`/docs`):** [`CHECK_FLOW.md`](./docs/CHECK_FLOW.md) • [`CHECK_SECURITY.md`](./docs/CHECK_SECURITY.md) • [`CHECK_UX.md`](./docs/CHECK_UX.md)

