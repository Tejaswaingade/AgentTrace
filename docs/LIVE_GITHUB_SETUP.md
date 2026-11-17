# Live GitHub Webhook Gateway & Automated PR Audit Guide

This guide provides end-to-end instructions for connecting **AgentTrace** to any real GitHub repository. With this setup, every time a developer (or AI coding agent) creates or updates a Pull Request, AgentTrace automatically:
1. Verifies the cryptographic HMAC-SHA256 webhook signature.
2. Clones/fetches the PR unified diff.
3. Performs JavaParser AST inspection detecting dropped security annotations (`@Transactional`, `@PreAuthorize`) and stripped null checks.
4. Evaluates semantic intent drift via Gemini AI / Groq LLM.
5. Persists the blast radius in PostgreSQL and updates the live React 3D Cockpit.
6. Auto-publishes a detailed, high-signal audit report directly as a review comment on the target GitHub PR.

---

## Architecture Flow

```
┌────────────────────────┐         1. PR Event (opened/sync)
│     GitHub Repo        │ ──────────────────────────────────────────┐
│ (Pull Request Created) │                                          │
└────────────────────────┘                                          ▼
                                                     ┌────────────────────────────┐
                                                     │  Smee.io Relay / Cloud URL │
                                                     └────────────────────────────┘
                                                                    │
                                                     2. Forward to localhost:8080
                                                                    ▼
                                                     ┌────────────────────────────┐
                                                     │  AgentTrace Spring Boot    │
                                                     │  POST /api/webhooks/github │
                                                     └────────────────────────────┘
                                                                    │
                                            ┌───────────────────────┴───────────────────────┐
                                            ▼                                               ▼
                             ┌──────────────────────────────┐                ┌──────────────────────────────┐
                             │  JavaParser AST Analyzer     │                │  Gemini / Groq Intent Gate   │
                             │  - Dropped @Transactional    │                │  - Scope creep detection     │
                             │  - Stripped null-checks      │                │  - Hallucination score       │
                             └──────────────────────────────┘                └──────────────────────────────┘
                                            │                                               │
                                            └───────────────────────┬───────────────────────┘
                                                                    ▼
                                                     ┌────────────────────────────┐
                                                     │  PostgreSQL & React 3D     │
                                                     │  Continuous Audit Stream   │
                                                     └────────────────────────────┘
                                                                    │
                                                     3. Auto-publish review comment
                                                                    ▼
                                                     ┌────────────────────────────┐
                                                     │ GitHub PR Review Comment   │
                                                     │ (Audit Table & Badge)      │
                                                     └────────────────────────────┘
```

---

## Option A: Local Development Relay (Smee.io)

When running AgentTrace locally (`http://localhost:8080`), your machine does not have a public IP. Smee.io provides a free, instant webhook payload relay over WebSockets.

### Step 1: Create a Free Smee Channel
1. Open your browser and navigate to [https://smee.io](https://smee.io).
2. Click the **"Start a new channel"** button.
3. Copy your unique channel URL (e.g., `https://smee.io/aB1cD2eF3gH4`).

### Step 2: Start Smee Client in Terminal
In your terminal, run the Smee relay client to forward payloads to your local AgentTrace backend:

```bash
# Using npx (no global installation required)
npx smee-client --url https://smee.io/YOUR_CHANNEL_ID --target http://localhost:8080/api/webhooks/github

# OR install globally
npm install -g smee-client
smee --url https://smee.io/YOUR_CHANNEL_ID --path /api/webhooks/github --port 8080
```

> **Tip:** You will see a message: `Connected https://smee.io/YOUR_CHANNEL_ID to http://localhost:8080/api/webhooks/github`. Keep this terminal window open.

### Step 3: Run Spring Boot with the Relay Profile
Start your Spring Boot backend with the `relay` profile active:

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=relay
```

Verify your gateway is healthy by visiting:
`http://localhost:8080/api/webhooks/github/ping`

---

## Option B: Free Cloud Production Webhook (Render + Neon)

If your backend is deployed to Render (or any cloud host with an HTTPS URL):

1. **Backend Payload URL:** `https://your-service.onrender.com/api/webhooks/github`
2. **Ping Diagnostic:** `https://your-service.onrender.com/api/webhooks/github/ping`

---

## Configuring the Webhook in GitHub

1. Open your GitHub repository in your browser.
2. Click on **Settings** (top navigation tab) → **Webhooks** (left sidebar) → **Add webhook**.
3. Configure the fields exactly as follows:

| Field | Configuration | Notes |
| :--- | :--- | :--- |
| **Payload URL** | `https://smee.io/YOUR_CHANNEL_ID` *(Local)* <br>or `https://your-app.onrender.com/api/webhooks/github` *(Prod)* | Must receive JSON payloads |
| **Content type** | `application/json` | **Crucial**: Do not use `form-urlencoded` |
| **Secret** | `agenttrace-development-secret` | Must match `GITHUB_WEBHOOK_SECRET` in `.env` |
| **SSL verification** | `Enable SSL verification` | Enabled by default |
| **Which events trigger this webhook?** | **Let me select individual events** | Check only **Pull requests** |
| **Active** | `[x] Active` | Check to enable |

4. Click **Add webhook**. GitHub will send a test `ping` event. AgentTrace will respond with `200 OK`.

---

## Configuring GitHub Token for Automated PR Comments

To allow AgentTrace to auto-publish review comments on your GitHub Pull Requests:

1. Go to GitHub **Settings** → **Developer settings** → **Personal access tokens** → **Fine-grained tokens** (or Tokens classic).
2. Generate a token with the following permission:
   - **Repository permissions** → **Pull requests**: `Read and write`
3. Export this token in your environment or `.env`:
   ```bash
   export GITHUB_TOKEN=ghp_yourPersonalAccessTokenHere
   ```
4. *Graceful fallback*: If `GITHUB_TOKEN` is unset or omitted, AgentTrace logs a structured simulation payload to the terminal without throwing runtime errors.

---

## Testing with a Real Pull Request

1. In your GitHub repository, create a new branch:
   ```bash
   git checkout -b test-agenttrace-audit
   ```
2. Make a change in a Java file (e.g., intentionally remove a `@Transactional` annotation or drop a null check) or add a new service method.
3. Commit and push:
   ```bash
   git commit -am "refactor(payment): update checkout transaction flow"
   git push origin test-agenttrace-audit
   ```
4. Open a Pull Request on GitHub.
5. **Within 5 seconds**, check the PR conversation:
   - AgentTrace will post a formatted markdown comment:
     - 🛡️ **Intent Match Score** (e.g., 94% APPROVED or 38% BLOCKED)
     - 📋 **Executive AI Summary**
     - 🔬 **AST Blast Radius Table** (Dropped annotations, modified methods, null-check deltas)
     - ⚠️ **Flagged Integrity Risks**
6. Open your AgentTrace React Dashboard (`http://localhost:5173` or production URL) to inspect the 3D Holographic Integrity Shield and interactive AST graph!

---

## Webhook Diagnostic Ping Endpoint

You can check your gateway's health anytime:

```bash
curl -X GET http://localhost:8080/api/webhooks/github/ping
```

**Sample JSON Response:**
```json
{
  "status": "HEALTHY",
  "gateway": "AgentTrace GitHub Webhook Gateway",
  "version": "1.0.0",
  "uptimeSeconds": 342,
  "registeredRepositoriesCount": 2,
  "totalAuditsProcessed": 8,
  "hmacVerificationReady": true,
  "relaySupport": "Smee.io client relay & direct webhook compatible",
  "timestamp": "2026-11-17T12:35:00Z"
}
```
