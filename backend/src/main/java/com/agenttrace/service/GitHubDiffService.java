package com.agenttrace.service;

import com.agenttrace.config.AgentTraceProperties;
import com.agenttrace.dto.DiffFileChunk;
import com.agenttrace.entity.ChangeType;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Service responsible for fetching and parsing raw Git pull-request diffs from GitHub.
 */
@Slf4j
@Service
public class GitHubDiffService {

    private final AgentTraceProperties properties;
    private final OkHttpClient httpClient;

    @org.springframework.beans.factory.annotation.Autowired
    public GitHubDiffService(AgentTraceProperties properties) {
        this.properties = properties;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(10))
                .readTimeout(Duration.ofSeconds(15))
                .followRedirects(true)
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
                        return response.body().string();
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
                    return response.body().string();
                }
                log.warn("Public fallback diff fetch returned HTTP {}: {}", response.code(), response.message());
            }
        } catch (Exception e) {
            log.error("Failed to fetch public fallback diff for {} #{}: {}", repositoryName, pullRequestNumber, e.getMessage());
        }

        return "";
    }

    /**
     * Parses a raw multi-file unified git diff into structured per-file chunks.
     *
     * @param rawDiff Raw git unified diff string
     * @return List of parsed DiffFileChunk objects
     */
    public List<DiffFileChunk> parseDiff(String rawDiff) {
        if (rawDiff == null || rawDiff.isBlank()) {
            return Collections.emptyList();
        }

        List<DiffFileChunk> chunks = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new StringReader(rawDiff))) {
            String line;
            String currentFilePath = null;
            ChangeType currentChangeType = ChangeType.MODIFIED;
            StringBuilder oldContentBuilder = new StringBuilder();
            StringBuilder newContentBuilder = new StringBuilder();
            boolean inHunk = false;

            while ((line = reader.readLine()) != null) {
                if (line.startsWith("diff --git ")) {
                    // Flush previous chunk if exists
                    if (currentFilePath != null) {
                        chunks.add(DiffFileChunk.builder()
                                .filePath(currentFilePath)
                                .changeType(currentChangeType)
                                .oldContentDelta(oldContentBuilder.toString())
                                .newContentDelta(newContentBuilder.toString())
                                .build());
                    }

                    // Reset state for new file
                    currentFilePath = extractFilePath(line);
                    currentChangeType = ChangeType.MODIFIED;
                    oldContentBuilder = new StringBuilder();
                    newContentBuilder = new StringBuilder();
                    inHunk = false;
                } else if (line.startsWith("new file mode")) {
                    currentChangeType = ChangeType.ADDED;
                } else if (line.startsWith("deleted file mode")) {
                    currentChangeType = ChangeType.DELETED;
                } else if (line.startsWith("--- ")) {
                    if (line.contains("/dev/null")) {
                        currentChangeType = ChangeType.ADDED;
                    }
                } else if (line.startsWith("+++ ")) {
                    if (line.contains("/dev/null")) {
                        currentChangeType = ChangeType.DELETED;
                    } else if (line.length() > 6) {
                        String bPath = line.substring(4).trim();
                        if (bPath.startsWith("b/")) {
                            currentFilePath = bPath.substring(2);
                        }
                    }
                } else if (line.startsWith("@@")) {
                    inHunk = true;
                } else if (inHunk) {
                    if (line.startsWith("+")) {
                        newContentBuilder.append(line.substring(1)).append("\n");
                    } else if (line.startsWith("-")) {
                        oldContentBuilder.append(line.substring(1)).append("\n");
                    } else if (line.startsWith(" ")) {
                        String contextLine = line.substring(1);
                        oldContentBuilder.append(contextLine).append("\n");
                        newContentBuilder.append(contextLine).append("\n");
                    }
                }
            }

            // Flush final chunk
            if (currentFilePath != null) {
                chunks.add(DiffFileChunk.builder()
                        .filePath(currentFilePath)
                        .changeType(currentChangeType)
                        .oldContentDelta(oldContentBuilder.toString())
                        .newContentDelta(newContentBuilder.toString())
                        .build());
            }
        } catch (IOException e) {
            log.error("Error parsing git diff: {}", e.getMessage(), e);
        }

        return chunks;
    }

    private String extractFilePath(String diffGitLine) {
        // Line format: "diff --git a/path/to/File.java b/path/to/File.java"
        String[] parts = diffGitLine.split(" ");
        if (parts.length >= 4) {
            String bPath = parts[3];
            if (bPath.startsWith("b/")) {
                return bPath.substring(2);
            }
            return bPath;
        }
        return "unknown/file";
    }
}
