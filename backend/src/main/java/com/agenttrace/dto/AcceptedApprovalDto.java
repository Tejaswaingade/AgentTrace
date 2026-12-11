package com.agenttrace.dto;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO representing an accepted risk finding / approval entry for the dashboard.
 */
@Builder
public record AcceptedApprovalDto(
        UUID id,
        UUID auditRecordId,
        String repositoryName,
        Integer pullRequestNumber,
        String prTitle,
        String ruleId,
        RiskSeverity severity,
        RiskCategory category,
        String filePath,
        Integer lineNumber,
        String description,
        String acceptedBy,
        Instant acceptedAt,
        String acceptanceReason
) {
    public static AcceptedApprovalDto fromEntity(AuditRiskFinding finding) {
        AuditRecord record = finding.getAuditRecord();
        return AcceptedApprovalDto.builder()
                .id(finding.getId())
                .auditRecordId(record != null ? record.getId() : null)
                .repositoryName(record != null ? record.getRepositoryName() : null)
                .pullRequestNumber(record != null ? record.getPullRequestNumber() : null)
                .prTitle(record != null ? record.getPrTitle() : null)
                .ruleId(finding.getRuleId())
                .severity(finding.getSeverity())
                .category(finding.getCategory())
                .filePath(finding.getFilePath())
                .lineNumber(finding.getLineNumber())
                .description(finding.getDescription())
                .acceptedBy(finding.getAcceptedBy())
                .acceptedAt(finding.getAcceptedAt())
                .acceptanceReason(finding.getAcceptanceReason())
                .build();
    }
}
