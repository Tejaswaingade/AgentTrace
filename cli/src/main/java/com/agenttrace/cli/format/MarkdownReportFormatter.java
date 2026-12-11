package com.agenttrace.cli.format;

import com.agenttrace.core.model.ClassModification;
import com.agenttrace.core.model.RiskSeverity;
import com.agenttrace.core.model.RuleFinding;
import com.agenttrace.core.model.Tier1AuditReport;

import java.util.List;

/**
 * Generates a Markdown PR comment report with a deterministic HTML marker for idempotent updates.
 */
public class MarkdownReportFormatter implements ReportFormatter {

    public static final String COMMENT_MARKER = "<!-- agenttrace-pr-audit -->";

    private final int maxFindingsShown;

    public MarkdownReportFormatter() {
        this(Integer.MAX_VALUE);
    }

    public MarkdownReportFormatter(int maxFindingsShown) {
        this.maxFindingsShown = maxFindingsShown > 0 ? maxFindingsShown : Integer.MAX_VALUE;
    }

    @Override
    public String format(Tier1AuditReport report) {
        boolean hasCritical = report.hasFindingAtLeast(RiskSeverity.CRITICAL);
        boolean hasFindings = !report.findings().isEmpty();
        String statusBadge = !hasFindings
                ? "Approved (Zero Tier-1 Regressions)"
                : hasCritical ? "Action Required (Critical Regressions Flagged)" : "Review Recommended";

        StringBuilder sb = new StringBuilder();
        sb.append(COMMENT_MARKER).append("\n");
        sb.append("## AgentTrace Tier-1 Audit Report\n\n");
        sb.append("**Diff Range:** `").append(report.baseRef()).append("..").append(report.headRef()).append("`\n");
        sb.append("**Status:** ").append(statusBadge).append("\n");
        sb.append("**Summary:** ").append(report.summary()).append("\n\n");

        if (!report.modifications().isEmpty()) {
            sb.append("### AST Blast Radius\n");
            sb.append("| Class | Change | Dropped Annotations | Null-Check Deltas |\n");
            sb.append("| :--- | :--- | :--- | :--- |\n");
            for (ClassModification mod : report.modifications()) {
                String dropped = mod.droppedAnnotations().isEmpty()
                        ? "None"
                        : String.join(", ", mod.droppedAnnotations());
                sb.append("| `").append(mod.className()).append("` | ")
                        .append(mod.changeType()).append(" | ")
                        .append(dropped).append(" | ")
                        .append(mod.droppedNullChecksCount() > 0
                                ? "-" + mod.droppedNullChecksCount() + " checks removed"
                                : "0")
                        .append(" |\n");
            }
            sb.append("\n");
        }

        sb.append("### Flagged Findings (").append(report.findings().size()).append(")\n");
        if (report.findings().isEmpty()) {
            sb.append("- None. All deterministic AST and security checks passed.\n");
        } else {
            List<RuleFinding> visible = report.findings().stream().limit(maxFindingsShown).toList();
            for (RuleFinding f : visible) {
                String loc = f.lineNumber() != null ? f.filePath() + ":" + f.lineNumber() : f.filePath();
                sb.append("- **[").append(f.severity()).append("]** (`").append(f.ruleId()).append("`) `")
                        .append(loc).append("` - ").append(f.message()).append("\n");
            }
            if (report.findings().size() > visible.size()) {
                sb.append("- *...and ").append(report.findings().size() - visible.size())
                        .append(" more finding(s) truncated by `maxFindingsShown=").append(maxFindingsShown).append("`.*\n");
            }
        }

        sb.append("\n---\n*Generated automatically by AgentTrace CLI (Tier-1 standalone AST gate).*");
        return sb.toString() + "\n";
    }
}
