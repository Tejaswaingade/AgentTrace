package com.agenttrace.controller;

import com.agenttrace.dto.EventIgnoredResponse;
import com.agenttrace.dto.GitHubPullRequestPayload;
import com.agenttrace.dto.WebhookResponse;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.repository.AuditRecordRepository;
import com.agenttrace.security.GitHubIdentifierValidator;
import com.agenttrace.security.GitHubWebhookSecurityService;
import com.agenttrace.service.PrAuditOrchestrationService;
import com.agenttrace.service.SuppressionService;
import com.fasterxml.jackson.databind.JsonNode;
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
    private static final String ISSUE_COMMENT_EVENT = "issue_comment";
    private static final String PR_REVIEW_COMMENT_EVENT = "pull_request_review_comment";
    private static final Set<String> SUPPORTED_ACTIONS = Set.of("opened", "synchronize", "reopened");
    private static final int MAX_WEBHOOK_PAYLOAD_BYTES = 2 * 1024 * 1024;
    private static final Instant START_TIME = Instant.now();

    private final GitHubWebhookSecurityService securityService;
    private final AuditRecordRepository auditRecordRepository;
    private final ObjectMapper objectMapper;
    private final PrAuditOrchestrationService orchestrationService;
    private final SuppressionService suppressionService;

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

        log.info("Received GitHub webhook event: {}", GitHubIdentifierValidator.sanitizeLogValue(gitHubEvent));

        if (payloadBytes == null) {
            payloadBytes = new byte[0];
        }
        if (payloadBytes.length > MAX_WEBHOOK_PAYLOAD_BYTES) {
            log.warn("Rejected oversized webhook payload: {} bytes", payloadBytes.length);
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                    .body(new EventIgnoredResponse(gitHubEvent, null, "Webhook payload exceeds 2 MiB limit"));
        }

        // 1. Validate signature
        if (!securityService.verifySignature(payloadBytes, signatureHeader)) {
            log.warn("Unauthorized webhook request: Invalid or missing X-Hub-Signature-256 header");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new EventIgnoredResponse(gitHubEvent, null, "Invalid or missing HMAC-SHA256 signature"));
        }

        // 2. Route supported GitHub Events (pull_request, issue_comment, pull_request_review_comment)
        if (gitHubEvent != null && (ISSUE_COMMENT_EVENT.equalsIgnoreCase(gitHubEvent)
                || PR_REVIEW_COMMENT_EVENT.equalsIgnoreCase(gitHubEvent))) {
            return handleCommentSuppressionEvent(gitHubEvent, payloadBytes);
        }

        if (gitHubEvent == null || !PULL_REQUEST_EVENT.equalsIgnoreCase(gitHubEvent)) {
            log.info("Gracefully ignoring unsupported event: {}", gitHubEvent);
            return ResponseEntity.ok(new EventIgnoredResponse(
                    gitHubEvent,
                    null,
                    "Ignored event '" + gitHubEvent + "'. Handled events: pull_request, issue_comment, pull_request_review_comment."));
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

        // 4. Extract & validate PR metadata safely
        String repoName = (payload.repository() != null && payload.repository().fullName() != null)
                ? payload.repository().fullName().trim()
                : (payload.repository() != null && payload.repository().name() != null
                    ? payload.repository().name().trim()
                    : "");

        if (!GitHubIdentifierValidator.isValidRepositoryFullName(repoName)) {
            log.warn("Rejected webhook with invalid repository identifier: '{}'",
                    GitHubIdentifierValidator.sanitizeLogValue(repoName));
            return ResponseEntity.badRequest()
                    .body(new EventIgnoredResponse(gitHubEvent, action, "Invalid repository full_name format"));
        }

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

    private ResponseEntity<Object> handleCommentSuppressionEvent(String gitHubEvent, byte[] payloadBytes) {
        JsonNode root;
        try {
            root = objectMapper.readTree(payloadBytes);
        } catch (IOException e) {
            log.error("Failed to parse GitHub {} webhook payload: {}", gitHubEvent, e.getMessage(), e);
            return ResponseEntity.badRequest()
                    .body(new EventIgnoredResponse(gitHubEvent, null, "Malformed JSON payload: " + e.getMessage()));
        }

        String action = root.path("action").asText("").toLowerCase();
        if (!"created".equals(action)) {
            return ResponseEntity.ok(new EventIgnoredResponse(
                    gitHubEvent,
                    action,
                    "Ignored comment action '" + action + "'. Only 'created' comments are processed."));
        }

        if (ISSUE_COMMENT_EVENT.equalsIgnoreCase(gitHubEvent) && !root.path("issue").hasNonNull("pull_request")) {
            return ResponseEntity.ok(new EventIgnoredResponse(
                    gitHubEvent,
                    action,
                    "Ignored issue_comment on a regular issue (not a pull request)."));
        }

        int prNumber = ISSUE_COMMENT_EVENT.equalsIgnoreCase(gitHubEvent)
                ? root.path("issue").path("number").asInt(0)
                : root.path("pull_request").path("number").asInt(0);

        String repoName = root.path("repository").path("full_name").asText("").trim();
        if (repoName.isBlank()) {
            repoName = root.path("repository").path("name").asText("").trim();
        }
        if (!GitHubIdentifierValidator.isValidRepositoryFullName(repoName)) {
            return ResponseEntity.badRequest()
                    .body(new EventIgnoredResponse(gitHubEvent, action, "Invalid repository full_name in comment payload."));
        }

        String commentBody = root.path("comment").path("body").asText("");
        // Always derive actor identity strictly from the signed webhook payload's sender.login
        String senderLogin = root.path("sender").path("login").asText("");

        if (prNumber <= 0) {
            return ResponseEntity.badRequest()
                    .body(new EventIgnoredResponse(gitHubEvent, action, "Missing pull request number in comment payload."));
        }

        SuppressionService.SuppressionResult result = suppressionService.processAcceptComment(
                repoName, prNumber, commentBody, senderLogin);

        if (result.outcome() == SuppressionService.Outcome.FORBIDDEN) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(result);
        }
        return ResponseEntity.ok(result);
    }
}

