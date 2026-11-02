package com.agenttrace.dto;

import com.agenttrace.entity.AuditStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/**
 * Standard response returned upon accepting and persisting an audit record from a webhook event.
 */
@Builder
public record WebhookResponse(
    UUID auditId,
    String repositoryName,
    Integer pullRequestNumber,
    String commitSha,
    AuditStatus status,
    String message,
    Instant timestamp
) {}

