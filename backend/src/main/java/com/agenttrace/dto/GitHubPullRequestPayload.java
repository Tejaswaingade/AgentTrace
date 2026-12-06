package com.agenttrace.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * DTO representing relevant sections of GitHub's Pull Request webhook payload.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubPullRequestPayload(
    @JsonProperty("action") String action,
    @JsonProperty("number") Integer number,
    @JsonProperty("pull_request") PullRequestDetails pullRequest,
    @JsonProperty("repository") RepositoryDetails repository,
    @JsonProperty("simulated_diff") String simulatedDiff
) {
    public GitHubPullRequestPayload(
            String action,
            Integer number,
            PullRequestDetails pullRequest,
            RepositoryDetails repository) {
        this(action, number, pullRequest, repository, null);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PullRequestDetails(
        @JsonProperty("number") Integer number,
        @JsonProperty("title") String title,
        @JsonProperty("body") String body,
        @JsonProperty("head") CommitHead head
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CommitHead(
        @JsonProperty("sha") String sha
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RepositoryDetails(
        @JsonProperty("full_name") String fullName,
        @JsonProperty("name") String name
    ) {}
}

