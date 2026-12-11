package com.agenttrace.dto;

import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.FindingStatus;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO representing an individual persisted risk finding for the REST API response.
 */
@Builder
public record RiskFindingResponseDto(
        UUID id,
        String ruleId,
        RiskSeverity severity,
        RiskCategory category,
        FindingStatus status,
        String filePath,
        Integer lineNumber,
        String description,
        String codeSnippet,
        String acceptedBy,
        Instant acceptedAt,
        String acceptanceReason,
        Instant createdAt
) {
    public static RiskFindingResponseDto fromEntity(AuditRiskFinding entity) {
        if (entity == null) {
            return null;
        }
        return RiskFindingResponseDto.builder()
                .id(entity.getId())
                .ruleId(entity.getRuleId())
                .severity(entity.getSeverity())
                .category(entity.getCategory())
                .status(entity.getStatus() != null ? entity.getStatus() : FindingStatus.OPEN)
                .filePath(entity.getFilePath())
                .lineNumber(entity.getLineNumber())
                .description(entity.getDescription())
                .codeSnippet(entity.getCodeSnippet())
                .acceptedBy(entity.getAcceptedBy())
                .acceptedAt(entity.getAcceptedAt())
                .acceptanceReason(entity.getAcceptanceReason())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
