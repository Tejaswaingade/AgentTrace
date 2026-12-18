# Free-Tier & Deployment Verification (`CHECK_DEPLOY`)

> **Goal:** Verify zero-cost operation across all external services, analyze free-tier limits and graceful degradation (LLM quota exhaustion, DB wake-up, host sleep), and execute a clean signed-webhook E2E check.

---

## 1. Zero-Cost Architecture & External Services Matrix

AgentTrace can run end-to-end at **$0/month** — and even with **$0 / zero API keys** in Tier-1 CLI (`agenttrace check`) or Backend Offline Heuristic mode.

| External Service | Role in AgentTrace | Free-Tier Limits That Matter | Behavior When Limit Is Hit / Service Sleeps | Code Evidence |
| :--- | :--- | :--- | :--- | :--- |
| **PostgreSQL (Neon or Supabase)** | Persistent storage (`audit_records`, `class_modification_records`, `audit_risk_findings`) | Neon Free: `0.5 GB` storage, `100` CU-hours/mo, scales to zero after `5 min` idle (~2–8s wake-up). Supabase Free: `500 MB` DB, pauses after `7 days` inactivity. | **Before fix:** Hikari defaulted `initializationFailTimeout=1ms`, risking boot failure if DB took >1s to wake.<br>**After fix:** `application-prod.yml` sets `initialization-fail-timeout: 45000` and `connection-timeout: 30000` (`maximum-pool-size: 5`). If DB is permanently paused/exceeded, `auditRecordRepository.save` fails and returns HTTP `500` on webhook ingestion. | [application-prod.yml:20-29](../backend/src/main/resources/application-prod.yml#L20-L29), [render.yaml:22-29](../render.yaml#L22-L29) |
| **Render Web Service** | Hosts `backend/Dockerfile` (`agenttrace-backend`) | Free plan: `512 MiB` RAM, `0.1` shared CPU, `750` instance hours/mo, sleeps after `15 min` idle (**30–50s cold start**). | JVM memory bounded via `-XX:MaxRAMPercentage=75.0` (~384 MiB max heap inside 512 MiB container).<br>**Before fix:** Frontend `apiClient` timed out at `10,000 ms` before Render finished waking.<br>**After fix:** `client.ts` timeout raised to `45,000 ms` matching `nginx.conf` (`60s`). **Caveat:** GitHub enforces a **10s** webhook delivery timeout — a webhook arriving while Render is cold-sleeping can time out at GitHub unless retried or warmed by an external ping. | [backend/Dockerfile:35](../backend/Dockerfile#L35), [frontend/src/api/client.ts:8](../frontend/src/api/client.ts#L8), [frontend/nginx.conf:34-35](../frontend/nginx.conf#L34-L35) |
| **Vercel (or Cloudflare Pages)** | Hosts static React 18 + Vite SPA (`frontend/dist`) | Hobby Free: `100 GB` bandwidth/mo, static edge serving (no sleep). | Static assets never sleep; `/api/*` rewrites forward to Render backend via [frontend/vercel.json](../frontend/vercel.json#L4-L8). Exceeding Hobby limits stops serving dashboard only (PR webhook & CLI unaffected). | [frontend/vercel.json](../frontend/vercel.json) |
| **Google Gemini API (`gemini-1.5-flash`)** | Optional Tier-2 LLM semantic intent gate | AI Studio Free tier: strict RPM/RPD & TPM quotas (no paid billing required). | `AiAuditService.performAudit` catches `429 Too Many Requests` / `5xx` / timeout (`25s` read) and **degrades gracefully** to deterministic Tier-1 AST + offline heuristic scoring (`intentCheckAvailable = false`, `0` crashes). | [AiAuditService.java:76-94, 376-443](../backend/src/main/java/com/agenttrace/service/AiAuditService.java#L76-L94), `AiAuditServiceTest` |
| **Groq Cloud (`llama-3.3-70b-versatile`)** | Optional high-speed Tier-2 LLM alternative | Free tier: RPM/TPD token caps per model. | Identical exception catch -> offline heuristic fallback with `intentCheckAvailable = false` and `0` crashes. | [AiAuditService.java:76-94, 159-189](../backend/src/main/java/com/agenttrace/service/AiAuditService.java#L159-L189) |
| **GitHub REST API & Actions** | PR diffs (`GitHubDiffService`), PR comments (`GitHubPrCommentService`), collaborator permissions (`GitHubPermissionService`), CI Action (`action.yml`) | Authenticated PAT: `5,000 req/hr`; Unauthenticated public diff fallback: `60 req/hr`; Actions: `2,000 min/mo` on private repos (unlimited on public repos). | Missing/rate-limited comment API logs a simulation report without aborting audit (`GitHubPrCommentService.java:127-131`). Missing/rate-limited permission check fails **closed** (`403 Forbidden`, `GitHubPermissionService.java:65`). **Diff fetch caveat:** `403`/rate-limit on `fetchPrDiff` returns `""` (empty audit). | [GitHubPrCommentService.java:127-131](../backend/src/main/java/com/agenttrace/service/GitHubPrCommentService.java#L127-L131), [GitHubPermissionService.java:62-68](../backend/src/main/java/com/agenttrace/service/GitHubPermissionService.java#L62-L68) |
| **Smee.io** *(Local Dev Only)* | SSE webhook relay to `localhost:8080` | Free public channels, no SLA guarantees; SSE disconnects after network changes. | Only used in local development (`docs/LIVE_GITHUB_SETUP.md`); never used in cloud production or CI CLI Action mode. | [docs/LIVE_GITHUB_SETUP.md:56-90](./LIVE_GITHUB_SETUP.md#L56-L90) |

---

## 2. Graceful Degradation Verification

1. **Model Quota Exhausted (`429` / `500` / Unconfigured Keys):** **CONFIRMED (PASS)**
   - Verified by `AiAuditServiceTest.shouldTriggerOfflineHeuristicFallbackWhenServerReturns429Or500` and `shouldTriggerOfflineHeuristicFallbackWhenApiKeyIsMissing`, plus the live ephemeral JAR test (`GEMINI_API_KEY=""`, `GROQ_API_KEY=""`) where deterministic AST (`AT001`, `AT002`) + offline heuristic completed the PR audit with zero exceptions and posted a clean `<25`-line simulation comment (`Intent check unavailable` in <25 lines).
2. **Database Waking Up (Neon / Supabase Scale-to-Zero):** **FIXED & STATICALLY VERIFIED (PARTLY PASS / CAVEAT)**
   - Added `initialization-fail-timeout: 45000` and `connection-timeout: 30000` in [application-prod.yml](../backend/src/main/resources/application-prod.yml#L24-L25) so Hikari waits cleanly up to 45s on startup rather than crashing at `1ms`.
   - **Operational Caveat:** GitHub webhooks expire after `10s`. If both Render (`30–50s`) and Neon (`2–8s`) are asleep simultaneously when a webhook fires, GitHub marks the first delivery timed out unless the user pings `/api/webhooks/github/ping` or triggers redelivery.
3. **Host Asleep (Render Free Web Service):** **FIXED & PARTLY VERIFIED**
   - Raised frontend `apiClient` timeout from `10s` to `45s` ([frontend/src/api/client.ts](../frontend/src/api/client.ts#L8)) and switched `checkHealth()` to `GET /api/webhooks/github/ping` (so API key gating or empty DB never causes false "Backend Offline" banners while waking).
   - Fixed [docker-compose.yml](../docker-compose.yml#L49) healthcheck from `/api/audits` (which returned `401` when `AGENTTRACE_API_KEY` was set) to `/api/webhooks/github/ping` and added `DASHBOARD_URL` / `AGENTTRACE_API_KEY` env passthrough + added them to [render.yaml](../render.yaml#L50-L53).

---

## 3. Execution Results: Docker Compose & Clean Zero-Cost Signed Webhook E2E

### A. Docker Compose Check (`docker compose up --build`)
- **Result:** **BLOCKED / NOT EXECUTED IN THIS ENVIRONMENT**
- **Observed Command Output:**
  - `docker version` -> `docker : The term 'docker' is not recognized as the name of a cmdlet...`
  - `Test-Path "C:\Program Files\Docker\Docker\resources\bin\docker.exe"` -> `False`
- **Assessment:** Docker Engine / Docker Compose CLI is **not installed** on this Windows host, so live container builds (`backend/Dockerfile`, `frontend/Dockerfile`, `postgres:16-alpine`) could **not** be executed here. Static review + healthcheck/context fixes (`docker-compose.yml`, `.dockerignore`, `frontend/nginx.conf`) were applied cleanly. Must be executed on a Docker-enabled host before production sign-off.

### B. Zero-Cost Packaged Backend JAR + Signed Webhook E2E Test
- **Result:** **PASS (Observed live execution)**
- **Command & Config:** Built via `mvn clean package` (`65/65` tests passing), launched `backend/target/agenttrace-backend-0.0.1-SNAPSHOT.jar` with `-XX:+UseG1GC -XX:MaxRAMPercentage=75.0 --server.port=18080`, `GEMINI_API_KEY=""`, `GROQ_API_KEY=""`, `GITHUB_TOKEN=""`, in-memory H2 (`MODE=PostgreSQL`), and ran `.\scripts\simulate-pr-webhook.ps1 -Preset violation -BaseUrl http://localhost:18080 -Secret agenttrace-development-secret`.
- **Observed Output:**
  - `GET http://localhost:18080/api/webhooks/github/ping` -> `HEALTHY` (`hmacVerificationReady=true`)
  - Signed webhook `POST /api/webhooks/github` (`X-Hub-Signature-256`) -> **`202 Accepted`** (Audit ID `3dbaf784-d28f-4b67-a706-ac5ee049b11d`)
  - Async pipeline -> **`Status: COMPLETED`**, **`Intent Score: 40%`**, **`Flagged Risks: 3`** (`AT001` dropped `@PreAuthorize`, `AT001` dropped `@Transactional`, `AT002` dropped null check), zero crashes with absent tokens, ephemeral JVM stopped cleanly afterward.
