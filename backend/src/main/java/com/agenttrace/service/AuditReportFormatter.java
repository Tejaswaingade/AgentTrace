package com.agenttrace.service;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.entity.RiskSeverity;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Service formatting structured PR audit results into GitHub-flavored Markdown reports.
 */
@Component
public class AuditReportFormatter {

    public static final String MARKER = "<!-- agenttrace-pr-audit -->";

    /**
     * Formats an AuditRecord, its ClassModificationRecords, and its AuditRiskFindings
     * into a high-signal GitHub Markdown report.
     *
     * @param auditRecord         The parent audit record
     * @param findings            List of detected risk findings
     * @param classModifications  List of modified class records from AST analysis
     * @return Markdown report string
     */
    public String formatReport(AuditRecord auditRecord,
                               List<AuditRiskFinding> findings,
                               List<ClassModificationRecord> classModifications) {
        StringBuilder sb = new StringBuilder();

        // 1. Hidden marker tag for idempotent comment updating
        sb.append(MARKER).append("\n");
        sb.append("## 🛡️ AgentTrace Audit Report\n\n");

        // 2. Intent Match Score & Status badge
        int score = (auditRecord != null && auditRecord.getIntentMatchScore() != null)
                ? auditRecord.getIntentMatchScore()
                : 0;

        boolean allAccepted = findings != null && !findings.isEmpty() && findings.stream()
                .allMatch(f -> f.getStatus() == com.agenttrace.entity.FindingStatus.ACCEPTED);

        boolean hasCritical = findings != null && findings.stream()
                .filter(f -> f.getStatus() != com.agenttrace.entity.FindingStatus.ACCEPTED)
                .anyMatch(f -> f.getSeverity() == RiskSeverity.CRITICAL);

        String badge;
        String status;
        if (allAccepted) {
            badge = "🟢";
            status = "Approved (Risks Accepted)";
        } else if (score >= 80 && !hasCritical) {
            badge = "🟢";
            status = "Approved";
        } else if (score >= 60 && !hasCritical) {
            badge = "🟡";
            status = "Action Required (Review Recommended)";
        } else {
            badge = "🔴";
            status = "Action Required (High Risk Regressions Flagged)";
        }

        sb.append(String.format("**Intent Match Score:** `[%d%%]` %s\n", score, badge));
        sb.append(String.format("**Status:** %s\n\n", status));

        // 3. Executive Summary
        sb.append("### 📋 Executive Summary\n");
        String summary = (auditRecord != null) ? auditRecord.getAuditSummary() : null;
        if (summary != null && !summary.isBlank()) {
            String[] lines = summary.split("\r?\n");
            for (String line : lines) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) {
                    if (trimmed.startsWith("•") || trimmed.startsWith("-") || trimmed.startsWith("*")) {
                        sb.append("- ").append(trimmed.replaceFirst("^[•\\-*]\\s*", "")).append("\n");
                    } else {
                        sb.append("- ").append(trimmed).append("\n");
                    }
                }
            }
        } else {
            sb.append("- No executive summary provided.\n");
        }
        sb.append("\n");

        // 4. Blast Radius (AST Structural Changes)
        sb.append("### 💥 Blast Radius (AST Structural Changes)\n");
        sb.append("| Class / File | Change Type | Dropped Annotations | Null-Check Deltas |\n");
        sb.append("| :--- | :--- | :--- | :--- |\n");

        if (classModifications == null || classModifications.isEmpty()) {
            sb.append("| None | - | None | 0 checks removed |\n");
        } else {
            for (ClassModificationRecord mod : classModifications) {
                String target;
                if (mod.getClassName() != null && !mod.getClassName().isBlank()) {
                    target = "`" + mod.getClassName() + "`";
                } else if (mod.getFilePath() != null && !mod.getFilePath().isBlank()) {
                    target = "`" + mod.getFilePath() + "`";
                } else {
                    target = "`Unknown`";
                }

                String changeType = (mod.getChangeType() != null) ? mod.getChangeType().name() : "MODIFIED";

                String droppedAnn;
                if (mod.getDroppedAnnotations() != null && !mod.getDroppedAnnotations().isEmpty()) {
                    droppedAnn = mod.getDroppedAnnotations().stream()
                            .map(a -> "`" + a + "` ⚠️")
                            .reduce((a, b) -> a + ", " + b)
                            .orElse("None");
                } else {
                    droppedAnn = "None";
                }

                String nullChecks = (mod.getDroppedNullChecksCount() > 0)
                        ? "-" + mod.getDroppedNullChecksCount() + " checks removed"
                        : "0 checks removed";

                sb.append(String.format("| %s | %s | %s | %s |\n", target, changeType, droppedAnn, nullChecks));
            }
        }
        sb.append("\n");

        // 5. Flagged Integrity Risks
        int riskCount = (findings != null)
                ? (int) findings.stream()
                        .filter(f -> f.getStatus() != com.agenttrace.entity.FindingStatus.ACCEPTED)
                        .count()
                : 0;
        int acceptedCount = (findings != null)
                ? (int) findings.stream()
                        .filter(f -> f.getStatus() == com.agenttrace.entity.FindingStatus.ACCEPTED)
                        .count()
                : 0;
        String countSuffix = acceptedCount > 0
                ? String.format("%d open, %d accepted", riskCount, acceptedCount)
                : String.valueOf(riskCount);
        sb.append(String.format("### ⚠️ Flagged Integrity Risks (%s)\n", countSuffix));

        if (findings == null || findings.isEmpty()) {
            sb.append("- None. No architectural violations or integrity regressions flagged.\n");
        } else {
            for (AuditRiskFinding finding : findings) {
                String loc;
                if (finding.getFilePath() != null && !finding.getFilePath().isBlank()) {
                    loc = (finding.getLineNumber() != null)
                            ? String.format("`%s:%d`", finding.getFilePath(), finding.getLineNumber())
                            : String.format("`%s`", finding.getFilePath());
                } else {
                    loc = "`PR Scope`";
                }

                String severity = (finding.getSeverity() != null) ? finding.getSeverity().name() : "WARNING";
                String desc = (finding.getDescription() != null) ? finding.getDescription() : "Integrity risk flagged";
                String rulePrefix = (finding.getRuleId() != null && !finding.getRuleId().isBlank())
                        ? finding.getRuleId() + " | "
                        : "";

                if (finding.getStatus() == com.agenttrace.entity.FindingStatus.ACCEPTED) {
                    String approver = (finding.getAcceptedBy() != null && !finding.getAcceptedBy().isBlank())
                            ? "@" + finding.getAcceptedBy()
                            : "maintainer";
                    String reason = (finding.getAcceptanceReason() != null && !finding.getAcceptanceReason().isBlank())
                            ? finding.getAcceptanceReason()
                            : "Accepted";
                    sb.append(String.format("- **[ACCEPTED | %s%s]** %s - %s *(Approved by %s: %s)*",
                            rulePrefix, severity, loc, desc, approver, reason));
                } else {
                    sb.append(String.format("- **[%s%s]** %s - %s", rulePrefix, severity, loc, desc));
                }

                if (finding.getCodeSnippet() != null && !finding.getCodeSnippet().isBlank()) {
                    sb.append(String.format(" (Snippet: `%s`)", finding.getCodeSnippet().replace("\n", " ").trim()));
                }
                sb.append("\n");
            }
        }

        sb.append("\n---\n*Generated automatically by AgentTrace AI Integrity Gate.*\n");

        return sb.toString();
    }
}

