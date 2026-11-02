package com.agenttrace.service;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.entity.ChangeType;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AuditReportFormatter Markdown Generation Tests")
class AuditReportFormatterTest {

    private AuditReportFormatter formatter;

    @BeforeEach
    void setUp() {
        formatter = new AuditReportFormatter();
    }

    @Test
    @DisplayName("Should generate Markdown report with Green 🟢 badge when score >= 80 and no critical risks")
    void shouldFormatGreenApprovedReportWhenScoreIsHighAndNoCriticalRisks() {
        AuditRecord record = AuditRecord.builder()
                .id(UUID.randomUUID())
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(42)
                .prTitle("feat: optimize order validation")
                .intentMatchScore(94)
                .auditSummary("• Scope strictly aligns with ticket.\n• Low blast radius.\n• Architecture intact.")
                .status(AuditStatus.COMPLETED)
                .build();

        ClassModificationRecord mod = ClassModificationRecord.builder()
                .className("OrderService")
                .filePath("src/main/java/OrderService.java")
                .changeType(ChangeType.MODIFIED)
                .droppedAnnotations(Collections.emptyList())
                .droppedNullChecksCount(0)
                .build();

        AuditRiskFinding finding = AuditRiskFinding.builder()
                .severity(RiskSeverity.INFO)
                .category(RiskCategory.DROPPED_ERROR_BOUNDARY)
                .filePath("src/main/java/OrderService.java")
                .lineNumber(55)
                .description("Consider adding assert check")
                .build();

        String markdown = formatter.formatReport(record, List.of(finding), List.of(mod));

        // Hidden marker tag
        assertThat(markdown).startsWith(AuditReportFormatter.MARKER);
        // Green badge & Approved status
        assertThat(markdown).contains("**Intent Match Score:** `[94%]` 🟢");
        assertThat(markdown).contains("**Status:** Approved");
        // Executive summary
        assertThat(markdown).contains("### 📋 Executive Summary");
        assertThat(markdown).contains("- Scope strictly aligns with ticket.");
        assertThat(markdown).contains("- Low blast radius.");
        // Blast radius table
        assertThat(markdown).contains("### 💥 Blast Radius (AST Structural Changes)");
        assertThat(markdown).contains("| `OrderService` | MODIFIED | None | 0 checks removed |");
        // Flagged risks
        assertThat(markdown).contains("### ⚠️ Flagged Integrity Risks (1)");
        assertThat(markdown).contains("- **[INFO]** `src/main/java/OrderService.java:55` - Consider adding assert check");
        // Footer
        assertThat(markdown).contains("*Generated automatically by AgentTrace AI Integrity Gate.*");
    }

    @Test
    @DisplayName("Should generate Markdown report with Yellow 🟡 badge when score is between 60 and 79 without critical risks")
    void shouldFormatYellowReportWhenScoreIsModerate() {
        AuditRecord record = AuditRecord.builder()
                .id(UUID.randomUUID())
                .intentMatchScore(72)
                .auditSummary("• Moderate scope deviation.\n• Null validations removed.")
                .status(AuditStatus.COMPLETED)
                .build();

        AuditRiskFinding warningFinding = AuditRiskFinding.builder()
                .severity(RiskSeverity.WARNING)
                .category(RiskCategory.DROPPED_ERROR_BOUNDARY)
                .filePath("src/main/java/UserService.java")
                .lineNumber(30)
                .description("Removed defensive null check")
                .codeSnippet("if (user == null)")
                .build();

        String markdown = formatter.formatReport(record, List.of(warningFinding), Collections.emptyList());

        assertThat(markdown).contains("**Intent Match Score:** `[72%]` 🟡");
        assertThat(markdown).contains("**Status:** Action Required (Review Recommended)");
        assertThat(markdown).contains("| None | - | None | 0 checks removed |");
        assertThat(markdown).contains("- **[WARNING]** `src/main/java/UserService.java:30` - Removed defensive null check (Snippet: `if (user == null)`)");
    }

    @Test
    @DisplayName("Should generate Markdown report with Red 🔴 badge when critical risk exists even if score is high")
    void shouldFormatRedReportWhenCriticalRiskExists() {
        AuditRecord record = AuditRecord.builder()
                .id(UUID.randomUUID())
                .intentMatchScore(85)
                .auditSummary("• Critical security violation detected.")
                .status(AuditStatus.COMPLETED)
                .build();

        ClassModificationRecord mod = ClassModificationRecord.builder()
                .className("PaymentGateway")
                .changeType(ChangeType.MODIFIED)
                .droppedAnnotations(List.of("@Transactional", "@PreAuthorize"))
                .droppedNullChecksCount(2)
                .build();

        AuditRiskFinding criticalFinding = AuditRiskFinding.builder()
                .severity(RiskSeverity.CRITICAL)
                .category(RiskCategory.ARCHITECTURAL_VIOLATION)
                .filePath("src/main/java/PaymentGateway.java")
                .lineNumber(120)
                .description("Stripped @Transactional and @PreAuthorize annotations")
                .codeSnippet("- @Transactional")
                .build();

        String markdown = formatter.formatReport(record, List.of(criticalFinding), List.of(mod));

        assertThat(markdown).contains("**Intent Match Score:** `[85%]` 🔴");
        assertThat(markdown).contains("**Status:** Action Required (High Risk Regressions Flagged)");
        assertThat(markdown).contains("| `PaymentGateway` | MODIFIED | `@Transactional` ⚠️, `@PreAuthorize` ⚠️ | -2 checks removed |");
        assertThat(markdown).contains("### ⚠️ Flagged Integrity Risks (1)");
        assertThat(markdown).contains("- **[CRITICAL]** `src/main/java/PaymentGateway.java:120` - Stripped @Transactional and @PreAuthorize annotations");
    }

    @Test
    @DisplayName("Should gracefully format report when findings and modifications are empty or null")
    void shouldFormatCleanReportWhenListsAreEmpty() {
        AuditRecord record = AuditRecord.builder()
                .intentMatchScore(100)
                .auditSummary("• Completely clean PR.")
                .status(AuditStatus.COMPLETED)
                .build();

        String markdown = formatter.formatReport(record, null, null);

        assertThat(markdown).contains("**Intent Match Score:** `[100%]` 🟢");
        assertThat(markdown).contains("**Status:** Approved");
        assertThat(markdown).contains("| None | - | None | 0 checks removed |");
        assertThat(markdown).contains("### ⚠️ Flagged Integrity Risks (0)");
        assertThat(markdown).contains("- None. No architectural violations or integrity regressions flagged.");
    }
}

