package com.agenttrace.service;

import com.agenttrace.config.AgentTraceProperties;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.security.GitHubIdentifierValidator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/**
 * Service responsible for publishing or updating automated AgentTrace PR audit review comments on GitHub.
 * Handles token permission verification, real comment dispatches, and graceful fallback simulation with zero runtime crashes.
 */
@Slf4j
@Service
public class GitHubPrCommentService {

    private final AgentTraceProperties properties;
    private final AuditReportFormatter formatter;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    @Autowired
    public GitHubPrCommentService(AgentTraceProperties properties,
                                  AuditReportFormatter formatter,
                                  ObjectMapper objectMapper,
                                  RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.formatter = formatter;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = restClientBuilder.requestFactory(factory).build();
    }

    /**
     * Testing constructor allowing pre-configured RestClient injection.
     */
    public GitHubPrCommentService(AgentTraceProperties properties,
                                  AuditReportFormatter formatter,
                                  ObjectMapper objectMapper,
                                  RestClient restClient) {
        this.properties = properties;
        this.formatter = formatter;
        this.objectMapper = objectMapper;
        this.restClient = restClient;
    }

    /**
     * Publishes or updates the AgentTrace PR review audit comment on GitHub.
     * Searches existing PR comments for the marker tag; updates if found, otherwise posts a new comment.
     * If no GitHub token is present or invalid, logs a structured simulation report and exits safely with zero runtime crashes.
     *
     * @param repoFullName        Repository name in "owner/repo" format
     * @param prNumber            Pull request number
     * @param auditRecord         AuditRecord entity
     * @param findings            List of detected risk findings
     * @param classModifications  List of AST class modifications
     */
    public void postOrUpdateReviewComment(String repoFullName,
                                         int prNumber,
                                         AuditRecord auditRecord,
                                         List<AuditRiskFinding> findings,
                                         List<ClassModificationRecord> classModifications) {
        String reportMarkdown = formatter.formatReport(auditRecord, findings, classModifications);

        String token = properties.getGithub().getToken();
        if (token == null || token.isBlank()) {
            log.info("\n=======================================================\n" +
                     "[AgentTrace PR Comment Simulation Mode - Zero Crash]\n" +
                     "Repository : {}\n" +
                     "PR Number  : #{}\n" +
                     "Score      : {}%\n" +
                     "Risks      : {} flagged\n" +
                     "Token      : ABSENT (Local dev / Free-tier simulation)\n" +
                     "-------------------------------------------------------\n" +
                     "{}\n" +
                     "=======================================================",
                    repoFullName, prNumber, auditRecord != null ? auditRecord.getIntentMatchScore() : 0,
                    findings != null ? findings.size() : 0, reportMarkdown);
            return;
        }

        String baseUrl = properties.getGithub().getApiBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://api.github.com";
        }
        baseUrl = baseUrl.replaceAll("/+$", "");

        if (!GitHubIdentifierValidator.isValidRepositoryFullName(repoFullName) || prNumber <= 0) {
            log.warn("Rejected PR comment dispatch for invalid repository '{}' or PR #{}",
                    GitHubIdentifierValidator.sanitizeLogValue(repoFullName), prNumber);
            return;
        }

        try {
            OptionalLong existingCommentId = findExistingAuditCommentId(baseUrl, repoFullName, prNumber, token);

            if (existingCommentId.isPresent()) {
                long commentId = existingCommentId.getAsLong();
                log.info("Found existing AgentTrace comment ID: {} on {} PR #{}. Updating comment...",
                        commentId, repoFullName, prNumber);
                updateComment(baseUrl, repoFullName, commentId, reportMarkdown, token);
                log.info("Successfully updated AgentTrace audit comment (ID: {}) on {} PR #{}",
                        commentId, repoFullName, prNumber);
            } else {
                log.info("No prior AgentTrace comment found on {} PR #{}. Creating new comment...",
                        repoFullName, prNumber);
                createComment(baseUrl, repoFullName, prNumber, reportMarkdown, token);
                log.info("Successfully posted new AgentTrace audit comment on {} PR #{}",
                        repoFullName, prNumber);
            }
        } catch (Exception e) {
            log.warn("GitHub API comment dispatch bypassed for {} PR #{} ({}). Running in safe simulation mode with zero runtime crashes.",
                    repoFullName, prNumber, e.getMessage());
            log.debug("Simulated Report Payload:\n{}", reportMarkdown);
        }
    }

    /**
     * Verifies whether the configured GitHub token is authenticated and functional.
     *
     * @return true if token is valid and authenticated
     */
    public boolean verifyTokenPermissions() {
        String token = properties.getGithub().getToken();
        if (token == null || token.isBlank()) {
            return false;
        }
        String baseUrl = properties.getGithub().getApiBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://api.github.com";
        }
        baseUrl = baseUrl.replaceAll("/+$", "");
        try {
            String response = restClient.get()
                    .uri(baseUrl + "/user")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                    .retrieve()
                    .body(String.class);
            return response != null && !response.isBlank();
        } catch (Exception e) {
            log.debug("GitHub token verification failed: {}", e.getMessage());
            return false;
        }
    }

    private OptionalLong findExistingAuditCommentId(String baseUrl, String repoFullName, int prNumber, String token) throws Exception {
        String url = String.format("%s/repos/%s/issues/%d/comments", baseUrl, repoFullName, prNumber);

        String responseJson = restClient.get()
                .uri(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .retrieve()
                .body(String.class);

        if (responseJson == null || responseJson.isBlank()) {
            return OptionalLong.empty();
        }

        JsonNode root = objectMapper.readTree(responseJson);
        if (root.isArray()) {
            for (JsonNode commentNode : root) {
                String body = commentNode.path("body").asText("");
                if (body.contains(AuditReportFormatter.MARKER)) {
                    long id = commentNode.path("id").asLong();
                    return OptionalLong.of(id);
                }
            }
        }

        return OptionalLong.empty();
    }

    private void updateComment(String baseUrl, String repoFullName, long commentId, String markdown, String token) {
        String url = String.format("%s/repos/%s/issues/comments/%d", baseUrl, repoFullName, commentId);

        restClient.patch()
                .uri(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("body", markdown))
                .retrieve()
                .toBodilessEntity();
    }

    private void createComment(String baseUrl, String repoFullName, int prNumber, String markdown, String token) {
        String url = String.format("%s/repos/%s/issues/%d/comments", baseUrl, repoFullName, prNumber);

        restClient.post()
                .uri(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("body", markdown))
                .retrieve()
                .toBodilessEntity();
    }
}
