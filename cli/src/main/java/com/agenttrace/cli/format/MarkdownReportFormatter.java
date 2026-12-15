package com.agenttrace.cli.format;

import com.agenttrace.core.model.ClassModification;
import com.agenttrace.core.model.RiskCategory;
import com.agenttrace.core.model.RiskSeverity;
import com.agenttrace.core.model.RuleFinding;
import com.agenttrace.core.model.Tier1AuditReport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Generates a concise (&lt; 25 line) Markdown PR comment report with a deterministic HTML marker
 * for idempotent updates.
 */
public class MarkdownReportFormatter implements ReportFormatter {

    public static final String COMMENT_MARKER = "<!-- agenttrace-pr-audit -->";
    private static final int TOP_LIMIT = 3;
    private static final int MAX_TOTAL_LINES = 24;

    private final int maxFindingsShown;

    public MarkdownReportFormatter() {
        this(TOP_LIMIT);
    }

    public MarkdownReportFormatter(int maxFindingsShown) {
        this.maxFindingsShown = maxFindingsShown > 0 ? Math.min(maxFindingsShown, TOP_LIMIT) : TOP_LIMIT;
    }

    @Override
    public String format(Tier1AuditReport report) {
        List<RuleFinding> sorted = report.findings().stream()
                .sorted(Comparator.comparingInt(f -> severityRank(f.severity())))
                .toList();

        int criticalCount = countBySeverity(sorted, RiskSeverity.CRITICAL);
        int warningCount = countBySeverity(sorted, RiskSeverity.WARNING);
        int infoCount = countBySeverity(sorted, RiskSeverity.INFO);

        List<String> lines = new ArrayList<>();
        lines.add(COMMENT_MARKER);

        // 1. One-line verdict (Tier-1 CLI has no LLM intent check)
        if (criticalCount > 0) {
            lines.add("🔴 **FAIL** — Critical regressions flagged (Intent check unavailable — Tier-1 CLI)");
        } else if (warningCount > 0) {
            lines.add("🟡 **REVIEW** — Warnings flagged (Intent check unavailable — Tier-1 CLI)");
        } else {
            lines.add("🟢 **PASS** — No static regressions flagged (Intent check unavailable — Tier-1 CLI)");
        }

        // 2. Counts by severity
        lines.add(String.format("**Severity:** Critical: %d | Warning: %d | Info: %d",
                criticalCount, warningCount, infoCount));

        // 3. Top 3 findings with file, line, 1-sentence explanation, suggested fix
        int showCount = Math.min(maxFindingsShown, sorted.size());
        List<RuleFinding> topFindings = sorted.subList(0, showCount);
        List<RuleFinding> hiddenFindings = sorted.size() > showCount
                ? sorted.subList(showCount, sorted.size())
                : List.of();

        if (topFindings.isEmpty()) {
            lines.add("**Top Findings:** None — all Tier-1 AST and security checks passed.");
        } else {
            lines.add("**Top Findings:**");
            for (int i = 0; i < topFindings.size(); i++) {
                lines.add(formatFindingLine((i + 1) + ".", topFindings.get(i)));
            }
            if (!hiddenFindings.isEmpty()) {
                lines.add(String.format("*+%d hidden finding(s) omitted (expanded in details below).*",
                        hiddenFindings.size()));
            }
        }

        // 4. Full trace link (GitHub Actions run link when running in CI, or local diff fallback)
        lines.add("**Full Trace:** [View full trace & SARIF report](" + buildTraceUrl(report) + ")");

        // 5. Collapsed details block bounded strictly < 25 lines
        lines.add(String.format("<details><summary>Details: AST blast radius (%d file(s)) & hidden findings (%d)</summary>",
                report.modifications().size(), hiddenFindings.size()));
        lines.add("");

        int reserve = 1 + (report.modifications().isEmpty() ? 0 : 1) + 1; // </details> + AST + diff summary
        int available = Math.max(0, MAX_TOTAL_LINES - lines.size() - reserve);
        if (!hiddenFindings.isEmpty()) {
            int toShow = available > 0 ? Math.min(hiddenFindings.size(), available) : 0;
            if (hiddenFindings.size() > toShow && toShow > 0) {
                toShow = Math.max(0, toShow - 1);
            }
            for (int i = 0; i < toShow; i++) {
                lines.add(formatFindingLine("-", hiddenFindings.get(i)));
            }
            if (hiddenFindings.size() > toShow) {
                lines.add(String.format("- *+%d additional hidden finding(s) in SARIF/full trace.*",
                        hiddenFindings.size() - toShow));
            }
        }

        if (!report.modifications().isEmpty()) {
            String blast = report.modifications().stream()
                    .limit(3)
                    .map(MarkdownReportFormatter::formatMod)
                    .collect(Collectors.joining("; "));
            if (report.modifications().size() > 3) {
                blast += "; +" + (report.modifications().size() - 3) + " more";
            }
            lines.add("- **AST Blast Radius:** " + blast);
        }

        lines.add(String.format("- **Diff Range:** `%s..%s` — %s",
                report.baseRef(), report.headRef(), report.summary()));
        lines.add("</details>");

        return String.join("\n", lines) + "\n";
    }

    private static String formatMod(ClassModification mod) {
        String dropped = mod.droppedAnnotations().isEmpty()
                ? ""
                : ", dropped: " + String.join("/", mod.droppedAnnotations());
        return "`" + mod.className() + "` (" + mod.changeType() + dropped + ")";
    }

    private static String formatFindingLine(String prefix, RuleFinding f) {
        String loc = f.lineNumber() != null ? f.filePath() + ":" + f.lineNumber() : f.filePath() + ":n/a";
        String msg = f.message().replaceAll("\\s+", " ").trim();
        if (!msg.endsWith(".")) {
            msg += ".";
        }
        return String.format("%s **[%s | %s]** `%s` — %s *Fix: %s*",
                prefix, f.ruleId(), f.severity(), loc, msg, suggestFix(f));
    }

    private static String suggestFix(RuleFinding f) {
        String rule = f.ruleId() != null ? f.ruleId().toUpperCase(Locale.ROOT) : "";
        String msg = f.message() != null ? f.message().toLowerCase(Locale.ROOT) : "";
        if ("AT004".equals(rule) || msg.contains("securityconfig") || msg.contains("permitall") || msg.contains("csrf")) {
            return "Restore CSRF protection and require authentication on endpoints.";
        }
        if ("AT003".equals(rule)) {
            return "Add @PreAuthorize or equivalent auth guard matching sibling endpoints.";
        }
        if ("AT001".equals(rule) && msg.contains("@transactional")) {
            return "Restore @Transactional on the service method to preserve atomicity.";
        }
        if ("AT001".equals(rule)) {
            return "Restore the removed security or validation annotation.";
        }
        if ("AT002".equals(rule) || f.category() == RiskCategory.DROPPED_ERROR_BOUNDARY) {
            return "Restore Objects.requireNonNull() or defensive null/error checks.";
        }
        if ("AT005".equals(rule) || f.category() == RiskCategory.UNREQUESTED_SCOPE_CREEP) {
            return "Revert unrelated config/infra edits or move them into a scoped PR.";
        }
        return "Resolve architectural integrity regression before merging.";
    }

    private static String buildTraceUrl(Tier1AuditReport report) {
        String server = System.getenv("GITHUB_SERVER_URL");
        String repo = System.getenv("GITHUB_REPOSITORY");
        String runId = System.getenv("GITHUB_RUN_ID");
        if (server != null && !server.isBlank()
                && repo != null && !repo.isBlank()
                && runId != null && !runId.isBlank()) {
            return server.replaceAll("/+$", "") + "/" + repo + "/actions/runs/" + runId;
        }
        return "https://github.com/features/security";
    }

    private static int countBySeverity(List<RuleFinding> findings, RiskSeverity severity) {
        return (int) findings.stream().filter(f -> f.severity() == severity).count();
    }

    private static int severityRank(RiskSeverity severity) {
        if (severity == RiskSeverity.CRITICAL) return 0;
        if (severity == RiskSeverity.WARNING) return 1;
        return 2;
    }
}
