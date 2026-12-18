# Daily-Use & First-Time Developer Experience Check (`CHECK_UX`)

> **Role:** First-time developer installing AgentTrace literally from `README.md` to get a first finding on a sample Java/Spring repository (`benchmark/h2h/sample-spring-app`).

---

## 1. Literal README Walkthrough & Timing Log

| Path Taken | Step-by-Step Outcome | Measured Time |
| :--- | :--- | :---: |
| **Attempt 1 (Old `README.md` literally)** | 1. Cloned repo.<br>2. Looked at `README.md`: saw Docker Compose (`GEMINI_API_KEY`, `GITHUB_TOKEN`, PostgreSQL) and `Local Development: cd backend && mvn spring-boot:run`. **Zero mention** of the 2-minute standalone CLI or `docs/QUICKSTART.md`.<br>3. Tried `cd backend && mvn spring-boot:run` literally -> **FAILED immediately** with `Could not find artifact com.agenttrace:agenttrace-core:jar:1.0.0 in central`.<br>4. Built from root + started PostgreSQL + checked `http://localhost:5173` -> expected *"automated database seeding"* per `README.md:136`, saw empty `0 PRs` because `DEMO_MODE_ENABLED=false`.<br>5. Copied `.env.example` with placeholder `GEMINI_API_KEY=your_gemini_api_key_here` -> non-blank placeholder triggered invalid API key errors instead of clean offline fallback. | **~14–18 min** (blocked twice before first finding) |
| **Attempt 2 (After Top-5 Fixes, from README Quickstart)** | 1. Built standalone CLI: `mvn -pl cli -am package -DskipTests -q` -> **20.82s**.<br>2. Committed a dropped `@Transactional` in a fresh temp git copy of `benchmark/h2h/sample-spring-app`.<br>3. Ran `java -jar cli/target/agenttrace-cli.jar check HEAD~1..HEAD --repo <tmp>` -> **2.2s**, exit code `1`, flagged `[CRITICAL] AT001` with suggested fix & exact next-step commands. | **23.0s total** (`< 10 min` target passed) |

---

## 2. Friction Points Found (Confusing Steps, Missing Prereqs, Unclear Errors, Needless Settings)

1. **Missing standalone quickstart in `README.md` (Confusing / High friction):** New devs want a first finding in seconds without provisioning PostgreSQL, Docker, `.env`, Gemini, or Smee. Standalone CLI & `docs/QUICKSTART.md` were absent from `README.md`.
2. **Broken `cd backend && mvn spring-boot:run` (Missing prerequisite / error):** On a fresh clone without `agenttrace-core` installed in `~/.m2`, running inside `backend/` fails with `Could not find artifact com.agenttrace:agenttrace-core:jar:1.0.0`. Also omitted Java 21 / Maven 3.9 / PostgreSQL 16 / Node 20 prerequisites in Local Development.
3. **Unclear error output when a failing check exits `1` (`TextReportFormatter.java`):** Only printed `[CRITICAL] AT001 file:line - description` and exited `1` with zero remediation hint, zero `--fail-on` context, and no mention of `.agenttrace.yml` or `/agenttrace accept`.
4. **Needless/poisonous placeholder keys in `.env.example` & false seeding claim:** `GEMINI_API_KEY=your_gemini_api_key_here` and `GITHUB_TOKEN=ghp_your_...` caused services to treat keys as configured and hit 401/400 API failures rather than clean offline fallback; `README.md:136` falsely promised auto-seeding.
5. **Silent `.agenttrace.yml` `failOn` override in `action.yml`:** `action.yml` defaulted `fail-on: "warning"` and unconditionally passed `--fail-on warning` to CLI, silently overriding repo `.agenttrace.yml` `failOn` settings.
6. **Undiscoverable false-alarm acceptance inside PR comments:** PR comments did not tell reviewers the one-line `/agenttrace accept <RULE_ID> reason: <explanation>` command.
7. **Schema case mismatch (`docs/agenttrace.schema.json`):** Rejecting lowercase `failOn: warning` / `severity: info` while runtime config parser accepts both cases.

---

## 3. Top 5 UX Fixes Implemented

| # | Fix Implemented | File(s) Modified |
| :-: | :--- | :--- |
| 1 | **Added 2-minute CLI Quickstart to `README.md`**, fixed `mvn -pl backend -am spring-boot:run` command, removed dead links/cockpit claims, added Java/PostgreSQL/Node prerequisites & `/api/approvals` docs. | [README.md](../README.md) |
| 2 | **Added per-finding `Suggested fix` + `What to do next` block** on failing CLI runs (including `/agenttrace accept <RULE_ID> reason: ...` and `--fail-on` / `.agenttrace.yml` hints). | [TextReportFormatter.java](../cli/src/main/java/com/agenttrace/cli/format/TextReportFormatter.java) |
| 3 | **Fixed `action.yml` `fail-on` default (`""`)** so repo `.agenttrace.yml` `failOn` is respected automatically unless explicitly overridden in workflow inputs. | [action.yml](../action.yml) |
| 4 | **Cleaned `.env.example` optional secrets** (blank by default for `GEMINI_API_KEY`, `GROQ_API_KEY`, `GITHUB_TOKEN`, `AGENTTRACE_API_KEY` + documented `DASHBOARD_URL` and `DEMO_MODE_ENABLED=false`). | [.env.example](../.env.example) |
| 5 | **Added one-command suppression hint inside PR comment `<details>`** (`AuditReportFormatter.java`) when open findings > 0, and made `docs/agenttrace.schema.json` case-consistent for `failOn` / `severity`. | [AuditReportFormatter.java](../backend/src/main/java/com/agenttrace/service/AuditReportFormatter.java), [agenttrace.schema.json](./agenttrace.schema.json) |

---

## 4. Verification Against Check 4 Acceptance Criteria

| Acceptance Criterion | Result | Evidence / Observation |
| :--- | :---: | :--- |
| **Quickstart takes < 10 minutes** | **PASS** | CLI build (`20.82s`) + `agenttrace check` on sample repo (`2.20s`) = **~23 seconds** total with zero API keys or DB. |
| **Failing check explains what to do next** | **PASS** | Verified CLI `TextReportFormatter` prints per-rule `Suggested fix:` plus numbered `What to do next:` actions (`--format markdown`, `/agenttrace accept`, `.agenttrace.yml` / `--fail-on`). |
| **PR comment fits on one screen** | **PASS** | Verified by `AuditReportFormatterTest` & `MarkdownReportFormatterTest`: clean (`13` lines), failing w/ 5 findings (`21` lines), intent-unavailable (`11` lines), strict `< 25` lines cap even with 20 findings. |
| **False alarm can be accepted in one command** | **PASS** | Verified end-to-end by `SuppressionAndPermissionTest`: commenting `/agenttrace accept AT001 reason: <text>` by a write/admin collaborator marks findings `ACCEPTED`, sets open risks `0`, turns the PR comment badge `🟢 PASS`, and records it in `GET /api/approvals`. |
