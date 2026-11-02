package com.agenttrace.dto;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/**
 * Summary DTO of an AuditRecord for paginated dashboard listings.
 */
@Builder
public record AuditRecordSummaryDto(
        UUID id,
        String repositoryName,
        Integer pullRequestNumber,
        String prTitle,
        String commitSha,
        Integer intentMatchScore,
        Integer flaggedRisksCount,
        AuditStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static AuditRecordSummaryDto fromEntity(AuditRecord record) {
        if (record == null) {
            return null;
        }
        return AuditRecordSummaryDto.builder()
                .id(record.getId())
                .repositoryName(record.getRepositoryName())
                .pullRequestNumber(record.getPullRequestNumber())
                .prTitle(record.getPrTitle())
                .commitSha(record.getCommitSha())
                .intentMatchScore(record.getIntentMatchScore())
                .flaggedRisksCount(record.getFlaggedRisksCount())
                .status(record.getStatus())
                .createdAt(record.getCreatedAt())
                .updatedAt(record.getUpdatedAt())
                .build();
    }
}

