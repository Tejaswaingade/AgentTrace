package com.agenttrace.cli.format;

import com.agenttrace.core.model.ClassModification;
import com.agenttrace.core.model.RuleFinding;
import com.agenttrace.core.model.Tier1AuditReport;

import java.util.List;

/**
 * Human-readable terminal text formatter.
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
            }
            if (report.findings().size() > visible.size()) {
                sb.append("  ... and ").append(report.findings().size() - visible.size())
                        .append(" more finding(s) truncated by maxFindingsShown=").append(maxFindingsShown).append(".\n");
            }
        }
        return sb.toString();
    }
}
