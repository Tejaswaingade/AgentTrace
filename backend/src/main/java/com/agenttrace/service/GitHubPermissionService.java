package com.agenttrace.service;

import com.agenttrace.config.AgentTraceProperties;
import com.agenttrace.security.GitHubIdentifierValidator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Verifies repository collaborator permissions directly against the GitHub REST API.
 * Never trusts identities embedded in comment bodies.
 */
@Service
public class GitHubPermissionService {

    private static final Logger log = LoggerFactory.getLogger(GitHubPermissionService.class);

    private final AgentTraceProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public GitHubPermissionService(AgentTraceProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.create();
    }

    /**
     * Checks whether {@code username} holds {@code write} or {@code admin} collaborator permission
     * on {@code repositoryFullName} ({owner}/{repo}). Fails closed on any error or missing token.
     */
    public boolean hasWriteOrAdminPermission(String repositoryFullName, String username) {
        if (!GitHubIdentifierValidator.isValidRepositoryFullName(repositoryFullName)
                || !GitHubIdentifierValidator.isValidUsername(username)) {
            log.warn("Rejected permission check with invalid repository '{}' or username '{}'",
                    GitHubIdentifierValidator.sanitizeLogValue(repositoryFullName),
                    GitHubIdentifierValidator.sanitizeLogValue(username));
            return false;
        }

        String token = properties.getGithub().getToken();
        if (token == null || token.isBlank()) {
            log.warn("Cannot verify collaborator permission for '{}' on '{}': GitHub token is not configured",
                    username, repositoryFullName);
            return false;
        }

        String apiBase = properties.getGithub().getApiBaseUrl();
        if (apiBase == null || apiBase.isBlank()) {
            apiBase = "https://api.github.com";
        }
        String normalizedBase = apiBase.endsWith("/") ? apiBase.substring(0, apiBase.length() - 1) : apiBase;
        String url = normalizedBase + "/repos/" + repositoryFullName + "/collaborators/" + username + "/permission";

        try {
            String body = restClient.get()
                    .uri(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer " + token)
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .header("User-Agent", "AgentTrace-Auditor")
                    .retrieve()
                    .body(String.class);

            if (body == null || body.isBlank()) {
                return false;
            }
            JsonNode root = objectMapper.readTree(body);
            String permission = root.path("permission").asText("");
            boolean allowed = "write".equalsIgnoreCase(permission) || "admin".equalsIgnoreCase(permission);
            log.info("GitHub permission check for user '{}' on '{}': permission='{}', allowed={}",
                    username, repositoryFullName, permission, allowed);
            return allowed;
        } catch (Exception e) {
            log.warn("GitHub permission check failed for user '{}' on '{}': {}",
                    username, repositoryFullName, e.getMessage());
            return false;
        }
    }
}
