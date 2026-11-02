package com.agenttrace.service;

import com.agenttrace.config.AgentTraceProperties;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

@DisplayName("GitHubPrCommentService Comment Dispatch Tests")
class GitHubPrCommentServiceTest {

    private MockWebServer mockWebServer;
    private AgentTraceProperties properties;
    private AuditReportFormatter formatter;
    private ObjectMapper objectMapper;
    private GitHubPrCommentService commentService;
    private AuditRecord mockRecord;

    @BeforeEach
    void setUp() throws IOException {
        mockWebServer = new MockWebServer();
        mockWebServer.start();

        properties = new AgentTraceProperties();
        properties.getGithub().setToken("test-github-pat");
        properties.getGithub().setApiBaseUrl(mockWebServer.url("/").toString().replaceAll("/$", ""));

        formatter = new AuditReportFormatter();
        objectMapper = new ObjectMapper();
        commentService = new GitHubPrCommentService(properties, formatter, objectMapper, RestClient.builder().build());

        mockRecord = AuditRecord.builder()
                .id(UUID.randomUUID())
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(88)
                .prTitle("feat: add integrity bot")
                .intentMatchScore(90)
                .auditSummary("• Clean PR")
                .status(AuditStatus.COMPLETED)
                .build();
    }

    @AfterEach
    void tearDown() throws IOException {
        mockWebServer.shutdown();
    }

    @Test
    @DisplayName("Should post new comment when no prior AgentTrace comment exists on the PR")
    void shouldCreateNewCommentWhenNoPriorCommentExists() throws Exception {
        // 1. GET /repos/owner/repo/issues/88/comments -> empty list
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("[]"));

        // 2. POST /repos/owner/repo/issues/88/comments -> 201 Created
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"id\": 101, \"body\": \"success\"}"));

        commentService.postOrUpdateReviewComment(
                "agenttrace-org/agenttrace-core", 88, mockRecord, Collections.emptyList(), Collections.emptyList());

        // Verify GET comments request
        RecordedRequest getRequest = mockWebServer.takeRequest();
        assertThat(getRequest.getMethod()).isEqualTo("GET");
        assertThat(getRequest.getPath()).isEqualTo("/repos/agenttrace-org/agenttrace-core/issues/88/comments");
        assertThat(getRequest.getHeader("Authorization")).isEqualTo("Bearer test-github-pat");

        // Verify POST comment request
        RecordedRequest postRequest = mockWebServer.takeRequest();
        assertThat(postRequest.getMethod()).isEqualTo("POST");
        assertThat(postRequest.getPath()).isEqualTo("/repos/agenttrace-org/agenttrace-core/issues/88/comments");
        assertThat(postRequest.getBody().readUtf8()).contains(AuditReportFormatter.MARKER);
    }

    @Test
    @DisplayName("Should update existing comment (PATCH) when prior AgentTrace comment exists on the PR")
    void shouldUpdateExistingCommentWhenPriorCommentExists() throws Exception {
        String existingCommentsJson = """
            [
              {
                "id": 55555,
                "body": "Normal user comment"
              },
              {
                "id": 77777,
                "body": "<!-- agenttrace-pr-audit -->\\n## 🛡️ AgentTrace Audit Report\\nOld version"
              }
            ]
            """;

        // 1. GET /repos/owner/repo/issues/88/comments -> list containing comment 77777
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(existingCommentsJson));

        // 2. PATCH /repos/owner/repo/issues/comments/77777 -> 200 OK
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"id\": 77777, \"body\": \"updated\"}"));

        commentService.postOrUpdateReviewComment(
                "agenttrace-org/agenttrace-core", 88, mockRecord, Collections.emptyList(), Collections.emptyList());

        // Verify GET comments request
        RecordedRequest getRequest = mockWebServer.takeRequest();
        assertThat(getRequest.getMethod()).isEqualTo("GET");
        assertThat(getRequest.getPath()).isEqualTo("/repos/agenttrace-org/agenttrace-core/issues/88/comments");

        // Verify PATCH request targeted to comment ID 77777
        RecordedRequest patchRequest = mockWebServer.takeRequest();
        assertThat(patchRequest.getMethod()).isEqualTo("PATCH");
        assertThat(patchRequest.getPath()).isEqualTo("/repos/agenttrace-org/agenttrace-core/issues/comments/77777");
        assertThat(patchRequest.getBody().readUtf8()).contains(AuditReportFormatter.MARKER);
    }

    @Test
    @DisplayName("Should safely skip HTTP dispatch when GitHub token is not configured (local dev mode)")
    void shouldSkipDispatchWhenTokenIsMissing() {
        properties.getGithub().setToken("");

        assertDoesNotThrow(() ->
                commentService.postOrUpdateReviewComment(
                        "agenttrace-org/agenttrace-core", 88, mockRecord, Collections.emptyList(), Collections.emptyList())
        );

        assertThat(mockWebServer.getRequestCount()).isZero();
    }

    @Test
    @DisplayName("Should suppress exceptions and log error when GitHub API returns HTTP error")
    void shouldSuppressExceptionsWhenGitHubApiReturnsError() {
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"));

        assertDoesNotThrow(() ->
                commentService.postOrUpdateReviewComment(
                        "agenttrace-org/agenttrace-core", 88, mockRecord, Collections.emptyList(), Collections.emptyList())
        );
    }
}

