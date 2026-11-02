package com.agenttrace.dto;

import com.agenttrace.entity.AuditRiskFinding;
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
        RiskSeverity severity,
        RiskCategory category,
        String filePath,
        Integer lineNumber,
        String description,
        String codeSnippet,
        Instant createdAt
) {
    public static RiskFindingResponseDto fromEntity(AuditRiskFinding entity) {
        if (entity == null) {
            return null;
        }
        return RiskFindingResponseDto.builder()
                .id(entity.getId())
                .severity(entity.getSeverity())
                .category(entity.getCategory())
                .filePath(entity.getFilePath())
                .lineNumber(entity.getLineNumber())
                .description(entity.getDescription())
                .codeSnippet(entity.getCodeSnippet())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

