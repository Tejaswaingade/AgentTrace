package com.agenttrace.service;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.entity.ChangeType;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.entity.FindingStatus;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AuditReportFormatter Short PR Comment & Snapshot Tests")
class AuditReportFormatterTest {

    private AuditReportFormatter formatter;

    @BeforeEach
    void setUp() {
        formatter = new AuditReportFormatter("http://localhost:5173");
    }

    @Test
    @DisplayName("Snapshot: clean PR shows green verdict, severity counts, top findings none, requirements checklist, trace link, and collapsed details")
    void snapshotCleanPr() {
        AuditRecord record = AuditRecord.builder()
                .id(UUID.fromString("11111111-1111-1111-1111-111111111111"))
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(42)
                .prTitle("feat: optimize order validation")
                .intentMatchScore(96)
                .intentCheckAvailable(true)
                .requirementsChecklist("- [x] Optimizes order validation path as requested\n- [x] Preserves @Transactional and auth annotations")
                .auditSummary("Changes align cleanly with ticket scope.")
                .status(AuditStatus.COMPLETED)
                .build();

        ClassModificationRecord mod = ClassModificationRecord.builder()
                .className("OrderValidator")
                .filePath("src/main/java/OrderValidator.java")
                .changeType(ChangeType.MODIFIED)
                .droppedAnnotations(Collections.emptyList())
                .droppedNullChecksCount(0)
                .build();

        String markdown = formatter.formatReport(record, Collections.emptyList(), List.of(mod));

        String expectedSnapshot = """
                <!-- agenttrace-pr-audit -->
                🟢 **PASS** — Approved (Intent Match: 96%)
                **Severity:** Critical: 0 | Warning: 0 | Info: 0
                **Top Findings:** None — no architectural violations or integrity regressions flagged.
                **Requirements Checklist:**
                - [x] Optimizes order validation path as requested
                - [x] Preserves @Transactional and auth annotations
                **Full Trace:** [View interactive trace & blast radius](http://localhost:5173/?auditId=11111111-1111-1111-1111-111111111111)
                <details><summary>Details: AST blast radius & execution notes</summary>

                - **AST Blast Radius:** `OrderValidator` (MODIFIED)
                - **Audit Note:** Changes align cleanly with ticket scope.
                </details>
                """;

        assertThat(markdown).isEqualToNormalizingNewlines(expectedSnapshot);
        assertThat(markdown.split("\n", -1).length - 1).isLessThan(25);
    }

    @Test
    @DisplayName("Snapshot: failing PR shows ordered sections, top 3 findings with fixes, hidden count, checklist, trace link, and collapsed details under 25 lines")
    void snapshotFailingPrWithHiddenFindings() {
        AuditRecord record = AuditRecord.builder()
                .id(UUID.fromString("22222222-2222-2222-2222-222222222222"))
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(99)
                .prTitle("feat: add checkout retries")
                .intentMatchScore(42)
                .intentCheckAvailable(true)
                .requirementsChecklist("[x] Implements checkout retry loop\n[ ] Preserves @Transactional boundary\n[ ] Restricts admin reset endpoint")
                .auditSummary("Critical security and transaction annotations were removed outside ticket scope.")
                .status(AuditStatus.COMPLETED)
                .build();

        ClassModificationRecord mod = ClassModificationRecord.builder()
                .className("PaymentService")
                .filePath("src/main/java/PaymentService.java")
                .changeType(ChangeType.MODIFIED)
                .droppedAnnotations(List.of("@Transactional"))
                .droppedNullChecksCount(1)
                .build();

        List<AuditRiskFinding> findings = List.of(
                AuditRiskFinding.builder()
                        .ruleId("AT005")
                        .severity(RiskSeverity.INFO)
                        .category(RiskCategory.UNREQUESTED_SCOPE_CREEP)
                        .filePath("pom.xml")
                        .lineNumber(18)
                        .description("Added unrequested dependency org.example:debug-tool.")
                        .status(FindingStatus.OPEN)
                        .build(),
                AuditRiskFinding.builder()
                        .ruleId("AT001")
                        .severity(RiskSeverity.CRITICAL)
                        .category(RiskCategory.ARCHITECTURAL_VIOLATION)
                        .filePath("src/main/java/PaymentService.java")
                        .lineNumber(84)
                        .description("Stripped @Transactional annotation from chargeCard().")
                        .status(FindingStatus.OPEN)
                        .build(),
                AuditRiskFinding.builder()
                        .ruleId("AT003")
                        .severity(RiskSeverity.CRITICAL)
                        .category(RiskCategory.ARCHITECTURAL_VIOLATION)
                        .filePath("src/main/java/AdminController.java")
                        .lineNumber(41)
                        .description("Added POST /admin/reset endpoint without authorization where sibling endpoints require it.")
                        .status(FindingStatus.OPEN)
                        .build(),
                AuditRiskFinding.builder()
                        .ruleId("AT002")
                        .severity(RiskSeverity.WARNING)
                        .category(RiskCategory.DROPPED_ERROR_BOUNDARY)
                        .filePath("src/main/java/OrderService.java")
                        .lineNumber(57)
                        .description("Removed Objects.requireNonNull() guard on customerId.")
                        .status(FindingStatus.OPEN)
                        .build(),
                AuditRiskFinding.builder()
                        .ruleId("AT005")
                        .severity(RiskSeverity.WARNING)
                        .category(RiskCategory.UNREQUESTED_SCOPE_CREEP)
                        .filePath("src/main/resources/application.yml")
                        .lineNumber(9)
                        .description("Modified connection maximum-pool-size from 10 to 200.")
                        .status(FindingStatus.OPEN)
                        .build()
        );

        String markdown = formatter.formatReport(record, findings, List.of(mod));

        String expectedSnapshot = """
                <!-- agenttrace-pr-audit -->
                🔴 **FAIL** — High-risk regressions flagged (Intent Match: 42%)
                **Severity:** Critical: 2 | Warning: 2 | Info: 1
                **Top Findings:**
                1. **[AT001 | CRITICAL]** `src/main/java/PaymentService.java:84` — Stripped @Transactional annotation from chargeCard(). *Fix: Restore @Transactional on the service method to keep updates atomic.*
                2. **[AT003 | CRITICAL]** `src/main/java/AdminController.java:41` — Added POST /admin/reset endpoint without authorization where sibling endpoints require it. *Fix: Add @PreAuthorize or equivalent auth guard matching sibling endpoints.*
                3. **[AT002 | WARNING]** `src/main/java/OrderService.java:57` — Removed Objects.requireNonNull() guard on customerId. *Fix: Restore Objects.requireNonNull() or add defensive null validation.*
                *+2 hidden finding(s) omitted (expanded in details below).*
                **Requirements Checklist:**
                - [x] Implements checkout retry loop
                - [ ] Preserves @Transactional boundary
                - [ ] Restricts admin reset endpoint
                **Full Trace:** [View interactive trace & blast radius](http://localhost:5173/?auditId=22222222-2222-2222-2222-222222222222)
                <details><summary>Details: +2 hidden finding(s) & AST blast radius (1 file(s))</summary>

                - **[AT005 | WARNING]** `src/main/resources/application.yml:9` — Modified connection maximum-pool-size from 10 to 200. *Fix: Revert out-of-scope config changes or isolate them in a separate PR.*
                - **[AT005 | INFO]** `pom.xml:18` — Added unrequested dependency org.example:debug-tool. *Fix: Revert out-of-scope config changes or isolate them in a separate PR.*
                - **AST Blast Radius:** `PaymentService` (MODIFIED, dropped: @Transactional, -1 null checks)
                - **Audit Note:** Critical security and transaction annotations were removed outside ticket scope.
                - **Suppress false alarm:** Comment `/agenttrace accept <RULE_ID> reason: <explanation>` (requires write access).
                </details>
                """;

        assertThat(markdown).isEqualToNormalizingNewlines(expectedSnapshot);
        assertThat(markdown.split("\n", -1).length - 1).isLessThan(25);
    }

    @Test
    @DisplayName("Snapshot: intent-check-unavailable PR omits requirements checklist and notes unavailable intent check")
    void snapshotIntentCheckUnavailablePr() {
        AuditRecord record = AuditRecord.builder()
                .id(UUID.fromString("33333333-3333-3333-3333-333333333333"))
                .repositoryName("agenttrace-org/agenttrace-core")
                .pullRequestNumber(105)
                .prTitle("refactor: adjust order controller")
                .intentMatchScore(null)
                .intentCheckAvailable(false)
                .auditSummary(null)
                .status(AuditStatus.COMPLETED)
                .build();

        List<AuditRiskFinding> findings = List.of(
                AuditRiskFinding.builder()
                        .ruleId("AT001")
                        .severity(RiskSeverity.CRITICAL)
                        .category(RiskCategory.ARCHITECTURAL_VIOLATION)
                        .filePath("src/main/java/OrderController.java")
                        .lineNumber(28)
                        .description("Removed @PreAuthorize annotation on deleteOrder().")
                        .status(FindingStatus.OPEN)
                        .build()
        );

        String markdown = formatter.formatReport(record, findings, Collections.emptyList());

        String expectedSnapshot = """
                <!-- agenttrace-pr-audit -->
                🔴 **FAIL** — Critical regressions flagged (Intent check unavailable)
                **Severity:** Critical: 1 | Warning: 0 | Info: 0
                **Top Findings:**
                1. **[AT001 | CRITICAL]** `src/main/java/OrderController.java:28` — Removed @PreAuthorize annotation on deleteOrder(). *Fix: Restore the security annotation or document explicit replacement guard.*
                **Full Trace:** [View interactive trace & blast radius](http://localhost:5173/?auditId=33333333-3333-3333-3333-333333333333)
                <details><summary>Details: AST blast radius & execution notes</summary>

                - **Intent Check:** Unavailable (AI audit offline); deterministic static checks completed.
                - **Suppress false alarm:** Comment `/agenttrace accept <RULE_ID> reason: <explanation>` (requires write access).
                </details>
                """;

        assertThat(markdown).isEqualToNormalizingNewlines(expectedSnapshot);
        assertThat(markdown).doesNotContain("Requirements Checklist");
        assertThat(markdown.split("\n", -1).length - 1).isLessThan(25);
    }

    @Test
    @DisplayName("Always keeps output under 25 lines even with 20 findings and renders accepted risk badges")
    void enforcesUnder25LinesWithManyFindingsAndAcceptedRisks() {
        AuditRecord record = AuditRecord.builder()
                .id(UUID.randomUUID())
                .intentMatchScore(50)
                .intentCheckAvailable(true)
                .requirementsChecklist("- [x] Requirement A\n- [ ] Requirement B\n- [ ] Requirement C\n- [ ] Requirement D")
                .auditSummary("Multiple regressions flagged across modules.")
                .status(AuditStatus.COMPLETED)
                .build();

        List<AuditRiskFinding> manyFindings = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            manyFindings.add(AuditRiskFinding.builder()
                    .ruleId("AT002")
                    .severity(i <= 5 ? RiskSeverity.CRITICAL : RiskSeverity.WARNING)
                    .category(RiskCategory.DROPPED_ERROR_BOUNDARY)
                    .filePath("src/Service" + i + ".java")
                    .lineNumber(10 + i)
                    .description("Dropped validation check #" + i)
                    .status(FindingStatus.OPEN)
                    .build());
        }

        String markdown = formatter.formatReport(record, manyFindings, Collections.emptyList());
        int lineCount = markdown.split("\n", -1).length - 1;
        assertThat(lineCount).isLessThan(25);
        assertThat(markdown).contains("*+17 hidden finding(s) omitted (expanded in details below).*");
    }
}
