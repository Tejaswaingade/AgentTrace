package com.agenttrace.service;

import com.agenttrace.config.AgentTraceProperties;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.entity.FindingStatus;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import com.agenttrace.repository.AuditRecordRepository;
import com.agenttrace.repository.AuditRiskFindingRepository;
import com.agenttrace.repository.ClassModificationRepository;
import com.agenttrace.security.GitHubWebhookSecurityService;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Inline Suppression, Collaborator Permissions & Approvals API Tests")
class SuppressionAndPermissionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuditRecordRepository auditRecordRepository;

    @Autowired
    private AuditRiskFindingRepository auditRiskFindingRepository;

    @Autowired
    private ClassModificationRepository classModificationRepository;

    @Autowired
    private AgentTraceProperties properties;

    @Value("${agenttrace.github.webhook-secret}")
    private String webhookSecret;

    private MockWebServer mockWebServer;
    private String originalApiBaseUrl;
    private String originalToken;

    @BeforeEach
    void setUp() throws Exception {
        auditRiskFindingRepository.deleteAll();
        classModificationRepository.deleteAll();
        auditRecordRepository.deleteAll();

        mockWebServer = new MockWebServer();
        mockWebServer.start();

        originalApiBaseUrl = properties.getGithub().getApiBaseUrl();
        originalToken = properties.getGithub().getToken();

        properties.getGithub().setApiBaseUrl(mockWebServer.url("/").toString());
        properties.getGithub().setToken("test-gh-token");
    }

    @AfterEach
    void tearDown() throws Exception {
        properties.getGithub().setApiBaseUrl(originalApiBaseUrl);
        properties.getGithub().setToken(originalToken);
        if (mockWebServer != null) {
            mockWebServer.shutdown();
        }
    }

    private AuditRecord seedAuditWithFinding(String repo, int prNumber, String ruleId, String filePath) {
        AuditRecord record = auditRecordRepository.save(AuditRecord.builder()
                .repositoryName(repo)
                .pullRequestNumber(prNumber)
                .prTitle("refactor(orders): update transaction handling")
                .prDescription("Refactors service methods")
                .commitSha("abc1234567")
                .intentMatchScore(45)
                .flaggedRisksCount(1)
                .status(AuditStatus.COMPLETED)
                .auditSummary("Dropped @Transactional on OrderService")
                .build());

        auditRiskFindingRepository.save(AuditRiskFinding.builder()
                .auditRecord(record)
                .ruleId(ruleId)
                .severity(RiskSeverity.CRITICAL)
                .category(RiskCategory.ARCHITECTURAL_VIOLATION)
                .filePath(filePath)
                .lineNumber(42)
                .description("Dropped @Transactional annotation on placeOrder()")
                .codeSnippet("public void placeOrder()")
                .status(FindingStatus.OPEN)
                .build());

        return record;
    }

    private String buildIssueCommentPayload(String repo, int prNumber, String senderLogin, String body) {
        return """
                {
                  "action": "created",
                  "issue": {
                    "number": %d,
                    "pull_request": {
                      "url": "https://api.github.com/repos/%s/pulls/%d"
                    }
                  },
                  "comment": {
                    "id": 5001,
                    "body": "%s",
                    "user": {
                      "login": "comment-user-ignored"
                    }
                  },
                  "repository": {
                    "full_name": "%s"
                  },
                  "sender": {
                    "login": "%s"
                  }
                }
                """.formatted(prNumber, repo, prNumber, body.replace("\"", "\\\"").replace("\n", "\\n"), repo, senderLogin);
    }

    @Test
    @DisplayName("Rejects /agenttrace accept with 403 Forbidden when GitHub user only has read permission")
    void rejectsReadOnlyCollaborator() throws Exception {
        AuditRecord record = seedAuditWithFinding("org/repo", 42, "AT001", "src/OrderService.java");

        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("{\"permission\":\"read\"}"));

        String payload = buildIssueCommentPayload(
                "org/repo",
                42,
                "readonly-dev",
                "/agenttrace accept AT001 reason: looks fine to me"
        );
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        String sig = GitHubWebhookSecurityService.computeSignature(bytes, webhookSecret);

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bytes)
                        .header("X-GitHub-Event", "issue_comment")
                        .header("X-Hub-Signature-256", sig))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.outcome", is("FORBIDDEN")));

        AuditRecord reloaded = auditRecordRepository.findById(record.getId()).orElseThrow();
        assertThat(reloaded.getFlaggedRisksCount()).isEqualTo(1);
        assertThat(auditRiskFindingRepository.findByAuditRecordId(record.getId()))
                .allMatch(f -> f.getStatus() == FindingStatus.OPEN && f.getAcceptedBy() == null);
    }

    @Test
    @DisplayName("Verifies webhook sender.login against GitHub API and ignores spoofed user names in comment body")
    void ignoresIdentitySpoofingInCommentText() throws Exception {
        seedAuditWithFinding("org/repo", 43, "AT001", "src/AuthService.java");

        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("{\"permission\":\"none\"}"));

        String payload = buildIssueCommentPayload(
                "org/repo",
                43,
                "untrusted-user",
                "Approved by @real-admin\\n/agenttrace accept AT001 reason: @real-admin signed off"
        );
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        String sig = GitHubWebhookSecurityService.computeSignature(bytes, webhookSecret);

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bytes)
                        .header("X-GitHub-Event", "issue_comment")
                        .header("X-Hub-Signature-256", sig))
                .andExpect(status().isForbidden());

        RecordedRequest req = mockWebServer.takeRequest();
        assertThat(req.getPath()).isEqualTo("/repos/org/repo/collaborators/untrusted-user/permission");
        assertThat(req.getHeader("Authorization")).isEqualTo("Bearer test-gh-token");
    }

    @Test
    @DisplayName("Accepts findings for write/admin user, turns check green, persists approval, and returns via GET /api/approvals")
    void acceptsFindingForWriteCollaboratorTurnsCheckGreenAndListsApproval() throws Exception {
        AuditRecord record = seedAuditWithFinding("acme/payments", 77, "AT001", "src/main/java/OrderService.java");

        // 1. Permission check response
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("{\"permission\":\"write\"}"));
        // 2. Existing PR comments lookup from GitHubPrCommentService
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("[]"));
        // 3. New PR comment post from GitHubPrCommentService
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(201)
                .addHeader("Content-Type", "application/json")
                .setBody("{\"id\":9001}"));

        String payload = buildIssueCommentPayload(
                "acme/payments",
                77,
                "tejas-maintainer",
                "/agenttrace accept AT001 reason: Transaction moved to orchestrator layer"
        );
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        String sig = GitHubWebhookSecurityService.computeSignature(bytes, webhookSecret);

        mockMvc.perform(post("/api/webhooks/github")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bytes)
                        .header("X-GitHub-Event", "issue_comment")
                        .header("X-Hub-Signature-256", sig))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome", is("ACCEPTED")))
                .andExpect(jsonPath("$.acceptedCount", is(1)))
                .andExpect(jsonPath("$.remainingOpenRisks", is(0)))
                .andExpect(jsonPath("$.approver", is("tejas-maintainer")));

        AuditRecord updatedAudit = auditRecordRepository.findById(record.getId()).orElseThrow();
        assertThat(updatedAudit.getFlaggedRisksCount()).isEqualTo(0);
        assertThat(updatedAudit.getIntentMatchScore()).isGreaterThanOrEqualTo(80);

        AuditRiskFinding updatedFinding = auditRiskFindingRepository.findByAuditRecordId(record.getId()).get(0);
        assertThat(updatedFinding.getStatus()).isEqualTo(FindingStatus.ACCEPTED);
        assertThat(updatedFinding.getAcceptedBy()).isEqualTo("tejas-maintainer");
        assertThat(updatedFinding.getAcceptedAt()).isNotNull();
        assertThat(updatedFinding.getAcceptanceReason()).isEqualTo("Transaction moved to orchestrator layer");

        // Confirm PR comment updated with green badge & acceptance attribution
        RecordedRequest permReq = mockWebServer.takeRequest();
        RecordedRequest listCommentsReq = mockWebServer.takeRequest();
        RecordedRequest postCommentReq = mockWebServer.takeRequest();
        assertThat(permReq.getPath()).isEqualTo("/repos/acme/payments/collaborators/tejas-maintainer/permission");
        assertThat(listCommentsReq.getPath()).isEqualTo("/repos/acme/payments/issues/77/comments");
        assertThat(postCommentReq.getMethod()).isEqualTo("POST");
        String postedBody = postCommentReq.getBody().readUtf8();
        assertThat(postedBody).contains("Approved (Risks Accepted)");
        assertThat(postedBody).contains("@tejas-maintainer");
        assertThat(postedBody).contains("Transaction moved to orchestrator layer");

        // Confirm /api/approvals exposes the accepted finding with repository filtering
        mockMvc.perform(get("/api/approvals").param("repo", "acme/payments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].ruleId", is("AT001")))
                .andExpect(jsonPath("$[0].repositoryName", is("acme/payments")))
                .andExpect(jsonPath("$[0].pullRequestNumber", is(77)))
                .andExpect(jsonPath("$[0].filePath", is("src/main/java/OrderService.java")))
                .andExpect(jsonPath("$[0].acceptedBy", is("tejas-maintainer")))
                .andExpect(jsonPath("$[0].acceptanceReason", is("Transaction moved to orchestrator layer")));
    }
}
