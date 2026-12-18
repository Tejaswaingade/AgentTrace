# Documentation Truth Check (`README.md` & `/docs`)

> **Scope:** Fact-check of [README.md](../README.md), [docs/LIVE_GITHUB_SETUP.md](./LIVE_GITHUB_SETUP.md), [docs/QUICKSTART.md](./QUICKSTART.md), and [docs/agenttrace.schema.json](./agenttrace.schema.json) against the actual codebase.  
> **Code changes made:** None (read-only audit).

---

## Summary Verdict Counts

| Verdict | Count | Meaning |
| :--- | :---: | :--- |
| **TRUE** | 25 | Fully matches implementation and repository files. |
| **PARTLY TRUE** | 16 | Core behavior exists, but docs omit gates/caveats, contain minor version/syntax drift, or simplify behavior. |
| **FALSE** | 10 | Documented feature, file, rule, behavior, or response does not exist or has been replaced/removed. |

---

## 1. Detailed Claim Verification Table

### A. Project Identity, Badges, License & Supported Languages

| ID | Doc & Location | Category | Claim | Verdict | Evidence |
| :--- | :--- | :--- | :--- | :---: | :--- |
| A1 | `README.md:6-11` | Tech Stack | Java 21, Spring Boot 3.3.5, React 18, Vite 5.4, Docker Compose | **TRUE** | [backend/pom.xml](../backend/pom.xml#L9-L21) (`spring-boot-starter-parent` `3.3.5`, `<java.version>21</java.version>`), [frontend/package.json](../frontend/package.json#L20-L32) (`react` `^18.3.1`, `vite` `^5.4.11`), [docker-compose.yml](../docker-compose.yml). |
| A2 | `README.md:10, 71` | Tech Stack | PostgreSQL 16+ database | **TRUE** | [docker-compose.yml](../docker-compose.yml#L5) uses `postgres:16-alpine`; [backend/pom.xml](../backend/pom.xml#L45-L47) includes `org.postgresql:postgresql` (`Test` profile uses H2 in PostgreSQL mode). |
| A3 | `README.md:12, 271` | Legal / Repo | Licensed under Apache License 2.0 with `[LICENSE](LICENSE)` link | **FALSE** | No `LICENSE` file exists at the repository root; clicking `[LICENSE](LICENSE)` in `README.md` yields a broken link. |
| A4 | `README.md:28-29, 62` | Supported Languages | AST inspection uses JavaParser 3.26 for Java code + config files; no explicit supported-languages matrix | **PARTLY TRUE** | [core/pom.xml](../core/pom.xml#L17) and [backend/pom.xml](../backend/pom.xml#L24) use JavaParser `3.26.2` configured for Java 21 in [Tier1RuleEngine.java](../core/src/main/java/com/agenttrace/core/engine/Tier1RuleEngine.java#L112-L114). AST rules only parse `.java` (`DiffFileChunk.isJavaFile()`) plus `application*.yml`/`yaml`/`properties` (`isConfigFile()` in [DiffFileChunk.java](../core/src/main/java/com/agenttrace/core/model/DiffFileChunk.java#L12-L25)). Non-Java languages (JS/TS/Python/Go) are not parsed by AST rules unless matched via `.agenttrace.yml` `protectedPaths` globs. |

---

### B. Core Features & Dashboard Capabilities

| ID | Doc & Location | Category | Claim | Verdict | Evidence |
| :--- | :--- | :--- | :--- | :---: | :--- |
| B1 | `README.md:28, 60-66` | Features | Two-tier verification: Tier 1 AST visitor (`JavaAstAnalysisService`) + Tier 2 LLM intent check (`AiAuditService`) producing 0-100% score | **TRUE** | [PrAuditOrchestrationService.java](../backend/src/main/java/com/agenttrace/service/PrAuditOrchestrationService.java#L99-L148) runs `JavaAstAnalysisService` (backed by `Tier1RuleEngine`) and `AiAuditService` (with heuristic fallback), storing `intentMatchScore` in `audit_records`. |
| B2 | `README.md:28` | Features | Generates a 3-column blast-radius dependency graph (`[Class] -> [Methods] -> [Endpoints]`) from AST diffs | **PARTLY TRUE** | [BlastRadiusGraph.tsx](../frontend/src/components/BlastRadiusGraph.tsx#L64-L199) renders 3 XYFlow columns using AST `className` and `modifiedMethods`, but if `modifiedMethods` is empty it defaults to synthetic placeholders (`['executePipeline()', 'validateInvariants()']`), and every 3rd-column node hardcodes `/api/v1/orders/refund` (`REST Controller Endpoint`, line 181) rather than extracting real endpoint routes from AST. |
| B3 | `README.md:88-91` | Features | Dashboard includes 3D Holographic Integrity Shield Orb, XYFlow Blast Radius Graph, Monaco Diff Inspector, Risk Register Accordion | **PARTLY TRUE** | [HolographicShield3D.tsx](../frontend/src/components/HolographicShield3D.tsx), [BlastRadiusGraph.tsx](../frontend/src/components/BlastRadiusGraph.tsx), and [RiskRegister.tsx](../frontend/src/components/RiskRegister.tsx) exist. However, [DiffInspector.tsx](../frontend/src/components/DiffInspector.tsx#L26-L61) does **not** render the PR's actual unified diff; it displays a hardcoded template Java method (`SampleClass.executeProcess`) annotated with `droppedAnnotations`. |
| B4 | `README.md:92` | Features | Dashboard includes a "Webhook Simulation Cockpit (Instant test without ngrok)" | **FALSE** | There is no Webhook Simulation modal or demo-seeding UI control left in `frontend/src/` ([Navbar.tsx](../frontend/src/components/Navbar.tsx), [App.tsx](../frontend/src/App.tsx)). Only `WebhookSetupModal` and `GsdMissionControlModal` remain. |
| B5 | `README.md:72-74` | Architecture | PostgreSQL stores `audit_records`, `class_modification_records`, and `audit_risk_findings` | **TRUE** | Confirmed by `@Table(name = ...)` in [AuditRecord.java](../backend/src/main/java/com/agenttrace/entity/AuditRecord.java#L37), `ClassModificationRecord`, and [AuditRiskFinding.java](../backend/src/main/java/com/agenttrace/entity/AuditRiskFinding.java#L37). |
| B6 | `docs/LIVE_GITHUB_SETUP.md:148-153` | Features | Auto-posted PR comment renders `Intent Match Score`, `Executive AI Summary`, `AST Blast Radius Table`, and `Flagged Integrity Risks` | **FALSE** | [AuditReportFormatter.java](../backend/src/main/java/com/agenttrace/service/AuditReportFormatter.java#L50-L169) was redesigned to post a short comment (<25 lines) containing: one-line verdict, severity counts, top 3 findings (with file, line, 1-sentence explanation, suggested fix) + hidden count, conditional requirements checklist, trace link (`/?auditId=...`), and a collapsed `<details>` block. It updates a single comment via `<!-- agenttrace-pr-audit -->` ([GitHubPrCommentService.java](../backend/src/main/java/com/agenttrace/service/GitHubPrCommentService.java#L104-L180)). |
| B7 | `README.md:136` | Features | Running `mvn spring-boot:run` launches backend "with automated database seeding" | **FALSE** | [DatabaseSeeder.java](../backend/src/main/java/com/agenttrace/config/DatabaseSeeder.java#L30) is guarded by `@ConditionalOnProperty(name = "agenttrace.demo.enabled", havingValue = "true")`, and both [application.yml](../backend/src/main/resources/application.yml#L29) and [application.properties](../backend/src/main/resources/application.properties#L21) default `DEMO_MODE_ENABLED` to `false`. |
| B8 | `README.md` (entire file) | Missing Features | Documents newer implemented features: standalone CLI (`agenttrace check`), GitHub Action (`action.yml`), `.agenttrace.yml` config, inline approvals (`/agenttrace accept`), `Accepted Risks` dashboard view | **FALSE** (Omission) | None of these implemented features (`core/`, `cli/`, `action.yml`, `.agenttrace.yml.example`, `SuppressionService.java`, `ApprovalsController.java`, `AcceptedRisksView.tsx`) are mentioned in `README.md` (they only appear partially in `docs/QUICKSTART.md` and `docs/agenttrace.schema.json`). |
| B9 | `docs/QUICKSTART.md:20` | Features | GitHub Action updates one PR comment (`<!-- agenttrace-pr-audit -->`), generates `agenttrace.sarif` (SARIF 2.1.0), and fails when finding meets `--fail-on warning` | **PARTLY TRUE** | [action.yml](../action.yml#L68-L130) runs `--format sarif`, `--format markdown`, updates a single comment matching `<!-- agenttrace-pr-audit -->`, and exits using `inputs.fail-on` (default `"warning"`). **Caveat:** Because `action.yml` always passes `--fail-on "${{ inputs.fail-on }}"` ([action.yml](../action.yml#L84)), it overrides any `failOn` setting inside a repo's `.agenttrace.yml` ([AgentTraceCli.java](../cli/src/main/java/com/agenttrace/cli/AgentTraceCli.java#L118)). |

---

### C. AST Rules & Detection Engine

| ID | Doc & Location | Category | Claim | Verdict | Evidence |
| :--- | :--- | :--- | :--- | :---: | :--- |
| C1 | `README.md:20, 255` | Rules | **CRITICAL - Dropped Security Boundaries:** flags removing `@Transactional`, `@PreAuthorize`, `@RolesAllowed`, or `@Secured` | **TRUE** | `AT001` in [Tier1RuleEngine.java](../core/src/main/java/com/agenttrace/core/engine/Tier1RuleEngine.java#L68-L73,L266-L277) monitors `CRITICAL_ANNOTATIONS` (`Transactional`, `PreAuthorize`, `Secured`, `RolesAllowed`) as `CRITICAL`, plus `Valid`, `Validated`, `NotNull` as `WARNING`. |
| C2 | `docs/QUICKSTART.md:67` | Rules | `AT001` flags removed `@PreAuthorize`, `@Secured`, `@RolesAllowed`, `@Transactional`, `@Valid`, or `@NotNull` | **PARTLY TRUE** | True, and `Tier1RuleEngine.java` line 64 also monitors `@Validated` by default (plus custom `.agenttrace.yml` `protectedAnnotations`). |
| C3 | `README.md:21, 256` | Rules | **WARNING - Defensive Invariant Erosion:** deletion of `Objects.requireNonNull()`, parameter validation guards, or **empty-collection checks** | **PARTLY TRUE** | [Tier1RuleEngine.java](../core/src/main/java/com/agenttrace/core/engine/Tier1RuleEngine.java#L637-L685) (`AT002`) detects removed `Objects.requireNonNull()`, removed `== null` / `!= null` checks, and added empty `catch {}` blocks. It does **not** detect "empty-collection checks". Also note `AT002` is automatically suppressed when Bean Validation annotations (`@NotNull`, `@NotBlank`, `@NotEmpty`, `@Valid`, `@Validated`) are added in the same PR ([Tier1RuleEngine.java](../core/src/main/java/com/agenttrace/core/engine/Tier1RuleEngine.java#L170-L176)). |
| C4 | `docs/QUICKSTART.md:68` | Rules | `AT002` checks `Objects.requireNonNull` / `if (x == null)` / empty `catch {}` and suppresses when migrated to Bean Validation | **TRUE** | Matches [Tier1RuleEngine.java](../core/src/main/java/com/agenttrace/core/engine/Tier1RuleEngine.java#L170-L176,L652-L684). |
| C5 | `docs/QUICKSTART.md:69` | Rules | `AT003` flags new controller endpoints added without authorization where sibling endpoints have `@PreAuthorize` / `@Secured` / `@RolesAllowed` | **TRUE** | Matches `RULE_MISSING_ENDPOINT_AUTH` (`AT003`) in [Tier1RuleEngine.java](../core/src/main/java/com/agenttrace/core/engine/Tier1RuleEngine.java#L75-L79,L298). |
| C6 | `docs/QUICKSTART.md:70` | Rules | `AT004` flags `SecurityConfig` disabling CSRF or `anyRequest().permitAll()` | **TRUE** | Matches `detectSecurityConfigWeakening` in [Tier1RuleEngine.java](../core/src/main/java/com/agenttrace/core/engine/Tier1RuleEngine.java#L508-L557). |
| C7 | `README.md:257` | Rules | **CRITICAL - Unrequested Scope Creep:** AST visitor flags modifying `SecurityConfig`, `application.yml`, **Dockerfiles** without mention in PR title/description | **PARTLY TRUE** | In `core`, `Tier1RuleEngine` (`AT004` / `AT005`) flags `SecurityConfig` weakening (`CRITICAL`), `security.auth.enabled=false` (`CRITICAL`), and Hikari pool-size edits in `application*.yml`/`yaml`/`properties` (`WARNING`). It does **not** inspect `Dockerfile` changes unless explicitly listed in `.agenttrace.yml` `protectedPaths`, and Tier-1 rules do not read PR titles/descriptions. Only the Tier-2 offline heuristic in [AiAuditService.java](../backend/src/main/java/com/agenttrace/service/AiAuditService.java#L319-L327) checks PR title vs. `SecurityConfig`/`pom.xml`/`application.yml` (`WARNING`, not `Dockerfile`). |
| C8 | `README.md:23, 258` | Rules | **Phantom APIs:** AST visitor detects invoking method signatures or classes missing from the project classpath | **FALSE** | Neither [Tier1RuleEngine.java](../core/src/main/java/com/agenttrace/core/engine/Tier1RuleEngine.java) nor [JavaAstAnalysisService.java](../backend/src/main/java/com/agenttrace/service/JavaAstAnalysisService.java) resolves classpaths or checks phantom APIs. `PHANTOM_API` only appears as a prompt instruction to the LLM in [AiAuditService.java](../backend/src/main/java/com/agenttrace/service/AiAuditService.java#L220) (and never triggers in deterministic Tier-1 or offline mode). |
| C9 | `docs/agenttrace.schema.json:38-41, 68-71` vs `.agenttrace.yml.example` | Config Schema | `failOn` and `severity` JSON Schema enums strictly allow only uppercase (`CRITICAL`, `WARNING`, `INFO`, `NONE`) | **PARTLY TRUE** | [AgentTraceConfigLoader.java](../core/src/main/java/com/agenttrace/core/config/AgentTraceConfigLoader.java#L159-L207) normalizes with `.toUpperCase(Locale.ROOT)` so both lowercase and uppercase YAML work at runtime, while [docs/agenttrace.schema.json](./agenttrace.schema.json#L40,L70) rejects lowercase values (e.g., `failOn: warning`) in YAML/IDE schema validators. |

---

### D. AI Model Names

| ID | Doc & Location | Category | Claim | Verdict | Evidence |
| :--- | :--- | :--- | :--- | :---: | :--- |
| D1 | `README.md:29` | Model Names | Uses Google Gemini 1.5 Flash | **TRUE** | Default model `gemini-1.5-flash` configured in [application.yml](../backend/src/main/resources/application.yml#L41), [application.properties](../backend/src/main/resources/application.properties#L24), [application-prod.yml](../backend/src/main/resources/application-prod.yml#L56), and [AgentTraceProperties.java](../backend/src/main/java/com/agenttrace/config/AgentTraceProperties.java#L63). |
| D2 | `README.md:29` | Model Names | Uses Groq Llama 3.3 70B | **TRUE** | Default model `llama-3.3-70b-versatile` configured in [application.yml](../backend/src/main/resources/application.yml#L45), [application.properties](../backend/src/main/resources/application.properties#L27), [application-prod.yml](../backend/src/main/resources/application-prod.yml#L60), and [AgentTraceProperties.java](../backend/src/main/java/com/agenttrace/config/AgentTraceProperties.java#L71). |

---

### E. REST API Endpoints

| ID | Doc & Location | Category | Claim | Verdict | Evidence |
| :--- | :--- | :--- | :--- | :---: | :--- |
| E1 | `README.md:240` | Endpoints | `POST /api/webhooks/github`: Ingests GitHub PR events with HMAC-SHA256 verification. Responds `202 Accepted` | **PARTLY TRUE** | [GitHubWebhookController.java](../backend/src/main/java/com/agenttrace/controller/GitHubWebhookController.java#L96-L265) does verify HMAC and return `202 Accepted` for `pull_request` (`opened`/`synchronize`/`reopened`), **but** it also handles `issue_comment` and `pull_request_review_comment` (`/agenttrace accept`, returning `200 OK` or `403 Forbidden`) and returns `200 OK` for ignored events and `401 Unauthorized` for bad signatures. |
| E2 | `README.md:241`; `docs/LIVE_GITHUB_SETUP.md:160-178` | Endpoints | `GET /api/webhooks/github/ping`: returns gateway health, uptime, repo count, audit count, HMAC readiness JSON | **TRUE** | Exact fields match [GitHubWebhookController.java](../backend/src/main/java/com/agenttrace/controller/GitHubWebhookController.java#L59-L78). |
| E3 | `README.md:242` | Endpoints | `OPTIONS /api/webhooks/github`: Pre-flight CORS handler returns `200 OK` | **TRUE** | Matches [GitHubWebhookController.java](../backend/src/main/java/com/agenttrace/controller/GitHubWebhookController.java#L83-L86). |
| E4 | `README.md:243-245` | Endpoints | `GET /api/audits`, `GET /api/audits/{id}`, `GET /api/audits/repo?name={repo}` | **TRUE** | All three endpoints match [AuditRecordController.java](../backend/src/main/java/com/agenttrace/controller/AuditRecordController.java#L56-L131). |
| E5 | `README.md:246` | Endpoints | `POST /api/audits/seed`: Resets and seeds demo PR telemetry into PostgreSQL | **PARTLY TRUE** | Exists in [AuditRecordController.java](../backend/src/main/java/com/agenttrace/controller/AuditRecordController.java#L136-L150), **but** returns `403 Forbidden` unless `DEMO_MODE_ENABLED=true` (disabled by default). |
| E6 | `README.md:247` | Endpoints | `POST /api/audits/simulate`: Evaluates a custom PR simulation diff directly and stores findings | **PARTLY TRUE** | Exists in [AuditRecordController.java](../backend/src/main/java/com/agenttrace/controller/AuditRecordController.java#L155-L272), **but** returns `403 Forbidden` when `DEMO_MODE_ENABLED=false` and uses hardcoded keyword matching (`hasRole`, `csrf`) rather than the AST/AI orchestration pipeline. |
| E7 | `README.md:238-248` | Endpoints (Missing) | Accepted approvals endpoint `GET /api/approvals?repo={repo}` | **FALSE** (Omission) | Implemented in [ApprovalsController.java](../backend/src/main/java/com/agenttrace/controller/ApprovalsController.java#L20-L35) and consumed by [client.ts](../frontend/src/api/client.ts#L106), but absent from `README.md`. |

---

### F. Environment Variables & Webhook Permissions

| ID | Doc & Location | Category | Claim | Verdict | Evidence |
| :--- | :--- | :--- | :--- | :---: | :--- |
| F1 | `README.md:112, 226` | Env Vars | `GEMINI_API_KEY`, `GITHUB_TOKEN`, `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` | **TRUE** | Consumed in [application.yml](../backend/src/main/resources/application.yml), [application-prod.yml](../backend/src/main/resources/application-prod.yml), [docker-compose.yml](../docker-compose.yml), and [.env.example](../.env.example). |
| F2 | `README.md:200`; `docs/LIVE_GITHUB_SETUP.md:111` | Env Vars | `GITHUB_WEBHOOK_SECRET` defaults to `agenttrace-development-secret` | **TRUE** | Matches [application.yml](../backend/src/main/resources/application.yml#L33), [application.properties](../backend/src/main/resources/application.properties#L15), and [AgentTraceProperties.java](../backend/src/main/java/com/agenttrace/config/AgentTraceProperties.java#L25). |
| F3 | `README.md:221-233`; `.env.example` | Env Vars (Incomplete) | Documents all secrets/env vars needed across Docker/Cloud/runtime | **PARTLY TRUE** | `GROQ_API_KEY`, `AI_PROVIDER`, `GEMINI_MODEL`, `CORS_ALLOWED_ORIGINS`, `DEMO_MODE_ENABLED`, `DASHBOARD_URL`, `GITHUB_API_BASE_URL`, and `WEBHOOK_SECRET` (legacy alias in `application-prod.yml`) are supported in config files ([application.yml](../backend/src/main/resources/application.yml), [application-prod.yml](../backend/src/main/resources/application-prod.yml)), yet `DASHBOARD_URL`, `AI_PROVIDER`, `DEMO_MODE_ENABLED`, and `GROQ_API_KEY` are missing from `README.md` deployment steps or `.env.example`. |
| F4 | `README.md:201`; `docs/LIVE_GITHUB_SETUP.md:113` | Webhook Config | "Check only **Pull requests**" in GitHub Webhook events | **PARTLY TRUE** | Works for PR open/sync audits, but misses **Issue comments** (`issue_comment`) and **Pull request review comments** (`pull_request_review_comment`) now required by [GitHubWebhookController.java](../backend/src/main/java/com/agenttrace/controller/GitHubWebhookController.java#L116-L119) for `/agenttrace accept` inline suppressions. |
| F5 | `docs/LIVE_GITHUB_SETUP.md:125-126` | GitHub PAT Permissions | Fine-grained PAT only needs `Pull requests: Read and write` | **PARTLY TRUE** | Sufficient for public PR diff fetching & comment posting, but [GitHubPermissionService.java](../backend/src/main/java/com/agenttrace/service/GitHubPermissionService.java#L44) calls `GET /repos/{owner}/{repo}/collaborators/{username}/permission`, and private repos require `Contents: Read` / collaborator permission access ([.env.example](../.env.example#L31) notes classic `'repo'` scope). |

---

### G. CLI Commands, Simulation Scripts & Local Dev Commands

| ID | Doc & Location | Category | Claim | Verdict | Evidence |
| :--- | :--- | :--- | :--- | :---: | :--- |
| G1 | `README.md:116-125` | Commands / Deploy | `docker compose up --build` starts `postgres` (`5432`), `backend` (`8080`), `frontend` Nginx (`3000`) | **TRUE** | Confirmed in [docker-compose.yml](../docker-compose.yml#L4-L66), [backend/Dockerfile](../backend/Dockerfile), [frontend/Dockerfile](../frontend/Dockerfile), and [frontend/nginx.conf](../frontend/nginx.conf#L17-L41). Note that `backend` defaults `DATABASE_PASSWORD` to `changeme` in Compose if `.env` is absent. |
| G2 | `README.md:133-135` | Commands | Running local backend without Docker via `cd backend && mvn spring-boot:run` | **PARTLY TRUE** | Because [backend/pom.xml](../backend/pom.xml#L57-L60) depends on `com.agenttrace:agenttrace-core:1.0.0` (and its parent is `spring-boot-starter-parent`, not the root reactor `pom.xml`), running `mvn spring-boot:run` inside `backend/` on a clean clone fails unless `mvn -pl core install` is run from the root first. Also requires a running PostgreSQL instance matching `DATABASE_PASSWORD` (empty by default in `application.yml`). |
| G3 | `README.md:140-144` | Commands | Running frontend via `cd frontend && npm install && npm run dev` serves on `:5173` and proxies `/api` to `:8080` | **TRUE** | Confirmed in [frontend/package.json](../frontend/package.json#L7) and [frontend/vite.config.ts](../frontend/vite.config.ts#L8-L14). |
| G4 | `README.md:154-176` | Commands | `./scripts/simulate-pr-webhook.sh violation\|clean\|creep` and `.\scripts\simulate-pr-webhook.ps1 -Preset violation\|clean\|creep` post signed HMAC payloads and expect HTTP 202 | **TRUE** | Verified in [scripts/simulate-pr-webhook.sh](../scripts/simulate-pr-webhook.sh#L14-L100) and [scripts/simulate-pr-webhook.ps1](../scripts/simulate-pr-webhook.ps1#L17-L92). |
| G5 | `docs/LIVE_GITHUB_SETUP.md:83-85` | Commands | `cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=relay` activates `relay` profile | **PARTLY TRUE** | [RelayProfileRunner.java](../backend/src/main/java/com/agenttrace/config/RelayProfileRunner.java#L16) activates on `@Profile("relay")` (no `application-relay.yml` exists, it uses default `application.yml`). Same multi-module caveat as G2 (`core` must be installed to `~/.m2` first on a fresh clone). |
| G6 | `docs/QUICKSTART.md:39-42` | Commands | `mvn -pl cli -am package -DskipTests` then `./cli/bin/agenttrace check main..HEAD` | **TRUE** | [cli/pom.xml](../cli/pom.xml#L75) shades `cli/target/agenttrace-cli.jar` and [cli/bin/agenttrace](../cli/bin/agenttrace) invokes it (`cli/bin/agenttrace.cmd` exists for Windows, though unmentioned in `QUICKSTART.md`). |
| G7 | `docs/QUICKSTART.md:49-61` | Commands | Supports `--format json\|sarif\|markdown\|text`, `--out`, `--repo`, `--fail-on` | **TRUE** | Verified in [AgentTraceCli.java](../cli/src/main/java/com/agenttrace/cli/AgentTraceCli.java#L56-L86); also supports `--config` (not shown in examples). |

---

### H. Cloud Deployment Guides

| ID | Doc & Location | Category | Claim | Verdict | Evidence |
| :--- | :--- | :--- | :--- | :---: | :--- |
| H1 | `README.md:216-226` | Deployment | Render Blueprint reads `render.yaml`, builds `backend/Dockerfile`, and prompts for `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `GEMINI_API_KEY` | **PARTLY TRUE** | Matches [render.yaml](../render.yaml#L8-L41), which also sets `SPRING_PROFILES_ACTIVE=prod`, `DEMO_MODE_ENABLED=false`, `healthCheckPath: /api/webhooks/github/ping`, and prompts (`sync: false`) for `GITHUB_TOKEN` and `GROQ_API_KEY` as well. Notice `DASHBOARD_URL` is not yet in `render.yaml` (`full trace` links in PR comments will default to `http://localhost:5173` unless added). |
| H2 | `README.md:228-232` | Deployment | Vercel uses `frontend` Root Directory + Vite preset and `frontend/vercel.json` to handle SPA routing and `/api/*` proxy to your Render backend | **PARTLY TRUE** | [frontend/vercel.json](../frontend/vercel.json#L4-L12) exists and rewrites `/api/(.*)` -> `https://agenttrace-backend.onrender.com/api/$1`. However, that Render hostname is hardcoded, so any user deploying their own Render service must manually edit `frontend/vercel.json` (and update `CORS_ALLOWED_ORIGINS` in `render.yaml`) or their API proxy will point to the author's URL. |

---

## 2. Unsourced Statistics & Competitor Claims

Per review guidelines, the following statements in `README.md` and `/docs` cite unverified metrics or unsubstantiated competitor/tool comparisons and have **no backing source or benchmark data** in the repository:

| Location | Exact Claim | Issue |
| :--- | :--- | :--- |
| `README.md:18` | *"Coding agents, Copilots, and LLMs have enabled engineers to produce **10x more code**—but code review capacity has hit a ceiling."* | **"10x more code"** is an unsourced statistic with no citation; references "Copilots" as a competitor/tool category. |
| `README.md:25` | *"Traditional CI linters (Checkstyle, Spotless) **only check code style**, while standard LLM bots leave **spammy, unreliable** conversational comments."* | Unsourced competitor/tool generalization (Checkstyle enforces AST coding/complexity/bug checks beyond whitespace, not "only code style"; generic characterization of unnamed LLM bots). *(Note: if referencing head-to-head results later, see [benchmark/h2h/SCORECARD.md](../benchmark/h2h/SCORECARD.md), which is currently empty.)* |
| `docs/LIVE_GITHUB_SETUP.md:148` | *"**Within 5 seconds**, check the PR conversation"* | Unsourced latency claim (actual latency depends on GitHub diff size, Gemini/Groq API response time, and Render free-tier cold starts which can exceed 30–50s). |

---

## 3. Required Edits Checklist

### `README.md`
1. **Add Apache 2.0 `LICENSE` file** at repo root (or remove/fix the license badge and `README.md:271` `[LICENSE](LICENSE)` link).
2. **Fix AST Rules section (`README.md:251-259`):**
   - Remove **Phantom APIs** from the "AST visitor" rules list (state clearly it is an LLM prompt check only, not a deterministic Tier-1 AST/classpath check).
   - Clarify `AT001` (`@Valid`, `@Validated`, `@NotNull` also monitored) and `AT002` (checks `Objects.requireNonNull()`, `== null` / `!= null`, and empty `catch {}` blocks; does **not** check "empty-collection checks").
   - Clarify `AT004`/`AT005`: AST rules check `SecurityConfig` and `application*.yml`/`properties` (`Dockerfile` is not inspected by default unless added via `.agenttrace.yml` `protectedPaths`).
3. **Add a Supported Languages section** explicitly stating Tier-1 AST analysis targets **Java (up to Java 21)** and **Spring YAML/Properties configs**, plus generic glob matching via `.agenttrace.yml` `protectedPaths`.
4. **Update UI & Architecture claims (`README.md:28, 88-93`):**
   - Remove **"Webhook Simulation Cockpit"** from the dashboard diagram (no longer present in UI).
   - Accurately describe `BlastRadiusGraph` (`Class -> Methods` from AST; endpoint nodes currently use placeholder routing) and `DiffInspector` (structural delta preview rather than raw PR file source).
5. **Fix Local Development backend command (`README.md:133-136`):**
   - Replace *"with automated database seeding"* (disabled unless `DEMO_MODE_ENABLED=true`).
   - Show building `core` first (`mvn -pl backend -am spring-boot:run` from repo root, or `mvn install -DskipTests` before `cd backend && mvn spring-boot:run`), and note PostgreSQL + `DATABASE_PASSWORD` setup.
6. **Update Webhook Setup & REST API table (`README.md:201, 238-248`):**
   - Document `issue_comment` and `pull_request_review_comment` webhook events alongside `pull_request` for `/agenttrace accept`.
   - Document `GET /api/approvals`, `403` demo gating on `/api/audits/seed` and `/api/audits/simulate`, and `issue_comment` (`200`/`403`) on `POST /api/webhooks/github`.
   - Add sections summarizing the standalone **CLI (`agenttrace check`)**, **GitHub Action (`action.yml`)**, **`.agenttrace.yml`**, **Inline Approvals (`/agenttrace accept`)**, and the **Accepted Risks** view.
7. **Update Cloud Deployment (`README.md:221-233`, plus `render.yaml`):**
   - Remind users to update `destination` in `frontend/vercel.json`, `CORS_ALLOWED_ORIGINS`, and `DASHBOARD_URL` (for trace links in PR comments) to match their own Render/Vercel URLs.
8. **Remove or cite unsourced claims (`README.md:18, 25`):**
   - Replace *"10x more code"* with a cited study or neutral phrasing, and rewrite the Checkstyle/Spotless/LLM bot claims factually without unverified generalizations.

### `docs/LIVE_GITHUB_SETUP.md`
1. **Update PR comment preview (`lines 148-154`):** Remove *"Within 5 seconds"* timing guarantee and replace the old 4-section description (`Executive AI Summary`, `AST Blast Radius Table`, etc.) with the actual <25-line short comment format (verdict, severity counts, top 3 findings + fix hints, optional requirements checklist, trace link, collapsed `<details>` block).
2. **Update Webhook Events & Token Permissions (`lines 113, 125-126`):** Instruct users to also enable **Issue comments** / **Pull request review comments** if using `/agenttrace accept`, and note collaborator permission check (`GET /repos/{owner}/{repo}/collaborators/{username}/permission`) + private-repo read requirements.
3. **Update `mvn spring-boot:run` step (`lines 82-85`):** Reference running from root (`mvn -pl backend -am spring-boot:run -Dspring-boot.run.profiles=relay`) or installing `core` first.

### `docs/QUICKSTART.md` & `docs/agenttrace.schema.json`
1. **`docs/QUICKSTART.md`:** Add Windows wrapper usage (`.\cli\bin\agenttrace.cmd check main..HEAD`), document `--config`, and note that `action.yml`'s default `fail-on: warning` overrides `.agenttrace.yml` unless configured explicitly.
2. **`docs/agenttrace.schema.json`:** Update `failOn` and `ruleConfig.severity` schemas to match `AgentTraceConfigLoader`'s case-insensitive parsing (e.g., accept both uppercase and lowercase strings via `anyOf`/case variants or pattern) so `failOn: warning` doesn't trigger IDE schema errors.
