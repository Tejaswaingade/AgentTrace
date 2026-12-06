package com.agenttrace.controller;

import com.agenttrace.dto.EventIgnoredResponse;
import com.agenttrace.dto.GitHubPullRequestPayload;
import com.agenttrace.dto.WebhookResponse;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.repository.AuditRecordRepository;
import com.agenttrace.security.GitHubWebhookSecurityService;
import com.agenttrace.service.PrAuditOrchestrationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Controller handling incoming webhooks from GitHub.
 */
@Slf4j
@RestController
@RequestMapping("/api/webhooks")
@RequiredArgsConstructor
public class GitHubWebhookController {

    private static final String PULL_REQUEST_EVENT = "pull_request";
    private static final Set<String> SUPPORTED_ACTIONS = Set.of("opened", "synchronize", "reopened");
    private static final Instant START_TIME = Instant.now();

    private final GitHubWebhookSecurityService securityService;
    private final AuditRecordRepository auditRecordRepository;
    private final ObjectMapper objectMapper;
    private final PrAuditOrchestrationService orchestrationService;

    /**
     * Webhook diagnostic ping endpoint returning service health, uptime,
     * repository metrics, and HMAC readiness.
     */
    @GetMapping(value = "/github/ping", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> pingWebhookGateway() {
        long uptimeSeconds = Duration.between(START_TIME, Instant.now()).getSeconds();
        long repoCount = auditRecordRepository.countDistinctRepositories();
        long totalAudits = auditRecordRepository.count();
        boolean hmacReady = securityService.isSecretConfigured();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "HEALTHY");
        response.put("gateway", "AgentTrace GitHub Webhook Gateway");
        response.put("version", "1.0.0");
        response.put("uptimeSeconds", uptimeSeconds);
        response.put("registeredRepositoriesCount", repoCount);
        response.put("totalAuditsProcessed", totalAudits);
        response.put("hmacVerificationReady", hmacReady);
        response.put("relaySupport", "Smee.io client relay & direct webhook compatible");
        response.put("timestamp", Instant.now());

        return ResponseEntity.ok(response);
    }

    /**
     * Respond to pre-flight CORS OPTIONS requests for GitHub webhook ingestion without verifying signature.
     */
    @RequestMapping(value = "/github", method = RequestMethod.OPTIONS)
    public ResponseEntity<Void> handleWebhookOptions() {
        return ResponseEntity.ok().build();
    }

    /**
     * Ingest GitHub webhook notifications.
     *
     * @param signatureHeader The X-Hub-Signature-256 HMAC header
     * @param gitHubEvent     The X-GitHub-Event header
     * @param payloadBytes    Raw HTTP body payload
     * @return 202 Accepted on handled PR event, 200 OK on ignored events, 401 Unauthorized on invalid signature
     */
    @PostMapping(value = "/github", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> handleGitHubWebhook(
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signatureHeader,
            @RequestHeader(value = "X-GitHub-Event", required = false) String gitHubEvent,
            @RequestBody(required = false) byte[] payloadBytes) {

        log.info("Received GitHub webhook event: {}", gitHubEvent);

        if (payloadBytes == null) {
            payloadBytes = new byte[0];
        }

        // 1. Validate signature
        if (!securityService.verifySignature(payloadBytes, signatureHeader)) {
            log.warn("Unauthorized webhook request: Invalid or missing X-Hub-Signature-256 header");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new EventIgnoredResponse(gitHubEvent, null, "Invalid or missing HMAC-SHA256 signature"));
        }

        // 2. Validate GitHub Event
        if (gitHubEvent == null || !PULL_REQUEST_EVENT.equalsIgnoreCase(gitHubEvent)) {
            log.info("Gracefully ignoring non-pull_request event: {}", gitHubEvent);
            return ResponseEntity.ok(new EventIgnoredResponse(
                    gitHubEvent,
                    null,
                    "Ignored event. Only 'pull_request' events are handled in this phase."));
        }

        // 3. Parse JSON payload
        GitHubPullRequestPayload payload;
        try {
            payload = objectMapper.readValue(payloadBytes, GitHubPullRequestPayload.class);
        } catch (IOException e) {
            log.error("Failed to parse GitHub pull_request webhook payload: {}", e.getMessage(), e);
            return ResponseEntity.badRequest()
                    .body(new EventIgnoredResponse(gitHubEvent, null, "Malformed JSON payload: " + e.getMessage()));
        }

        if (payload == null) {
            return ResponseEntity.badRequest()
                    .body(new EventIgnoredResponse(gitHubEvent, null, "Empty JSON payload"));
        }

        String action = payload.action() != null ? payload.action().toLowerCase() : "";
        if (!SUPPORTED_ACTIONS.contains(action)) {
            log.info("Gracefully ignoring pull_request action: '{}'. Supported actions: {}", action, SUPPORTED_ACTIONS);
            return ResponseEntity.ok(new EventIgnoredResponse(
                    gitHubEvent,
                    action,
                    "Ignored action '" + action + "'. Supported actions: " + SUPPORTED_ACTIONS));
        }

        // 4. Extract PR metadata safely
        String repoName = (payload.repository() != null && payload.repository().fullName() != null)
                ? payload.repository().fullName()
                : (payload.repository() != null && payload.repository().name() != null
                    ? payload.repository().name()
                    : "unknown/repository");

        Integer prNumber = (payload.number() != null)
                ? payload.number()
                : (payload.pullRequest() != null ? payload.pullRequest().number() : null);

        if (prNumber == null) {
            log.warn("Missing pull request number in webhook payload");
            return ResponseEntity.badRequest()
                    .body(new EventIgnoredResponse(gitHubEvent, action, "Missing pull request number in payload"));
        }

        String prTitle = (payload.pullRequest() != null && payload.pullRequest().title() != null)
                ? payload.pullRequest().title()
                : "Untitled Pull Request";

        String prBody = (payload.pullRequest() != null) ? payload.pullRequest().body() : null;

        String commitSha = (payload.pullRequest() != null && payload.pullRequest().head() != null
                && payload.pullRequest().head().sha() != null)
                ? payload.pullRequest().head().sha()
                : "unknown";

        // 5. Persist initial AuditRecord with status PENDING
        AuditRecord auditRecord = AuditRecord.builder()
                .repositoryName(repoName)
                .pullRequestNumber(prNumber)
                .prTitle(prTitle)
                .prDescription(prBody)
                .commitSha(commitSha)
                .status(AuditStatus.PENDING)
                .flaggedRisksCount(0)
                .build();

        AuditRecord savedRecord = auditRecordRepository.save(auditRecord);

        // 6. Trigger asynchronous PR audit orchestration (diff fetch, AST analysis, risk scoring)
        orchestrationService.orchestrateAudit(savedRecord.getId(), repoName, prNumber, payload.simulatedDiff());

        log.info("Successfully ingested webhook for repo='{}', PR #{} (SHA: {}). Created audit record UUID: {}",
                repoName, prNumber, commitSha, savedRecord.getId());

        // 7. Return 202 Accepted with audit record UUID
        WebhookResponse response = WebhookResponse.builder()
                .auditId(savedRecord.getId())
                .repositoryName(savedRecord.getRepositoryName())
                .pullRequestNumber(savedRecord.getPullRequestNumber())
                .commitSha(savedRecord.getCommitSha())
                .status(savedRecord.getStatus())
                .message("Webhook accepted. Audit record created with status PENDING.")
                .timestamp(Instant.now())
                .build();

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }
}

