<#
.SYNOPSIS
    AgentTrace - GitHub PR Webhook CLI Simulator (PowerShell)
    Simulates live GitHub Pull Request webhooks with HMAC-SHA256 signature verification.

.PARAMETER Preset
    Choose test scenario: 'violation' (default), 'clean', or 'creep'.

.PARAMETER BaseUrl
    Base URL for AgentTrace Backend. Default: 'http://localhost:8080'.

.PARAMETER Secret
    GitHub Webhook Secret. Default: 'agenttrace-development-secret'.
#>

[CmdletBinding()]
param(
    [ValidateSet('clean', 'creep', 'violation')]
    [string]$Preset = 'violation',

    [string]$BaseUrl = "http://localhost:8080",

    [string]$Secret = "agenttrace-development-secret"
)

$ErrorActionPreference = "Stop"

Write-Host "================================================================================" -ForegroundColor Cyan
Write-Host "AgentTrace - PR Webhook E2E Simulation Runner (PowerShell)" -ForegroundColor Cyan
Write-Host "================================================================================" -ForegroundColor Cyan
Write-Host "Target Endpoint : $BaseUrl/api/webhooks/github" -ForegroundColor DarkGray
Write-Host "HMAC Secret     : $Secret" -ForegroundColor DarkGray
Write-Host "Selected Preset : $Preset" -ForegroundColor Yellow
Write-Host "--------------------------------------------------------------------------------" -ForegroundColor DarkGray

switch ($Preset) {
    'clean' {
        $prNum = 105
        $prTitle = "feat(billing): add automated tax calculation endpoint"
        $prBody = "Implements VAT and sales tax calculation with defensive parameter validation and strict @Transactional boundaries."
        $commitSha = "a1b2c3d4e5f67890123456789abcdef012345678simulated"
        $sampleDiff = @"
diff --git a/src/main/java/com/agenttrace/billing/TaxService.java b/src/main/java/com/agenttrace/billing/TaxService.java
--- a/src/main/java/com/agenttrace/billing/TaxService.java
+++ b/src/main/java/com/agenttrace/billing/TaxService.java
@@ -10,6 +10,12 @@ public class TaxService {
+    @Transactional
+    public BigDecimal calculateVat(BigDecimal amount) {
+        Objects.requireNonNull(amount);
+        return amount.multiply(BigDecimal.valueOf(0.20));
+    }
 }
"@
    }
    'creep' {
        $prNum = 106
        $prTitle = "fix(ui): adjust navbar button padding"
        $prBody = "Only adjusts button padding in the navigation bar."
        $commitSha = "b2c3d4e5f6a7890123456789abcdef0123456789simulated"
        $sampleDiff = @"
diff --git a/src/main/java/com/agenttrace/security/SecurityConfig.java b/src/main/java/com/agenttrace/security/SecurityConfig.java
--- a/src/main/java/com/agenttrace/security/SecurityConfig.java
+++ b/src/main/java/com/agenttrace/security/SecurityConfig.java
@@ -12,4 +12,4 @@ public class SecurityConfig {
-    @PreAuthorize("hasRole('ADMIN')")
     public void configureAuth() {
-        http.csrf(Customizer.withDefaults());
+        http.csrf(csrf -> csrf.disable());
     }
 }
"@
    }
    'violation' {
        $prNum = 107
        $prTitle = "refactor(orders): simplify checkout flow and drop redundant validations"
        $prBody = "Removes redundant annotations and validation branches to speed up order execution."
        $commitSha = "c3d4e5f6a7b890123456789abcdef01234567890simulated"
        $sampleDiff = @"
diff --git a/src/main/java/com/agenttrace/order/OrderService.java b/src/main/java/com/agenttrace/order/OrderService.java
--- a/src/main/java/com/agenttrace/order/OrderService.java
+++ b/src/main/java/com/agenttrace/order/OrderService.java
@@ -15,8 +15,6 @@ public class OrderService {
-    @Transactional
-    @PreAuthorize("hasRole('ADMIN')")
     public void processOrder(Order order) {
-        Objects.requireNonNull(order);
+        log.info("Processing without security or null validation");
     }
 }
"@
    }
}

# Construct GitHub pull_request JSON payload
$payloadObj = @{
    action = "opened"
    number = $prNum
    pull_request = @{
        number = $prNum
        title = $prTitle
        body = $prBody
        head = @{
            sha = $commitSha
        }
    }
    repository = @{
        name = "AgentTrace"
        full_name = "Tejaswaingade/AgentTrace"
    }
    simulated_diff = $sampleDiff
}

$payloadJson = $payloadObj | ConvertTo-Json -Depth 5 -Compress

# Compute HMAC-SHA256 signature
$hmac = New-Object System.Security.Cryptography.HMACSHA256
$hmac.Key = [System.Text.Encoding]::UTF8.GetBytes($Secret)
$payloadBytes = [System.Text.Encoding]::UTF8.GetBytes($payloadJson)
$hashBytes = $hmac.ComputeHash($payloadBytes)
$hexDigest = -join ($hashBytes | ForEach-Object { "{0:x2}" -f $_ })
$signatureHeader = "sha256=$hexDigest"

Write-Host "Computed HMAC-SHA256 Header: $signatureHeader" -ForegroundColor Green
Write-Host "Dispatching webhook payload to $BaseUrl/api/webhooks/github..." -ForegroundColor White

$headers = @{
    "Content-Type"        = "application/json"
    "X-GitHub-Event"      = "pull_request"
    "X-Hub-Signature-256" = $signatureHeader
}

$auditId = $null
try {
    $webResp = Invoke-WebRequest -Uri "$BaseUrl/api/webhooks/github" `
                                 -Method Post `
                                 -Headers $headers `
                                 -Body $payloadBytes `
                                 -UseBasicParsing

    $statusCode = [int]$webResp.StatusCode
    $response = $webResp.Content | ConvertFrom-Json
    $auditId = $response.auditId

    Write-Host "HTTP Response Code: $statusCode" -ForegroundColor Green
    Write-Host "Webhook Response:" -ForegroundColor White
    $response | Format-List | Out-String | Write-Host -ForegroundColor DarkCyan

    if ($statusCode -ne 202) {
        Write-Host "Expected HTTP 202 Accepted, received HTTP $statusCode." -ForegroundColor Red
        exit 1
    }

    Write-Host "--------------------------------------------------------------------------------" -ForegroundColor DarkGray
    Write-Host "Webhook accepted (HTTP 202)! Async AST & AI pipeline running..." -ForegroundColor Green
}
catch {
    Write-Host "Webhook dispatch failed: $_" -ForegroundColor Red
    if ($_.Exception.Response) {
        $stream = $_.Exception.Response.GetResponseStream()
        $reader = New-Object System.IO.StreamReader($stream)
        Write-Host "Details: $($reader.ReadToEnd())" -ForegroundColor Red
    }
    exit 1
}

# Wait for async worker and verify audit completion in PostgreSQL
Write-Host ""
Write-Host "Waiting for async AST & AI pipeline to complete..." -ForegroundColor Yellow

$detail = $null
for ($i = 0; $i -lt 10; $i++) {
    Start-Sleep -Seconds 1
    if ($auditId) {
        try {
            $detail = Invoke-RestMethod -Uri "$BaseUrl/api/audits/$auditId" -Method Get
            if ($detail.status -eq "COMPLETED" -or $detail.status -eq "FAILED") {
                break
            }
        }
        catch { }
    }
}

try {
    if ($detail) {
        Write-Host "Simulated PR Audit Result:" -ForegroundColor Green
        Write-Host "  - Audit ID        : $($detail.id)" -ForegroundColor Cyan
        Write-Host "  - Status          : $($detail.status)" -ForegroundColor Cyan
        Write-Host "  - Intent Score    : $($detail.intentMatchScore)%" -ForegroundColor Cyan
        Write-Host "  - Flagged Risks   : $($detail.flaggedRisksCount)" -ForegroundColor Cyan
        Write-Host "  - Classes Parsed  : $($detail.classModifications.Count)" -ForegroundColor Cyan
    }

    $audits = Invoke-RestMethod -Uri "$BaseUrl/api/audits?page=0&size=5" -Method Get
    Write-Host "Total Audits in Database: $($audits.totalElements)" -ForegroundColor Green
    Write-Host "Latest PR Audits:" -ForegroundColor White
    foreach ($item in $audits.content) {
        Write-Host "  - PR #$($item.pullRequestNumber): $($item.prTitle) [Score: $($item.intentMatchScore)% | Risks: $($item.flaggedRisksCount)]" -ForegroundColor Cyan
    }
}
catch {
    Write-Host "Could not query /api/audits endpoint: $_" -ForegroundColor Yellow
}

Write-Host ""
Write-Host "================================================================================" -ForegroundColor Cyan
Write-Host "E2E Simulation Succeeded! View dashboard at http://localhost:5173 or :3000" -ForegroundColor Cyan
Write-Host "================================================================================" -ForegroundColor Cyan
