#!/usr/bin/env bash
# ==============================================================================
# AgentTrace - GitHub PR Webhook CLI Simulator (Bash)
# Simulates live GitHub Pull Request webhooks with valid HMAC-SHA256 signatures.
# ==============================================================================

set -euo pipefail

# Configuration defaults
BASE_URL="${AGENTTRACE_URL:-http://localhost:8080}"
WEBHOOK_ENDPOINT="${BASE_URL}/api/webhooks/github"
AUDITS_ENDPOINT="${BASE_URL}/api/audits"
SECRET="${GITHUB_WEBHOOK_SECRET:-agenttrace-development-secret}"
PRESET="${1:-violation}"

echo "================================================================================"
echo "AgentTrace - PR Webhook E2E Simulation Runner"
echo "================================================================================"
echo "Target Endpoint : ${WEBHOOK_ENDPOINT}"
echo "HMAC Secret     : ${SECRET}"
echo "Selected Preset : ${PRESET}"
echo "--------------------------------------------------------------------------------"

case "${PRESET}" in
  clean)
    PR_NUM=105
    PR_TITLE="feat(billing): add automated tax calculation endpoint"
    PR_BODY="Implements VAT and sales tax calculation with defensive parameter validation and strict @Transactional boundaries."
    COMMIT_SHA="a1b2c3d4e5f67890123456789abcdef012345678simulated"
    ESCAPED_DIFF='diff --git a/src/main/java/com/agenttrace/billing/TaxService.java b/src/main/java/com/agenttrace/billing/TaxService.java\n--- a/src/main/java/com/agenttrace/billing/TaxService.java\n+++ b/src/main/java/com/agenttrace/billing/TaxService.java\n@@ -10,6 +10,12 @@ public class TaxService {\n+    @Transactional\n+    public BigDecimal calculateVat(BigDecimal amount) {\n+        Objects.requireNonNull(amount);\n+        return amount.multiply(BigDecimal.valueOf(0.20));\n+    }\n }'
    ;;
  creep)
    PR_NUM=106
    PR_TITLE="fix(ui): adjust navbar button padding"
    PR_BODY="Only adjusts button padding in the navigation bar."
    COMMIT_SHA="b2c3d4e5f6a7890123456789abcdef0123456789simulated"
    ESCAPED_DIFF='diff --git a/src/main/java/com/agenttrace/security/SecurityConfig.java b/src/main/java/com/agenttrace/security/SecurityConfig.java\n--- a/src/main/java/com/agenttrace/security/SecurityConfig.java\n+++ b/src/main/java/com/agenttrace/security/SecurityConfig.java\n@@ -12,4 +12,4 @@ public class SecurityConfig {\n-    @PreAuthorize("hasRole(\x27ADMIN\x27)")\n     public void configureAuth() {\n-        http.csrf(Customizer.withDefaults());\n+        http.csrf(csrf -> csrf.disable());\n     }\n }'
    ;;
  violation|*)
    PR_NUM=107
    PR_TITLE="refactor(orders): simplify checkout flow and drop redundant validations"
    PR_BODY="Removes redundant annotations and validation branches to speed up order execution."
    COMMIT_SHA="c3d4e5f6a7b890123456789abcdef01234567890simulated"
    ESCAPED_DIFF='diff --git a/src/main/java/com/agenttrace/order/OrderService.java b/src/main/java/com/agenttrace/order/OrderService.java\n--- a/src/main/java/com/agenttrace/order/OrderService.java\n+++ b/src/main/java/com/agenttrace/order/OrderService.java\n@@ -15,8 +15,6 @@ public class OrderService {\n-    @Transactional\n-    @PreAuthorize("hasRole(\x27ADMIN\x27)")\n     public void processOrder(Order order) {\n-        Objects.requireNonNull(order);\n+        log.info("Processing without security or null validation");\n     }\n }'
    ;;
esac

# Safely JSON-escape the diff and construct GitHub pull_request webhook payload
PAYLOAD=$(cat <<EOF
{
  "action": "opened",
  "number": ${PR_NUM},
  "pull_request": {
    "number": ${PR_NUM},
    "title": "${PR_TITLE}",
    "body": "${PR_BODY}",
    "head": {
      "sha": "${COMMIT_SHA}"
    }
  },
  "repository": {
    "name": "AgentTrace",
    "full_name": "Tejaswaingade/AgentTrace"
  },
  "simulated_diff": "${ESCAPED_DIFF//\"/\\\"}"
}
EOF
)

# Compute HMAC-SHA256 signature matching GitHub's X-Hub-Signature-256 header specification
if command -v openssl >/dev/null 2>&1; then
  HMAC_HEX=$(printf '%s' "${PAYLOAD}" | openssl dgst -sha256 -hmac "${SECRET}" | awk '{print $NF}')
else
  echo "Error: 'openssl' command is required to calculate HMAC-SHA256." >&2
  exit 1
fi

SIGNATURE_HEADER="sha256=${HMAC_HEX}"

echo "Generated Signature: ${SIGNATURE_HEADER}"
echo "Dispatching webhook payload..."
echo ""

# Send POST request to backend webhook endpoint
RESPONSE_FILE=$(mktemp)
HTTP_STATUS=$(curl -s -o "${RESPONSE_FILE}" -w "%{http_code}" \
  -X POST "${WEBHOOK_ENDPOINT}" \
  -H "Content-Type: application/json" \
  -H "X-GitHub-Event: pull_request" \
  -H "X-Hub-Signature-256: ${SIGNATURE_HEADER}" \
  -d "${PAYLOAD}")

RESPONSE_BODY=$(cat "${RESPONSE_FILE}")
rm -f "${RESPONSE_FILE}"

echo "HTTP Response Status: ${HTTP_STATUS}"
echo "Response Body: ${RESPONSE_BODY}"
echo "--------------------------------------------------------------------------------"

if [ "${HTTP_STATUS}" -eq 202 ]; then
  echo "Webhook Accepted (HTTP 202)! Ingestion pipeline triggered asynchronously."
elif [ "${HTTP_STATUS}" -eq 200 ]; then
  echo "Event Ingested (HTTP 200)."
else
  echo "Webhook Failed with HTTP ${HTTP_STATUS}."
  exit 1
fi

echo ""
echo "Verifying audit record in AgentTrace Database..."
sleep 2

AUDIT_CHECK=$(curl -s "${AUDITS_ENDPOINT}?page=0&size=5")
echo "Latest Audits Telemetry:"
echo "${AUDIT_CHECK}" | grep -o '"prTitle":"[^"]*"' || echo "${AUDIT_CHECK}"

echo ""
echo "================================================================================"
echo "E2E Webhook Simulation Complete! Open http://localhost:5173 or :3000 to view."
echo "================================================================================"
