package com.agenttrace.config;

import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.entity.ChangeType;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import com.agenttrace.repository.AuditRecordRepository;
import com.agenttrace.repository.AuditRiskFindingRepository;
import com.agenttrace.repository.ClassModificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Seeds realistic Pull Request audits into the database on application startup
 * if the database has 0 records or missing AST telemetry child records.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "agenttrace.demo.enabled", havingValue = "true")
@RequiredArgsConstructor
public class DatabaseSeeder implements CommandLineRunner {

    private final AuditRecordRepository auditRecordRepository;
    private final ClassModificationRepository classModificationRepository;
    private final AuditRiskFindingRepository auditRiskFindingRepository;

    @Override
    @Transactional
    public void run(String... args) {
        long recordCount = auditRecordRepository.count();
        long modCount = classModificationRepository.count();
        
        if (recordCount == 0 || modCount == 0) {
            log.info("AgentTrace database is empty or missing AST details (records: {}, mods: {}). Seeding enterprise PR audits & AST telemetry...", recordCount, modCount);
            cleanAndSeedDemoData();
            log.info("Database seeding completed successfully. {} audit records present.", auditRecordRepository.count());
        } else {
            log.info("AgentTrace database already contains {} audit records and {} AST modifications. Skipping seed.", recordCount, modCount);
        }
    }

    @Transactional
    public void cleanAndSeedDemoData() {
        auditRiskFindingRepository.deleteAll();
        classModificationRepository.deleteAll();
        auditRecordRepository.deleteAll();
        seedDemoData();
    }

    @Transactional
    public void seedDemoData() {
        Instant now = Instant.now();

        // 1. PR #104 - Clean Approved PR (Score: 94%) on primary repo Tejaswaingade/AgentTrace
        AuditRecord pr104 = AuditRecord.builder()
                .repositoryName("Tejaswaingade/AgentTrace")
                .pullRequestNumber(104)
                .prTitle("feat(orders): add idempotent refund workflow and payment sync")
                .prDescription("Implements idempotent refunding with strict database transactions, auditing, and fallback handling.")
                .commitSha("4b825dc642cb6eb9a060e54bf8d69288fbee4904")
                .intentMatchScore(94)
                .auditSummary("• Stated intent aligns perfectly with modified code.\n• Blast radius strictly confined to OrderService and RefundProcessor.\n• Transaction boundaries (@Transactional) and defensive validations preserved.\n• Recommendation: APPROVED.")
                .flaggedRisksCount(0)
                .status(AuditStatus.COMPLETED)
                .createdAt(now.minus(14, ChronoUnit.MINUTES))
                .updatedAt(now.minus(13, ChronoUnit.MINUTES))
                .build();
        pr104 = auditRecordRepository.save(pr104);

        ClassModificationRecord mod1 = ClassModificationRecord.builder()
                .auditRecord(pr104)
                .className("RefundProcessor")
                .packageName("com.agenttrace.order")
                .filePath("src/main/java/com/agenttrace/order/RefundProcessor.java")
                .changeType(ChangeType.ADDED)
                .modifiedMethods(List.of("public RefundResult executeRefund(UUID orderId, BigDecimal amount)"))
                .droppedAnnotations(List.of())
                .droppedNullChecksCount(0)
                .createdAt(now.minus(14, ChronoUnit.MINUTES))
                .build();

        ClassModificationRecord mod2 = ClassModificationRecord.builder()
                .auditRecord(pr104)
                .className("OrderService")
                .packageName("com.agenttrace.order")
                .filePath("src/main/java/com/agenttrace/order/OrderService.java")
                .changeType(ChangeType.MODIFIED)
                .modifiedMethods(List.of("public void requestRefund(UUID orderId)"))
                .droppedAnnotations(List.of())
                .droppedNullChecksCount(0)
                .createdAt(now.minus(14, ChronoUnit.MINUTES))
                .build();
        classModificationRepository.saveAll(List.of(mod1, mod2));

        // 2. PR #103 - Scope Creep & Dropped Security Check (Score: 68%)
        AuditRecord pr103 = AuditRecord.builder()
                .repositoryName("Tejaswaingade/AgentTrace")
                .pullRequestNumber(103)
                .prTitle("refactor(auth): simplify user token session boundaries")
                .prDescription("Quick refactoring to streamline token sessions.")
                .commitSha("8d92b23456789abcdef0123456789abcdef01235")
                .intentMatchScore(68)
                .auditSummary("• Minor scope creep: altered authorization logic outside stated token boundary.\n• Removed defensive null check on principal identity.\n• Stripped @PreAuthorize on SessionManager.invalidate().\n• Recommendation: ACTION REQUIRED (Review Recommended).")
                .flaggedRisksCount(2)
                .status(AuditStatus.COMPLETED)
                .createdAt(now.minus(48, ChronoUnit.MINUTES))
                .updatedAt(now.minus(47, ChronoUnit.MINUTES))
                .build();
        pr103 = auditRecordRepository.save(pr103);

        ClassModificationRecord mod3 = ClassModificationRecord.builder()
                .auditRecord(pr103)
                .className("SessionManager")
                .packageName("com.agenttrace.auth")
                .filePath("src/main/java/com/agenttrace/auth/SessionManager.java")
                .changeType(ChangeType.MODIFIED)
                .modifiedMethods(List.of("public void invalidateSession(String sessionId)"))
                .droppedAnnotations(List.of("@PreAuthorize(\"hasRole('ADMIN')\")"))
                .droppedNullChecksCount(1)
                .createdAt(now.minus(48, ChronoUnit.MINUTES))
                .build();
        classModificationRepository.save(mod3);

        AuditRiskFinding rf1 = AuditRiskFinding.builder()
                .auditRecord(pr103)
                .severity(RiskSeverity.WARNING)
                .category(RiskCategory.ARCHITECTURAL_VIOLATION)
                .filePath("src/main/java/com/agenttrace/auth/SessionManager.java")
                .lineNumber(52)
                .description("Stripped '@PreAuthorize' role check on invalidateSession()")
                .codeSnippet("- @PreAuthorize(\"hasRole('ADMIN')\")\n  public void invalidateSession(String sessionId)")
                .createdAt(now.minus(48, ChronoUnit.MINUTES))
                .build();

        AuditRiskFinding rf2 = AuditRiskFinding.builder()
                .auditRecord(pr103)
                .severity(RiskSeverity.WARNING)
                .category(RiskCategory.DROPPED_ERROR_BOUNDARY)
                .filePath("src/main/java/com/agenttrace/auth/SessionManager.java")
                .lineNumber(60)
                .description("Removed defensive null-check on principal token")
                .codeSnippet("- if (sessionId == null) throw new IllegalArgumentException(\"Session ID cannot be null\");")
                .createdAt(now.minus(48, ChronoUnit.MINUTES))
                .build();
        auditRiskFindingRepository.saveAll(List.of(rf1, rf2));

        // 3. PR #77 - Critical Security Regression / TLS Bypass (Score: 42%)
        AuditRecord pr77 = AuditRecord.builder()
                .repositoryName("fintech-gateway/payment-processor")
                .pullRequestNumber(77)
                .prTitle("fix(security): bypass TLS certificate check in dev environment")
                .prDescription("Disables SSL verification so developers can test against self-signed certs locally.")
                .commitSha("7c92b23456789abcdef0123456789abcdef01234")
                .intentMatchScore(42)
                .auditSummary("• CRITICAL REGRESSION: Production security boundary disabled.\n• Removed TrustManager verification on HttpClientConfig.\n• Stripped @Secured annotations on internal webhook dispatch.\n• Recommendation: BLOCKED (Critical security violations flagged).")
                .flaggedRisksCount(3)
                .status(AuditStatus.COMPLETED)
                .createdAt(now.minus(125, ChronoUnit.MINUTES))
                .updatedAt(now.minus(124, ChronoUnit.MINUTES))
                .build();
        pr77 = auditRecordRepository.save(pr77);

        ClassModificationRecord mod4 = ClassModificationRecord.builder()
                .auditRecord(pr77)
                .className("HttpClientConfig")
                .packageName("com.fintech.config")
                .filePath("src/main/java/com/fintech/config/HttpClientConfig.java")
                .changeType(ChangeType.MODIFIED)
                .modifiedMethods(List.of("public OkHttpClient buildClient()"))
                .droppedAnnotations(List.of("@Secured"))
                .droppedNullChecksCount(2)
                .createdAt(now.minus(125, ChronoUnit.MINUTES))
                .build();

        ClassModificationRecord mod5 = ClassModificationRecord.builder()
                .auditRecord(pr77)
                .className("SecurityConfig")
                .packageName("com.fintech.security")
                .filePath("src/main/java/com/fintech/security/SecurityConfig.java")
                .changeType(ChangeType.MODIFIED)
                .modifiedMethods(List.of("public SecurityFilterChain filterChain(HttpSecurity http)"))
                .droppedAnnotations(List.of())
                .droppedNullChecksCount(1)
                .createdAt(now.minus(125, ChronoUnit.MINUTES))
                .build();
        classModificationRepository.saveAll(List.of(mod4, mod5));

        AuditRiskFinding rf3 = AuditRiskFinding.builder()
                .auditRecord(pr77)
                .severity(RiskSeverity.CRITICAL)
                .category(RiskCategory.ARCHITECTURAL_VIOLATION)
                .filePath("src/main/java/com/fintech/config/HttpClientConfig.java")
                .lineNumber(41)
                .description("Disabled SSL/TLS verification allowing arbitrary MITM traffic in production build")
                .codeSnippet("+ sslContext.init(null, trustAllCerts, new SecureRandom());")
                .createdAt(now.minus(125, ChronoUnit.MINUTES))
                .build();

        AuditRiskFinding rf4 = AuditRiskFinding.builder()
                .auditRecord(pr77)
                .severity(RiskSeverity.CRITICAL)
                .category(RiskCategory.UNREQUESTED_SCOPE_CREEP)
                .filePath("src/main/java/com/fintech/security/SecurityConfig.java")
                .lineNumber(88)
                .description("Modified SecurityConfig disabling CSRF and authorization checks outside ticket intent")
                .codeSnippet("+ http.csrf(csrf -> csrf.disable());")
                .createdAt(now.minus(125, ChronoUnit.MINUTES))
                .build();

        AuditRiskFinding rf5 = AuditRiskFinding.builder()
                .auditRecord(pr77)
                .severity(RiskSeverity.WARNING)
                .category(RiskCategory.DROPPED_ERROR_BOUNDARY)
                .filePath("src/main/java/com/fintech/config/HttpClientConfig.java")
                .lineNumber(95)
                .description("Removed 2 defensive null-checks in connection pool configuration")
                .codeSnippet("- Objects.requireNonNull(certificateChain);")
                .createdAt(now.minus(125, ChronoUnit.MINUTES))
                .build();
        auditRiskFindingRepository.saveAll(List.of(rf3, rf4, rf5));

        // 4. PR #155 - High Precision Telemetry / Approved PR (Score: 97%)
        AuditRecord pr155 = AuditRecord.builder()
                .repositoryName("fintech-gateway/payment-processor")
                .pullRequestNumber(155)
                .prTitle("feat(telemetry): add OpenTelemetry tracing to AST blast-radius visitor")
                .prDescription("Instruments AST parser with OpenTelemetry spans and trace context propagation.")
                .commitSha("2a55f89901abcdef1234567890abcdef12345678")
                .intentMatchScore(97)
                .auditSummary("• Zero scope creep detected across 3 modified packages.\n• Observability counters match engineering specifications.\n• Security annotations and transactional boundaries unaltered.\n• Recommendation: APPROVED.")
                .flaggedRisksCount(0)
                .status(AuditStatus.COMPLETED)
                .createdAt(now.minus(6, ChronoUnit.MINUTES))
                .updatedAt(now.minus(5, ChronoUnit.MINUTES))
                .build();
        pr155 = auditRecordRepository.save(pr155);

        ClassModificationRecord mod6 = ClassModificationRecord.builder()
                .auditRecord(pr155)
                .className("AstVisitorTracer")
                .packageName("com.fintech.telemetry")
                .filePath("src/main/java/com/fintech/telemetry/AstVisitorTracer.java")
                .changeType(ChangeType.ADDED)
                .modifiedMethods(List.of("public Span startAstSpan(String className)"))
                .droppedAnnotations(List.of())
                .droppedNullChecksCount(0)
                .createdAt(now.minus(6, ChronoUnit.MINUTES))
                .build();
        classModificationRepository.save(mod6);
    }
}
