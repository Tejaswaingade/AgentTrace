package com.agenttrace.cli;

import com.agenttrace.cli.format.MarkdownReportFormatter;
import com.agenttrace.core.model.ChangeType;
import com.agenttrace.core.model.ClassModification;
import com.agenttrace.core.model.RiskCategory;
import com.agenttrace.core.model.RiskSeverity;
import com.agenttrace.core.model.RuleFinding;
import com.agenttrace.core.model.Tier1AuditReport;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MarkdownReportFormatterTest {

    private final MarkdownReportFormatter formatter = new MarkdownReportFormatter();

    @Test
    void snapshotCleanCliMarkdownCommentUnder25Lines() {
        Tier1AuditReport report = new Tier1AuditReport(
                "main",
                "HEAD",
                0,
                List.of(new ClassModification("OrderService", "com.acme", "src/OrderService.java",
                        ChangeType.MODIFIED, List.of(), List.of(), 0)),
                List.of(),
                "0 Tier-1 regressions across 1 modified Java class."
        );

        String md = formatter.format(report);
        assertThat(md).startsWith(MarkdownReportFormatter.COMMENT_MARKER);
        assertThat(md).contains("🟢 **PASS**");
        assertThat(md).contains("**Severity:** Critical: 0 | Warning: 0 | Info: 0");
        assertThat(md).contains("<details>");
        assertThat(md.split("\n", -1).length - 1).isLessThan(25);
    }

    @Test
    void failingCliMarkdownCommentShowsTop3AndHiddenCountUnder25Lines() {
        List<RuleFinding> findings = List.of(
                new RuleFinding("AT001", RiskSeverity.CRITICAL, RiskCategory.ARCHITECTURAL_VIOLATION,
                        "src/OrderController.java", 44, "Stripped @PreAuthorize", ""),
                new RuleFinding("AT003", RiskSeverity.CRITICAL, RiskCategory.ARCHITECTURAL_VIOLATION,
                        "src/AdminController.java", 88, "New endpoint without auth guard", ""),
                new RuleFinding("AT002", RiskSeverity.WARNING, RiskCategory.DROPPED_ERROR_BOUNDARY,
                        "src/OrderService.java", 23, "Deleted Objects.requireNonNull", ""),
                new RuleFinding("AT005", RiskSeverity.WARNING, RiskCategory.UNREQUESTED_SCOPE_CREEP,
                        "src/main/resources/application.yml", 7, "Pool size increased", ""),
                new RuleFinding("AT002", RiskSeverity.INFO, RiskCategory.DROPPED_ERROR_BOUNDARY,
                        "src/Helper.java", 12, "Empty catch block", "")
        );
        Tier1AuditReport report = new Tier1AuditReport(
                "main",
                "feat/x",
                5,
                List.of(),
                findings,
                "5 findings flagged."
        );

        String md = formatter.format(report);
        assertThat(md).contains("🔴 **FAIL**");
        assertThat(md).contains("**Severity:** Critical: 2 | Warning: 2 | Info: 1");
        assertThat(md).contains("*+2 hidden finding(s) omitted (expanded in details below).*");
        assertThat(md).contains("**Full Trace:**");
        assertThat(md).contains("<details>");
        assertThat(md.split("\n", -1).length - 1).isLessThan(25);
    }
}
