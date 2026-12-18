# AgentTrace Release Scorecard (`RELEASE_SCORECARD`)

- **Date:** 2026-12-18 (`09:19 +05:30`)
- **Commit Baseline Evaluated:** `4df41727c15b4dab24de9f825d0b9a977616ec45` + verified working-tree fixes (`mvn clean package`: `65/65` tests passed; `frontend npm run build`: `0` errors)
- **Overall Release Decision:** **NO-GO** *(3 explicit blocking items listed below — all code builds cleanly and tests pass, but operational/history/Docker sign-offs remain open)*

---

## 1. Checks 1–6 Summary Scorecard

| Check | Title | Report | Verdict | Verified Command / Test Evidence | Open Issues |
| :-: | :--- | :--- | :---: | :--- | :--- |
| **1** | README & Docs Truth Check | [CHECK_README.md](./CHECK_README.md) | **PASS** *(remediated during Check 4)* | Audited `README.md`, `docs/LIVE_GITHUB_SETUP.md`, `docs/QUICKSTART.md`, `docs/agenttrace.schema.json`. Updated `README.md` & `docs/agenttrace.schema.json` in Check 4 to eliminate false/stale claims and document CLI, `.agenttrace.yml`, `/api/approvals`, and short comments. | `docs/LIVE_GITHUB_SETUP.md` still references the older verbose PR comment sections (`lines 148-153`), and root `LICENSE` file is still missing (`Test-Path LICENSE` -> `False`). |
| **2** | End-to-End Flow & Correctness Check | [CHECK_FLOW.md](./CHECK_FLOW.md) | **PASS** *(core flaw fixed)* | Traced all 12 pipeline stages. Fixed the critical flaw where LLM output could drop deterministic Tier-1 findings (`PrAuditOrchestrationService`, `JavaAstAnalysisService`, `AstAnalysisResult`). Verified via `mvn clean package` (`65/65` passed). | Backend uses unified `.diff` hunks (`GitHubDiffService`) rather than full base/head file blobs (misses `AT003` sibling context & malformed hunk wrappers in Mode 2); backend does not use GitHub Check Runs API (`check-runs`); `fetchPrDiff` lacks `MockWebServer` tests. |
| **3** | Security Audit & Hardening | [CHECK_SECURITY.md](./CHECK_SECURITY.md) | **FAIL (Blocker in Git History)** | Code fixes verified by `SecurityHardeningRegressionTest` (`6/6` passed): `prod` refuses default webhook secret, prompt injection cannot suppress Tier-1 findings, `GitHubIdentifierValidator` blocks path traversal/SSRF, `ApiSecurityFilter` enforces API keys, CORS scoped cleanly, `2 MiB` webhook / `5 MiB` diff / `100` page limits enforced, `npm audit fix` applied. | **Blocker:** Commit `a488e34` in git history still retains local DB password (`Tejas@...`). Remaining `npm audit` items: upstream `monaco-editor` transitive `dompurify` (`high`) and dev-only `esbuild`/`vite` (requires breaking Vite 8 upgrade). |
| **4** | Daily-Use UX Walkthrough | [CHECK_UX.md](./CHECK_UX.md) | **PASS** | Timed fresh CLI run on temp copy of `benchmark/h2h/sample-spring-app`: `20.82s` build + `2.20s` scan = **23s** (`< 10 min`). Fixed Top 5 friction points (`README.md`, `TextReportFormatter`, `action.yml`, `.env.example`, `AuditReportFormatter`, `agenttrace.schema.json`). Verified PR comments stay `< 25` lines (`AuditReportFormatterTest`, `MarkdownReportFormatterTest`) and `/agenttrace accept` turns checks green in one command (`SuppressionAndPermissionTest`). | Automated H2H scorecard columns (`CodeRabbit`, `Greptile`) remain blank until run against a live GitHub repo. |
| **5** | Accuracy & Out-of-Sample Check | [RESULTS.md](../benchmark/RESULTS.md) | **PASS** *(CLI & Offline Backend verified; Live LLM not run)* | Executed `AccuracyBenchmarkEvaluationTest` + `AgentTraceCliBenchmarkTest`: **Mode 1 CLI** `100%` precision, `100%` recall (`8/8`), `0%` clean FPR (`0/4`), `431.11ms` avg, `0` tokens; **Mode 2 Backend Offline** `100%` precision, `75%` recall (`6/8`), `0%` clean FPR (`0/4`, fixed Scenario 07 FP), `51.98ms` avg, `0` tokens; 3 independent out-of-sample tests added (`Tier1RuleEngineTest`, `AiAuditServiceTest`). | Live Mode 3 (`Gemini` / `Groq` API) was **not** executed due to absent API keys; Mode 2 unified-diff misses Scenarios `08` and `12` (`GitHubDiffService` full-file fetch proposed). |
| **6** | Free-Tier & Deployment Check | [CHECK_DEPLOY.md](./CHECK_DEPLOY.md) | **FAIL (Docker Blocked)** | Fixed Hikari DB wake-up (`initialization-fail-timeout: 45000`), frontend cold-start timeout (`45s` + ping check), `docker-compose.yml` `/ping` healthcheck, and `render.yaml`. Verified zero-cost packaged `backend` JAR (`18080`) + `simulate-pr-webhook.ps1` -> `HTTP 202` -> `COMPLETED` (`Score: 40%`, `Risks: 3`). | **Blocker:** `docker compose up --build` could **not** run because Docker is not installed on this Windows host (`docker` command missing). Also, cold Render+Neon >`10s` can exceed GitHub's initial webhook delivery timeout. |

---

## 2. Explicit Check 7 Verification Items

| Verification Item | Status | Observed Evidence |
| :--- | :---: | :--- |
| **`README.md` links to `benchmark/RESULTS.md` and `benchmark/h2h/SCORECARD.md`** | **PASS** | Links added in [README.md](../README.md#L170-L174); `Test-Path benchmark/RESULTS.md` (`True`) and `Test-Path benchmark/h2h/SCORECARD.md` (`True`). |
| **Zero secrets exist anywhere in the repo (working tree + git history)** | **FAIL** | `git grep` across working tree shows `0` real secrets (only placeholder `ghp_yourPersonalAccessTokenHere` in `docs/LIVE_GITHUB_SETUP.md:129`), **but** git commit `a488e34` in branch history still contains a hardcoded local PostgreSQL credential. |
| **Every demo screenshot matches the current UI** | **FAIL / N/A** | `Get-ChildItem -Recurse -Include *.png,*.jpg,*.jpeg,*.webp,*.gif` (excluding `node_modules`/`target`/`.git`) found **0 screenshot files** in the repository. No verified UI screenshots exist yet. |
| **Latest Build & Test Runs** | **PASS** | `mvn clean package`: **65/65 passed** (`core`: 7, `cli`: 5, `backend`: 53; `0` failures/errors/skipped). `frontend npm run build`: `tsc -b && vite build` succeeded with `0` errors. Live JAR + signed webhook E2E: `202 Accepted` -> `COMPLETED` (`3` findings, exit `0`). |

---

## 3. Release Decision: **NO-GO** (Blocking Items to Clear Before Release)

1. **Purge & Rotate Historical Secret (`a488e34`):** Rotate the local PostgreSQL password that was committed in `a488e34` and rewrite/purge commit `a488e34` from remote git history (`git filter-repo` / BFG + force push) so `git log -S` yields zero exposed credentials.
2. **Run `docker compose up --build` + Signed Webhook Verification on a Docker Host:** Execute `docker compose up --build` from a clean clone on a machine with Docker Desktop / Docker Engine installed, send a signed webhook via `scripts/simulate-pr-webhook.sh` / `.ps1`, and record observed container health + HTTP 202 output in `CHECK_DEPLOY.md`.
3. **Add Missing Repo Artifacts (`LICENSE` & Verified UI Screenshots) and Sync `LIVE_GITHUB_SETUP.md`:** Add the Apache 2.0 `LICENSE` file at repo root (referenced previously) and add up-to-date UI screenshots of the `PR Audits`, `Audit Detail`, and `Accepted Risks` views (plus update `docs/LIVE_GITHUB_SETUP.md` PR comment section lines 148–153).
