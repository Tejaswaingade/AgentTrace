package com.agenttrace.dto;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.entity.ClassModificationRecord;
import lombok.Builder;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Detailed DTO representation of an AuditRecord including associated AST modifications and risk findings.
 */
@Builder
public record AuditRecordDetailDto(
        UUID id,
        String repositoryName,
        Integer pullRequestNumber,
        String prTitle,
        String prDescription,
        String commitSha,
        Integer intentMatchScore,
        String auditSummary,
        Integer flaggedRisksCount,
        AuditStatus status,
        Instant createdAt,
        Instant updatedAt,
        List<ClassModificationDto> classModifications,
        List<RiskFindingResponseDto> riskFindings
) {
    public static AuditRecordDetailDto fromEntity(AuditRecord record,
                                                 List<ClassModificationRecord> modifications,
                                                 List<AuditRiskFinding> findings) {
        if (record == null) {
            return null;
        }

        List<ClassModificationDto> modDtos = (modifications != null)
                ? modifications.stream().map(ClassModificationDto::fromEntity).toList()
                : Collections.emptyList();

        List<RiskFindingResponseDto> findingDtos = (findings != null)
                ? findings.stream().map(RiskFindingResponseDto::fromEntity).toList()
                : Collections.emptyList();

        return AuditRecordDetailDto.builder()
                .id(record.getId())
                .repositoryName(record.getRepositoryName())
                .pullRequestNumber(record.getPullRequestNumber())
                .prTitle(record.getPrTitle())
                .prDescription(record.getPrDescription())
                .commitSha(record.getCommitSha())
                .intentMatchScore(record.getIntentMatchScore())
                .auditSummary(record.getAuditSummary())
                .flaggedRisksCount(record.getFlaggedRisksCount())
                .status(record.getStatus())
                .createdAt(record.getCreatedAt())
                .updatedAt(record.getUpdatedAt())
                .classModifications(modDtos)
                .riskFindings(findingDtos)
                .build();
    }
}

