package com.agenttrace.cli.format;

import com.agenttrace.core.model.ClassModification;
import com.agenttrace.core.model.RiskCategory;
import com.agenttrace.core.model.RiskSeverity;
import com.agenttrace.core.model.RuleFinding;
import com.agenttrace.core.model.Tier1AuditReport;

import java.util.List;
import java.util.Locale;

/**
 * Human-readable terminal text formatter with clear next-step remediation guidance on failures.
 */
public class TextReportFormatter implements ReportFormatter {

    private final int maxFindingsShown;

    public TextReportFormatter() {
        this(Integer.MAX_VALUE);
    }

    public TextReportFormatter(int maxFindingsShown) {
        this.maxFindingsShown = maxFindingsShown > 0 ? maxFindingsShown : Integer.MAX_VALUE;
    }

    @Override
    public String format(Tier1AuditReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("AgentTrace Tier-1 Integrity Check (")
                .append(report.baseRef()).append("..").append(report.headRef()).append(")\n");
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append(report.summary()).append("\n");

        if (!report.modifications().isEmpty()) {
            sb.append("\nModified Java Classes (").append(report.modifications().size()).append("):\n");
            for (ClassModification mod : report.modifications()) {
                sb.append("  - ").append(mod.className())
                        .append(" [").append(mod.changeType()).append("] ")
                        .append("(").append(mod.filePath()).append(")");
                if (!mod.droppedAnnotations().isEmpty()) {
                    sb.append(" | dropped: ").append(String.join(", ", mod.droppedAnnotations()));
                }
                if (mod.droppedNullChecksCount() > 0) {
                    sb.append(" | dropped-null-checks: ").append(mod.droppedNullChecksCount());
                }
                sb.append("\n");
            }
        }

        if (report.findings().isEmpty()) {
            sb.append("\n[PASS] No Tier-1 findings detected.\n");
        } else {
            List<RuleFinding> visible = report.findings().stream().limit(maxFindingsShown).toList();
            sb.append("\nFindings (").append(report.findings().size()).append("):\n");
            for (RuleFinding f : visible) {
                String loc = f.lineNumber() != null ? f.filePath() + ":" + f.lineNumber() : f.filePath();
                sb.append("  [").append(f.severity()).append("] ")
                        .append(f.ruleId()).append(" ")
                        .append(loc).append(" - ")
                        .append(f.message()).append("\n");
                sb.append("    Suggested fix: ").append(suggestFix(f)).append("\n");
            }
            if (report.findings().size() > visible.size()) {
                sb.append("  ... and ").append(report.findings().size() - visible.size())
                        .append(" more finding(s) truncated by maxFindingsShown=").append(maxFindingsShown).append(".\n");
            }

            String exampleRule = visible.get(0).ruleId() != null ? visible.get(0).ruleId() : "AT001";
            boolean hasBlocking = report.hasFindingAtLeast(RiskSeverity.WARNING);
            sb.append("\nWhat to do next:\n");
            sb.append("  1. Apply the suggested fix above (or re-run with --format markdown for PR summary).\n");
            sb.append("  2. To suppress an intentional change / false alarm on a GitHub PR, comment:\n");
            sb.append("       /agenttrace accept ").append(exampleRule).append(" reason: <brief explanation>\n");
            sb.append("  3. To customize rules or fail thresholds locally, add .agenttrace.yml or pass --fail-on ")
                    .append(hasBlocking ? "critical|none.\n" : "none.\n");
        }
        return sb.toString();
    }

    private static String suggestFix(RuleFinding f) {
        String rule = f.ruleId() != null ? f.ruleId().toUpperCase(Locale.ROOT) : "";
        String msg = f.message() != null ? f.message().toLowerCase(Locale.ROOT) : "";
        if ("AT004".equals(rule) || msg.contains("securityconfig") || msg.contains("permitall") || msg.contains("csrf")) {
            return "Restore CSRF protection and require authentication on restricted routes.";
        }
        if ("AT003".equals(rule)) {
            return "Add @PreAuthorize or equivalent auth guard matching sibling endpoints.";
        }
        if ("AT001".equals(rule) && msg.contains("@transactional")) {
            return "Restore @Transactional on the service method to keep updates atomic.";
        }
        if ("AT001".equals(rule)) {
            return "Restore the removed security/validation annotation before merging.";
        }
        if ("AT002".equals(rule) || f.category() == RiskCategory.DROPPED_ERROR_BOUNDARY) {
            return "Restore Objects.requireNonNull() or add defensive null validation.";
        }
        if ("AT005".equals(rule) || f.category() == RiskCategory.UNREQUESTED_SCOPE_CREEP) {
            return "Revert unrelated config/infra edits or move them into a scoped PR.";
        }
        return "Resolve architectural integrity regression before merging.";
    }
}
