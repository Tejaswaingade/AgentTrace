package com.agenttrace.controller;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.repository.AuditRecordRepository;
import com.agenttrace.security.GitHubWebhookSecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("GitHubWebhookController Integration Tests")
class GitHubWebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuditRecordRepository auditRecordRepository;

    @Autowired
    private com.agenttrace.repository.ClassModificationRepository classModificationRepository;

    @Autowired
    private com.agenttrace.repository.AuditRiskFindingRepository auditRiskFindingRepository;

    @Value("${agenttrace.github.webhook-secret}")
    private String webhookSecret;

    @BeforeEach
    void cleanUp() {
        auditRiskFindingRepository.deleteAll();
        classModificationRepository.deleteAll();
        auditRecordRepository.deleteAll();
    }

    private String createValidPayload(String action, int prNumber, String repoName, String title, String body, String sha) {
        return """
            {
              "action": "%s",
              "number": %d,
              "pull_request": {
                "number": %d,
                "title": "%s",
                "body": "%s",
                "head": {
                  "sha": "%s"
                }
              },
              "repository": {
                "full_name": "%s",
                "name": "agenttrace-demo"
              }
            }
            """.formatted(action, prNumber, prNumber, title, body, sha, repoName);
    }

    @Test
    @DisplayName("Should accept 'opened' pull_request event, persist AuditRecord as PENDING, and return 202 Accepted")
    void shouldAcceptOpenedPullRequestSuccessfully() throws Exception {
        String payloadJson = createValidPayload(
                "opened",
                101,
                "agenttrace-org/agenttrace-core",
                "feat(security): integrate HMAC webhook verification",
                "Implements RFC-compliant HMAC validation for incoming pull request webhooks.",
                "4b825dc642cb6eb9a060e54bf8d69288fbee4904"
        );

        byte[] payloadBytes = payloadJson.getBytes(StandardCharsets.UTF_8);
        String signature = GitHubWebhookSecurityService.computeSignature(payloadBytes, webhookSecret);

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadBytes)
                        .header("X-GitHub-Event", "pull_request")
                        .header("X-Hub-Signature-256", signature))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.auditId", notNullValue()))
                .andExpect(jsonPath("$.repositoryName", is("agenttrace-org/agenttrace-core")))
                .andExpect(jsonPath("$.pullRequestNumber", is(101)))
                .andExpect(jsonPath("$.commitSha", is("4b825dc642cb6eb9a060e54bf8d69288fbee4904")))
                .andExpect(jsonPath("$.status", is("PENDING")));

        // Verify entity persistence in database
        List<AuditRecord> records = auditRecordRepository.findByRepositoryNameAndPullRequestNumber(
                "agenttrace-org/agenttrace-core", 101);
        assertThat(records).hasSize(1);

        AuditRecord saved = records.get(0);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getStatus()).isIn(AuditStatus.PENDING, AuditStatus.ANALYZING);
        assertThat(saved.getPrTitle()).isEqualTo("feat(security): integrate HMAC webhook verification");
        assertThat(saved.getPrDescription()).contains("Implements RFC-compliant HMAC validation");
        assertThat(saved.getCommitSha()).isEqualTo("4b825dc642cb6eb9a060e54bf8d69288fbee4904");
        assertThat(saved.getFlaggedRisksCount()).isZero();
        assertThat(saved.getIntentMatchScore()).isNull();
        assertThat(saved.getAuditSummary()).isNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should accept 'synchronize' action and persist AuditRecord")
    void shouldAcceptSynchronizeActionSuccessfully() throws Exception {
        String payloadJson = createValidPayload(
                "synchronize",
                102,
                "agenttrace-org/agenttrace-core",
                "fix: update token boundary",
                "New commits pushed to branch",
                "7c92b23456789abcdef0123456789abcdef01234"
        );

        byte[] payloadBytes = payloadJson.getBytes(StandardCharsets.UTF_8);
        String signature = GitHubWebhookSecurityService.computeSignature(payloadBytes, webhookSecret);

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadBytes)
                        .header("X-GitHub-Event", "pull_request")
                        .header("X-Hub-Signature-256", signature))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status", is("PENDING")))
                .andExpect(jsonPath("$.commitSha", is("7c92b23456789abcdef0123456789abcdef01234")));

        assertThat(auditRecordRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should accept 'reopened' action and persist AuditRecord")
    void shouldAcceptReopenedActionSuccessfully() throws Exception {
        String payloadJson = createValidPayload(
                "reopened",
                103,
                "agenttrace-org/agenttrace-core",
                "chore: re-evaluate PR blast radius",
                "Reopening closed pull request",
                "8d92b23456789abcdef0123456789abcdef01235"
        );

        byte[] payloadBytes = payloadJson.getBytes(StandardCharsets.UTF_8);
        String signature = GitHubWebhookSecurityService.computeSignature(payloadBytes, webhookSecret);

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadBytes)
                        .header("X-GitHub-Event", "pull_request")
                        .header("X-Hub-Signature-256", signature))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status", is("PENDING")));

        assertThat(auditRecordRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should reject request with 401 Unauthorized when signature is invalid")
    void shouldReturn401UnauthorizedWhenSignatureIsInvalid() throws Exception {
        String payloadJson = createValidPayload(
                "opened", 104, "owner/repo", "Tampered PR", "Body", "sha123");
        byte[] payloadBytes = payloadJson.getBytes(StandardCharsets.UTF_8);
        String invalidSignature = "sha256=0000000000000000000000000000000000000000000000000000000000000000";

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadBytes)
                        .header("X-GitHub-Event", "pull_request")
                        .header("X-Hub-Signature-256", invalidSignature))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid or missing HMAC-SHA256 signature"));

        assertThat(auditRecordRepository.count()).isZero();
    }

    @Test
    @DisplayName("Should reject request with 401 Unauthorized when signature header is missing")
    void shouldReturn401UnauthorizedWhenSignatureHeaderIsMissing() throws Exception {
        String payloadJson = createValidPayload(
                "opened", 105, "owner/repo", "Missing Sig PR", "Body", "sha123");

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadJson)
                        .header("X-GitHub-Event", "pull_request"))
                .andExpect(status().isUnauthorized());

        assertThat(auditRecordRepository.count()).isZero();
    }

    @Test
    @DisplayName("Should gracefully ignore non-pull_request events with 200 OK")
    void shouldIgnoreNonPullRequestEventsGracefully() throws Exception {
        String payloadJson = "{\"zen\":\"Design for failure.\",\"hook_id\":12345}";
        byte[] payloadBytes = payloadJson.getBytes(StandardCharsets.UTF_8);
        String signature = GitHubWebhookSecurityService.computeSignature(payloadBytes, webhookSecret);

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadBytes)
                        .header("X-GitHub-Event", "ping")
                        .header("X-Hub-Signature-256", signature))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Ignored event 'ping'. Handled events: pull_request, issue_comment, pull_request_review_comment."));

        assertThat(auditRecordRepository.count()).isZero();
    }

    @Test
    @DisplayName("Should gracefully ignore unsupported pull_request actions with 200 OK")
    void shouldIgnoreUnsupportedPullRequestActionsGracefully() throws Exception {
        String payloadJson = createValidPayload(
                "closed", 106, "owner/repo", "Closed PR", "Body", "sha123");
        byte[] payloadBytes = payloadJson.getBytes(StandardCharsets.UTF_8);
        String signature = GitHubWebhookSecurityService.computeSignature(payloadBytes, webhookSecret);

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadBytes)
                        .header("X-GitHub-Event", "pull_request")
                        .header("X-Hub-Signature-256", signature))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action", is("closed")));

        assertThat(auditRecordRepository.count()).isZero();
    }

    @Test
    @DisplayName("Should return 400 Bad Request when payload is malformed JSON")
    void shouldReturn400BadRequestWhenPayloadIsMalformed() throws Exception {
        byte[] malformedBytes = "{ malformed json".getBytes(StandardCharsets.UTF_8);
        String signature = GitHubWebhookSecurityService.computeSignature(malformedBytes, webhookSecret);

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(malformedBytes)
                        .header("X-GitHub-Event", "pull_request")
                        .header("X-Hub-Signature-256", signature))
                .andExpect(status().isBadRequest());

        assertThat(auditRecordRepository.count()).isZero();
    }
}

