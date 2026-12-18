package com.agenttrace.service;

import com.agenttrace.config.AgentTraceProperties;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.entity.FindingStatus;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Formats structured PR audit results into a concise, scannable GitHub Markdown comment (&lt; 25 lines)
 * with a deterministic HTML marker for idempotent comment updates.
 */
@Component
public class AuditReportFormatter {

    public static final String MARKER = "<!-- agenttrace-pr-audit -->";
    private static final int MAX_VISIBLE_FINDINGS = 3;
    private static final int MAX_VISIBLE_CHECKLIST = 3;
    private static final int MAX_TOTAL_LINES = 24;

    private final String dashboardBaseUrl;

    public AuditReportFormatter() {
        this("http://localhost:5173");
    }

    @Autowired
    public AuditReportFormatter(AgentTraceProperties properties) {
        this(properties != null ? properties.getDashboardUrl() : "http://localhost:5173");
    }

    public AuditReportFormatter(String dashboardBaseUrl) {
        String base = (dashboardBaseUrl == null || dashboardBaseUrl.isBlank())
                ? "http://localhost:5173"
                : dashboardBaseUrl.trim();
        this.dashboardBaseUrl = base.replaceAll("/+$", "");
    }

    /**
     * Formats an AuditRecord, its ClassModificationRecords, and its AuditRiskFindings
     * into a compact PR comment under 25 lines in deterministic section order.
     */
    public String formatReport(AuditRecord auditRecord,
                               List<AuditRiskFinding> findings,
                               List<ClassModificationRecord> classModifications) {
        List<AuditRiskFinding> allFindings = findings != null ? findings : List.of();
        List<ClassModificationRecord> mods = classModifications != null ? classModifications : List.of();

        List<AuditRiskFinding> sorted = allFindings.stream()
                .sorted(Comparator
                        .comparingInt((AuditRiskFinding f) -> f.getStatus() == FindingStatus.ACCEPTED ? 1 : 0)
                        .thenComparingInt(f -> severityRank(f.getSeverity())))
                .toList();

        int openCritical = countOpenBySeverity(sorted, RiskSeverity.CRITICAL);
        int openWarning = countOpenBySeverity(sorted, RiskSeverity.WARNING);
        int openInfo = countOpenBySeverity(sorted, RiskSeverity.INFO);
        int acceptedCount = (int) sorted.stream()
                .filter(f -> f.getStatus() == FindingStatus.ACCEPTED)
                .count();
        boolean allAccepted = !sorted.isEmpty() && acceptedCount == sorted.size();

        boolean intentCheckRan = didIntentCheckRun(auditRecord);
        int score = (auditRecord != null && auditRecord.getIntentMatchScore() != null)
                ? auditRecord.getIntentMatchScore()
                : 0;

        List<String> lines = new ArrayList<>();

        // 0. Deterministic marker for idempotent PR comment updates
        lines.add(MARKER);

        // 1. One-line verdict
        lines.add(buildVerdictLine(intentCheckRan, score, openCritical, openWarning, allAccepted, acceptedCount));

        // 2. Counts by severity
        String severityLine = String.format("**Severity:** Critical: %d | Warning: %d | Info: %d",
                openCritical, openWarning, openInfo);
        if (acceptedCount > 0) {
            severityLine += String.format(" (Accepted: %d)", acceptedCount);
        }
        lines.add(severityLine);

        // 3. Top 3 findings (file, line, one-sentence explanation, suggested fix) + hidden count
        List<AuditRiskFinding> topThree = sorted.stream().limit(MAX_VISIBLE_FINDINGS).toList();
        List<AuditRiskFinding> hiddenFindings = sorted.size() > MAX_VISIBLE_FINDINGS
                ? sorted.subList(MAX_VISIBLE_FINDINGS, sorted.size())
                : List.of();

        if (topThree.isEmpty()) {
            lines.add("**Top Findings:** None — no architectural violations or integrity regressions flagged.");
        } else {
            lines.add("**Top Findings:**");
            for (int i = 0; i < topThree.size(); i++) {
                lines.add(formatFindingLine((i + 1) + ".", topThree.get(i)));
            }
            if (!hiddenFindings.isEmpty()) {
                lines.add(String.format("*+%d hidden finding(s) omitted (expanded in details below).*",
                        hiddenFindings.size()));
            }
        }

        // 4. Requirements checklist (only if intent check ran)
        List<String> hiddenChecklist = List.of();
        if (intentCheckRan) {
            List<String> checklist = resolveChecklist(auditRecord, openCritical, openWarning);
            if (!checklist.isEmpty()) {
                lines.add("**Requirements Checklist:**");
                int visibleLimit = Math.min(MAX_VISIBLE_CHECKLIST, checklist.size());
                for (int i = 0; i < visibleLimit; i++) {
                    lines.add(checklist.get(i));
                }
                if (checklist.size() > visibleLimit) {
                    hiddenChecklist = checklist.subList(visibleLimit, checklist.size());
                }
            }
        }

        // 5. Link to full trace
        lines.add("**Full Trace:** [View interactive trace & blast radius](" + buildTraceUrl(auditRecord) + ")");

        // 6. Collapsed <details> block for longer detail, bounded strictly under 25 lines total
        lines.add(buildDetailsSummaryHeader(hiddenFindings.size(), mods.size()));
        lines.add("");

        int openCount = openCritical + openWarning + openInfo;
        int footerReserve = 1; // </details>
        int astReserve = mods.isEmpty() ? 0 : 1;
        int summaryTextReserve = hasCompactSummary(auditRecord) ? 1 : 0;
        int checklistReserve = hiddenChecklist.isEmpty() ? 0 : 1;
        int suppressHintReserve = openCount > 0 ? 1 : 0;
        int availableForHidden = Math.max(0, MAX_TOTAL_LINES - lines.size()
                - footerReserve - astReserve - summaryTextReserve - checklistReserve - suppressHintReserve);

        if (!hiddenFindings.isEmpty()) {
            int toShow = availableForHidden > 0 ? Math.min(hiddenFindings.size(), availableForHidden) : 0;
            boolean overflow = hiddenFindings.size() > toShow && toShow > 0;
            if (overflow) {
                toShow = Math.max(0, toShow - 1);
            }
            for (int i = 0; i < toShow; i++) {
                lines.add(formatFindingLine("-", hiddenFindings.get(i)));
            }
            int remaining = hiddenFindings.size() - toShow;
            if (remaining > 0) {
                lines.add(String.format("- *+%d additional hidden finding(s) available in the full trace.*", remaining));
            }
        }

        if (!hiddenChecklist.isEmpty()) {
            lines.add("- **Additional Checklist Items:** " + hiddenChecklist.stream()
                    .map(s -> s.replaceFirst("^-\\s*", ""))
                    .collect(Collectors.joining("; ")));
        }

        if (!mods.isEmpty()) {
            lines.add("- **AST Blast Radius:** " + formatCompactBlastRadius(mods));
        }

        if (hasCompactSummary(auditRecord)) {
            lines.add("- **Audit Note:** " + sanitizeInline(auditRecord.getAuditSummary(), 140));
        } else if (!intentCheckRan && mods.isEmpty() && hiddenFindings.isEmpty()) {
            lines.add("- **Intent Check:** Unavailable (AI audit offline); deterministic static checks completed.");
        }

        if (openCount > 0) {
            lines.add("- **Suppress false alarm:** Comment `/agenttrace accept <RULE_ID> reason: <explanation>` (requires write access).");
        }

        lines.add("</details>");

        return String.join("\n", lines) + "\n";
    }

    private String buildVerdictLine(boolean intentCheckRan,
                                    int score,
                                    int openCritical,
                                    int openWarning,
                                    boolean allAccepted,
                                    int acceptedCount) {
        if (allAccepted) {
            String suffix = intentCheckRan
                    ? String.format("%d accepted, Intent: %d%%", acceptedCount, score)
                    : String.format("%d accepted, Intent check unavailable", acceptedCount);
            return String.format("🟢 **PASS** — Approved (Risks Accepted) (%s)", suffix);
        }

        if (!intentCheckRan) {
            if (openCritical > 0) {
                return "🔴 **FAIL** — Critical regressions flagged (Intent check unavailable)";
            }
            if (openWarning > 0) {
                return "🟡 **REVIEW** — Warnings flagged (Intent check unavailable)";
            }
            return "🟢 **PASS** — No static regressions flagged (Intent check unavailable)";
        }

        if (score >= 80 && openCritical == 0) {
            return String.format("🟢 **PASS** — Approved (Intent Match: %d%%)", score);
        }
        if (score >= 60 && openCritical == 0) {
            return String.format("🟡 **REVIEW** — Action recommended (Intent Match: %d%%)", score);
        }
        return String.format("🔴 **FAIL** — High-risk regressions flagged (Intent Match: %d%%)", score);
    }

    private boolean didIntentCheckRun(AuditRecord record) {
        if (record == null || record.getIntentMatchScore() == null) {
            return false;
        }
        if (Boolean.FALSE.equals(record.getIntentCheckAvailable())) {
            return false;
        }
        String summary = record.getAuditSummary();
        if (summary != null) {
            String lower = summary.toLowerCase(Locale.ROOT);
            if (lower.contains("offline fallback activated") || lower.contains("intent check unavailable")) {
                return false;
            }
        }
        return true;
    }

    private String formatFindingLine(String prefix, AuditRiskFinding finding) {
        String loc = formatLocation(finding.getFilePath(), finding.getLineNumber());
        String sev = finding.getSeverity() != null ? finding.getSeverity().name() : "WARNING";
        String rulePart = (finding.getRuleId() != null && !finding.getRuleId().isBlank())
                ? finding.getRuleId() + " | "
                : "";

        String explanation = toSingleSentence(finding.getDescription(), 110);
        String fix = suggestFix(finding);

        if (finding.getStatus() == FindingStatus.ACCEPTED) {
            String approver = (finding.getAcceptedBy() != null && !finding.getAcceptedBy().isBlank())
                    ? "@" + finding.getAcceptedBy()
                    : "@maintainer";
            String reason = (finding.getAcceptanceReason() != null && !finding.getAcceptanceReason().isBlank())
                    ? sanitizeInline(finding.getAcceptanceReason(), 60)
                    : "Accepted";
            return String.format("%s **[ACCEPTED | %s%s]** `%s` — %s *(Approved by %s: %s)* *Fix: %s*",
                    prefix, rulePart, sev, loc, explanation, approver, reason, fix);
        }

        return String.format("%s **[%s%s]** `%s` — %s *Fix: %s*",
                prefix, rulePart, sev, loc, explanation, fix);
    }

    private String formatLocation(String filePath, Integer lineNumber) {
        String file = (filePath != null && !filePath.isBlank()) ? filePath.trim() : "PR Scope";
        return lineNumber != null ? file + ":" + lineNumber : file + ":n/a";
    }

    private String suggestFix(AuditRiskFinding finding) {
        if (finding.getStatus() == FindingStatus.ACCEPTED) {
            return "No action required (accepted risk).";
        }
        String rule = finding.getRuleId() != null ? finding.getRuleId().toUpperCase(Locale.ROOT) : "";
        String desc = finding.getDescription() != null ? finding.getDescription().toLowerCase(Locale.ROOT) : "";

        if ("AT004".equals(rule) || desc.contains("securityconfig") || desc.contains("permitall") || desc.contains("csrf")) {
            return "Restore CSRF protection and require authentication on restricted routes.";
        }
        if ("AT003".equals(rule) || desc.contains("sibling") || desc.contains("without authorization")) {
            return "Add @PreAuthorize or equivalent auth guard matching sibling endpoints.";
        }
        if (desc.contains("@transactional")) {
            return "Restore @Transactional on the service method to keep updates atomic.";
        }
        if ("AT001".equals(rule) || desc.contains("@preauthorize") || desc.contains("@secured") || desc.contains("@rolesallowed")) {
            return "Restore the security annotation or document explicit replacement guard.";
        }
        if ("AT002".equals(rule) || finding.getCategory() == RiskCategory.DROPPED_ERROR_BOUNDARY
                || desc.contains("requirenonnull") || desc.contains("null")) {
            return "Restore Objects.requireNonNull() or add defensive null validation.";
        }
        if (finding.getCategory() == RiskCategory.PHANTOM_API) {
            return "Replace unverified symbol with an existing API in project dependencies.";
        }
        if ("AT005".equals(rule) || finding.getCategory() == RiskCategory.UNREQUESTED_SCOPE_CREEP) {
            return "Revert out-of-scope config changes or isolate them in a separate PR.";
        }
        return "Restore the missing architectural guard before merging.";
    }

    private List<String> resolveChecklist(AuditRecord record, int openCritical, int openWarning) {
        List<String> items = new ArrayList<>();
        String rawChecklist = record.getRequirementsChecklist();
        if (rawChecklist != null && !rawChecklist.isBlank()) {
            for (String line : rawChecklist.split("\r?\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if (trimmed.startsWith("- [x]") || trimmed.startsWith("- [ ]")
                        || trimmed.startsWith("- [X]")) {
                    items.add(trimmed);
                } else if (trimmed.startsWith("[x]") || trimmed.startsWith("[ ]")
                        || trimmed.startsWith("[X]")) {
                    items.add("- " + trimmed);
                } else {
                    items.add((openCritical == 0 && openWarning == 0 ? "- [x] " : "- [ ] ") + trimmed);
                }
            }
            if (!items.isEmpty()) {
                return items;
            }
        }

        String summary = record.getAuditSummary();
        if (summary != null && !summary.isBlank()) {
            for (String line : summary.split("\r?\n")) {
                String cleaned = line.trim().replaceFirst("^[•\\-*]\\s*", "");
                if (!cleaned.isEmpty()) {
                    String lower = cleaned.toLowerCase(Locale.ROOT);
                    boolean failedCue = lower.contains("violat") || lower.contains("removed")
                            || lower.contains("stripped") || lower.contains("critical")
                            || lower.contains("scope creep") || lower.contains("missing")
                            || lower.contains("blocked");
                    items.add((failedCue ? "- [ ] " : "- [x] ") + sanitizeInline(cleaned, 90));
                }
            }
        }

        if (items.isEmpty()) {
            items.add((openCritical == 0 ? "- [x] " : "- [ ] ")
                    + "Ticket intent verified against PR diff");
        }
        return items;
    }

    private String buildTraceUrl(AuditRecord record) {
        if (record != null && record.getId() != null) {
            return dashboardBaseUrl + "/?auditId=" + record.getId();
        }
        if (record != null && record.getRepositoryName() != null && !record.getRepositoryName().isBlank()
                && record.getPullRequestNumber() != null) {
            return dashboardBaseUrl + "/?repo=" + record.getRepositoryName()
                    + "&pr=" + record.getPullRequestNumber();
        }
        return dashboardBaseUrl;
    }

    private String buildDetailsSummaryHeader(int hiddenCount, int modCount) {
        if (hiddenCount > 0 && modCount > 0) {
            return String.format("<details><summary>Details: +%d hidden finding(s) & AST blast radius (%d file(s))</summary>",
                    hiddenCount, modCount);
        }
        if (hiddenCount > 0) {
            return String.format("<details><summary>Details: +%d hidden finding(s) & summary</summary>", hiddenCount);
        }
        return "<details><summary>Details: AST blast radius & execution notes</summary>";
    }

    private String formatCompactBlastRadius(List<ClassModificationRecord> mods) {
        int limit = Math.min(3, mods.size());
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            ClassModificationRecord mod = mods.get(i);
            String name = (mod.getClassName() != null && !mod.getClassName().isBlank())
                    ? mod.getClassName()
                    : (mod.getFilePath() != null ? mod.getFilePath() : "Unknown");
            String change = mod.getChangeType() != null ? mod.getChangeType().name() : "MODIFIED";
            String dropped = (mod.getDroppedAnnotations() != null && !mod.getDroppedAnnotations().isEmpty())
                    ? ", dropped: " + String.join("/", mod.getDroppedAnnotations())
                    : "";
            String nulls = mod.getDroppedNullChecksCount() > 0
                    ? ", -" + mod.getDroppedNullChecksCount() + " null checks"
                    : "";
            parts.add("`" + name + "` (" + change + dropped + nulls + ")");
        }
        if (mods.size() > limit) {
            parts.add("+" + (mods.size() - limit) + " more");
        }
        return String.join("; ", parts);
    }

    private boolean hasCompactSummary(AuditRecord record) {
        return record != null && record.getAuditSummary() != null && !record.getAuditSummary().isBlank();
    }

    private int countOpenBySeverity(List<AuditRiskFinding> findings, RiskSeverity severity) {
        return (int) findings.stream()
                .filter(f -> f.getStatus() != FindingStatus.ACCEPTED)
                .filter(f -> f.getSeverity() == severity)
                .count();
    }

    private int severityRank(RiskSeverity severity) {
        if (severity == RiskSeverity.CRITICAL) return 0;
        if (severity == RiskSeverity.WARNING) return 1;
        return 2;
    }

    private String toSingleSentence(String text, int maxLen) {
        if (text == null || text.isBlank()) {
            return "Integrity risk flagged.";
        }
        String single = text.replaceAll("\\s+", " ").trim();
        int period = single.indexOf(". ");
        if (period > 0 && period < maxLen) {
            return single.substring(0, period + 1);
        }
        if (single.length() > maxLen) {
            single = single.substring(0, maxLen - 3).trim() + "...";
        }
        if (!single.endsWith(".") && !single.endsWith("!")) {
            single += ".";
        }
        return single;
    }

    private String sanitizeInline(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        String cleaned = text.replaceAll("\\r?\\n+", "; ").replaceAll("\\s+", " ").trim();
        if (cleaned.length() > maxLen) {
            return cleaned.substring(0, maxLen - 3).trim() + "...";
        }
        return cleaned;
    }
}
