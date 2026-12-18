package com.agenttrace.service;

import com.agenttrace.config.AgentTraceProperties;
import com.agenttrace.core.parser.UnifiedDiffParser;
import com.agenttrace.dto.DiffFileChunk;
import com.agenttrace.entity.ChangeType;
import com.agenttrace.security.GitHubIdentifierValidator;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * Service responsible for fetching and parsing raw Git pull-request diffs from GitHub.
 */
@Slf4j
@Service
public class GitHubDiffService {

    private static final int MAX_DIFF_BYTES = 5 * 1024 * 1024;

    private final AgentTraceProperties properties;
    private final OkHttpClient httpClient;

    @org.springframework.beans.factory.annotation.Autowired
    public GitHubDiffService(AgentTraceProperties properties) {
        this.properties = properties;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(10))
                .readTimeout(Duration.ofSeconds(15))
                .followRedirects(false)
                .build();
    }

    /**
     * Custom constructor allowing HTTP client injection for testing.
     */
    public GitHubDiffService(AgentTraceProperties properties, OkHttpClient httpClient) {
        this.properties = properties;
        this.httpClient = httpClient;
    }

    /**
     * Fetch raw PR diff from GitHub using token authentication, with fallback to public diff endpoints.
     *
     * @param repositoryName    Repository in 'owner/repo' format
     * @param pullRequestNumber Pull request number
     * @param githubToken       GitHub PAT (optional; falls back to agenttrace.github.token property)
     * @return Raw unified diff string, or empty string on failure
     */
    public String fetchPrDiff(String repositoryName, int pullRequestNumber, String githubToken) {
        if (!GitHubIdentifierValidator.isValidRepositoryFullName(repositoryName) || pullRequestNumber <= 0) {
            log.warn("Rejected unsafe PR diff fetch for repo='{}', PR #{}",
                    GitHubIdentifierValidator.sanitizeLogValue(repositoryName), pullRequestNumber);
            return "";
        }

        String token = (githubToken != null && !githubToken.isBlank())
                ? githubToken
                : properties.getGithub().getToken();

        // 1. Attempt authenticated API call
        if (token != null && !token.isBlank()) {
            String apiUrl = "https://api.github.com/repos/" + repositoryName + "/pulls/" + pullRequestNumber;
            log.info("Fetching PR diff via GitHub API: {}", apiUrl);
            try {
                Request request = new Request.Builder()
                        .url(apiUrl)
                        .header("Accept", "application/vnd.github.v3.diff")
                        .header("Authorization", "Bearer " + token)
                        .header("User-Agent", "AgentTrace-Integrity-Auditor")
                        .build();

                try (Response response = httpClient.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        return readBoundedString(response.body());
                    }
                    log.warn("GitHub API diff fetch returned HTTP {}: {}", response.code(), response.message());
                }
            } catch (Exception e) {
                log.warn("Exception fetching diff via GitHub API for {} #{}: {}", repositoryName, pullRequestNumber, e.getMessage());
            }
        }

        // 2. Fallback to public patch-diff endpoint
        String publicUrl = "https://patch-diff.githubusercontent.com/raw/" + repositoryName + "/pull/" + pullRequestNumber + ".diff";
        log.info("Attempting public fallback diff retrieval: {}", publicUrl);
        try {
            Request request = new Request.Builder()
                    .url(publicUrl)
                    .header("User-Agent", "AgentTrace-Integrity-Auditor")
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    return readBoundedString(response.body());
                }
                log.warn("Public fallback diff fetch returned HTTP {}: {}", response.code(), response.message());
            }
        } catch (Exception e) {
            log.error("Failed to fetch public fallback diff for {} #{}: {}", repositoryName, pullRequestNumber, e.getMessage());
        }

        return "";
    }

    private String readBoundedString(ResponseBody body) throws IOException {
        try (InputStream is = body.byteStream()) {
            byte[] buf = is.readNBytes(MAX_DIFF_BYTES);
            return new String(buf, StandardCharsets.UTF_8);
        }
    }

    private static final UnifiedDiffParser DIFF_PARSER = new UnifiedDiffParser();

    /**
     * Parses a raw multi-file unified git diff into structured per-file chunks.
     *
     * @param rawDiff Raw git unified diff string
     * @return List of parsed DiffFileChunk objects
     */
    public List<DiffFileChunk> parseDiff(String rawDiff) {
        return DIFF_PARSER.parse(rawDiff).stream()
                .map(c -> DiffFileChunk.builder()
                        .filePath(c.filePath())
                        .changeType(ChangeType.valueOf(c.changeType().name()))
                        .oldContentDelta(c.oldContent())
                        .newContentDelta(c.newContent())
                        .build())
                .toList();
    }
}
