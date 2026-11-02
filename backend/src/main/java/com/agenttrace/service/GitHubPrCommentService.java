package com.agenttrace.service;

import com.agenttrace.config.AgentTraceProperties;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.ClassModificationRecord;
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
     * If no GitHub token is present, logs the formatted report at INFO level and exits safely.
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
            log.info("GitHub token not configured (local dev mode). Skipping GitHub comment dispatch for {} PR #{}.\nRendered Markdown Report:\n{}",
                    repoFullName, prNumber, reportMarkdown);
            return;
        }

        String baseUrl = properties.getGithub().getApiBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "https://api.github.com";
        }
        baseUrl = baseUrl.replaceAll("/+$", "");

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
            log.error("Failed to post or update GitHub review comment for {} PR #{}: {}",
                    repoFullName, prNumber, e.getMessage(), e);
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

