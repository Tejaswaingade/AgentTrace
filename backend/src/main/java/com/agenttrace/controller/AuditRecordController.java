package com.agenttrace.controller;

import com.agenttrace.dto.AuditRecordDetailDto;
import com.agenttrace.dto.AuditRecordSummaryDto;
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
import com.agenttrace.config.DatabaseSeeder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST Controller exposing audit records and detailed blast-radius findings for dashboard consumption.
 */
@Slf4j
@RestController
@RequestMapping("/api/audits")
@RequiredArgsConstructor
public class AuditRecordController {

    private final AuditRecordRepository auditRecordRepository;
    private final ClassModificationRepository classModificationRepository;
    private final AuditRiskFindingRepository auditRiskFindingRepository;
    private final ObjectProvider<DatabaseSeeder> databaseSeederProvider;

    @Value("${agenttrace.demo.enabled:false}")
    private boolean demoEnabled;

    /**
     * Retrieve a paginated list of all PR audit records.
     *
     * @param pageable Pagination and sorting configuration (defaults to createdAt DESC)
     * @return Paginated list of AuditRecordSummaryDto
     */
    @GetMapping
    public ResponseEntity<Page<AuditRecordSummaryDto>> getAllAudits(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        log.debug("Fetching paginated audit records: page={}, size={}", pageable.getPageNumber(), pageable.getPageSize());
        Page<AuditRecordSummaryDto> page = auditRecordRepository.findAll(pageable)
                .map(AuditRecordSummaryDto::fromEntity);
        return ResponseEntity.ok(page);
    }

    /**
     * Retrieve complete audit details for a specific audit record ID, including
     * AST class modifications and flagged risk findings.
     *
     * @param id The UUID of the audit record
     * @return Detailed AuditRecordDetailDto or 404 Not Found
     */
    @GetMapping("/{id}")
    public ResponseEntity<AuditRecordDetailDto> getAuditById(@PathVariable UUID id) {
        log.debug("Fetching audit details for ID: {}", id);
        return auditRecordRepository.findById(id)
                .map(record -> {
                    List<ClassModificationRecord> modifications = classModificationRepository.findByAuditRecordId(id);
                    List<AuditRiskFinding> findings = auditRiskFindingRepository.findByAuditRecordId(id);
                    return ResponseEntity.ok(AuditRecordDetailDto.fromEntity(record, modifications, findings));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Retrieve audit records for a repository matching "owner/repo" or simple name.
     *
     * @param owner    Repository owner (optional, for two-segment paths)
     * @param repo     Repository name (optional, for two-segment paths)
     * @param repoName Direct repository identifier
     * @return List of matching AuditRecordSummaryDto records
     */
    @GetMapping(value = {"/repo/{owner}/{repo}", "/repo/{repoName:.+}"})
    public ResponseEntity<List<AuditRecordSummaryDto>> getAuditsByRepository(
            @PathVariable(required = false) String owner,
            @PathVariable(required = false) String repo,
            @PathVariable(required = false) String repoName) {
        String targetRepo = (owner != null && repo != null)
                ? (owner + "/" + repo)
                : repoName;

        log.debug("Fetching audits for repository: '{}'", targetRepo);
        List<AuditRecordSummaryDto> audits = auditRecordRepository
                .findByRepositoryNameOrderByCreatedAtDesc(targetRepo)
                .stream()
                .map(AuditRecordSummaryDto::fromEntity)
                .toList();

        return ResponseEntity.ok(audits);
    }

    /**
     * Query parameter fallback: GET /api/audits/repo?name=owner/repo
     */
    @GetMapping("/repo")
    public ResponseEntity<List<AuditRecordSummaryDto>> getAuditsByRepositoryQuery(
            @RequestParam("name") String name) {
        log.debug("Fetching audits for repository via query param: '{}'", name);
        List<AuditRecordSummaryDto> audits = auditRecordRepository
                .findByRepositoryNameOrderByCreatedAtDesc(name)
                .stream()
                .map(AuditRecordSummaryDto::fromEntity)
                .toList();

        return ResponseEntity.ok(audits);
    }

    /**
     * Seed or reset demo PR audits for instant live telemetry evaluation.
     */
    @PostMapping("/seed")
    public ResponseEntity<String> seedDemoData() {
        if (!demoEnabled) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Demo seed endpoint is disabled when agenttrace.demo.enabled=false");
        }
        DatabaseSeeder seeder = databaseSeederProvider.getIfAvailable();
        if (seeder == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("DatabaseSeeder bean is not active");
        }
        log.info("Manual clean & seed requested via /api/audits/seed");
        seeder.cleanAndSeedDemoData();
        return ResponseEntity.ok("Demo PR audit records seeded successfully. Total records: " + auditRecordRepository.count());
    }

    /**
     * Simulate an incoming PR webhook event when demo mode is explicitly enabled.
     */
    @PostMapping("/simulate")
    public ResponseEntity<AuditRecordDetailDto> simulateAudit(@RequestBody Map<String, Object> req) {
        if (!demoEnabled) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        String repo = (String) req.getOrDefault("repositoryName", "Tejaswaingade/AgentTrace");
        int prNum = req.containsKey("pullRequestNumber") ? Integer.parseInt(req.get("pullRequestNumber").toString()) : 105;
        String title = (String) req.getOrDefault("prTitle", "feat(billing): add automated tax calculation endpoint");
        String desc = (String) req.getOrDefault("prDescription", "Calculates VAT and sales taxes with strict validation.");
        String diff = (String) req.getOrDefault("diff", "");

        Instant now = Instant.now();
        boolean isViolation = diff.contains("hasRole") || diff.contains("OrderService") || title.toLowerCase().contains("violation") || title.toLowerCase().contains("checkout");
        boolean isCreep = !isViolation && (diff.contains("csrf") || diff.contains("application.yml") || title.toLowerCase().contains("padding") || title.toLowerCase().contains("creep"));

        int matchScore = isViolation ? 38 : (isCreep ? 52 : 96);
        int risksCount = isViolation ? 3 : (isCreep ? 2 : 0);
        String summary = isViolation
                ? "• CRITICAL: Stripped @Transactional and @PreAuthorize annotations from OrderService.\n• Dropped Objects.requireNonNull() parameter check.\n• Recommendation: BLOCKED (Critical security violations flagged)."
                : isCreep
                ? "• Scope Creep: Disabled global security authentication without PR intent description.\n• Stripped CSRF protection in SecurityConfig.\n• Recommendation: ACTION REQUIRED (Review Recommended)."
                : "• Validated tax service additions conform to declared business logic.\n• @Transactional annotation verified on calculateVat.\n• Defensive null-safety guardrails intact.\n• Recommendation: APPROVED.";

        AuditRecord audit = AuditRecord.builder()
                .repositoryName(repo)
                .pullRequestNumber(prNum)
                .prTitle(title)
                .prDescription(desc)
                .commitSha(UUID.randomUUID().toString().replace("-", "") + "simulated")
                .intentMatchScore(matchScore)
                .auditSummary(summary)
                .flaggedRisksCount(risksCount)
                .status(AuditStatus.COMPLETED)
                .createdAt(now)
                .updatedAt(now)
                .build();
        audit = auditRecordRepository.save(audit);

        if (isViolation) {
            ClassModificationRecord mod = ClassModificationRecord.builder()
                    .auditRecord(audit)
                    .className("OrderService")
                    .packageName("com.agenttrace.order")
                    .filePath("src/main/java/com/agenttrace/order/OrderService.java")
                    .changeType(ChangeType.MODIFIED)
                    .modifiedMethods(List.of("public void processOrder(Order order)"))
                    .droppedAnnotations(List.of("@Transactional", "@PreAuthorize(\"hasRole('ADMIN')\")"))
                    .droppedNullChecksCount(1)
                    .createdAt(now)
                    .build();
            classModificationRepository.save(mod);

            AuditRiskFinding rf1 = AuditRiskFinding.builder()
                    .auditRecord(audit)
                    .severity(RiskSeverity.CRITICAL)
                    .category(RiskCategory.ARCHITECTURAL_VIOLATION)
                    .filePath("src/main/java/com/agenttrace/order/OrderService.java")
                    .lineNumber(15)
                    .description("Stripped @PreAuthorize('hasRole(\"ADMIN\")') and @Transactional annotations from OrderService")
                    .codeSnippet("- @Transactional\n- @PreAuthorize(\"hasRole('ADMIN')\")\n  public void processOrder(Order order)")
                    .createdAt(now)
                    .build();

            AuditRiskFinding rf2 = AuditRiskFinding.builder()
                    .auditRecord(audit)
                    .severity(RiskSeverity.WARNING)
                    .category(RiskCategory.DROPPED_ERROR_BOUNDARY)
                    .filePath("src/main/java/com/agenttrace/order/OrderService.java")
                    .lineNumber(20)
                    .description("Removed defensive Objects.requireNonNull(order) check")
                    .codeSnippet("- Objects.requireNonNull(order);")
                    .createdAt(now)
                    .build();
            auditRiskFindingRepository.saveAll(List.of(rf1, rf2));
        } else if (isCreep) {
            ClassModificationRecord mod = ClassModificationRecord.builder()
                    .auditRecord(audit)
                    .className("SecurityConfig")
                    .packageName("com.agenttrace.security")
                    .filePath("src/main/java/com/agenttrace/security/SecurityConfig.java")
                    .changeType(ChangeType.MODIFIED)
                    .modifiedMethods(List.of("public SecurityFilterChain filterChain(HttpSecurity http)"))
                    .droppedAnnotations(List.of())
                    .droppedNullChecksCount(0)
                    .createdAt(now)
                    .build();
            classModificationRepository.save(mod);

            AuditRiskFinding rf = AuditRiskFinding.builder()
                    .auditRecord(audit)
                    .severity(RiskSeverity.CRITICAL)
                    .category(RiskCategory.UNREQUESTED_SCOPE_CREEP)
                    .filePath("src/main/resources/application.yml")
                    .lineNumber(1)
                    .description("Unrequested scope creep: security.auth.enabled toggled to false")
                    .codeSnippet("- security.auth.enabled: true\n+ security.auth.enabled: false")
                    .createdAt(now)
                    .build();
            auditRiskFindingRepository.save(rf);
        } else {
            ClassModificationRecord mod = ClassModificationRecord.builder()
                    .auditRecord(audit)
                    .className("TaxService")
                    .packageName("com.agenttrace.billing")
                    .filePath("src/main/java/com/agenttrace/billing/TaxService.java")
                    .changeType(ChangeType.ADDED)
                    .modifiedMethods(List.of("public BigDecimal calculateVat(BigDecimal amount)"))
                    .droppedAnnotations(List.of())
                    .droppedNullChecksCount(0)
                    .createdAt(now)
                    .build();
            classModificationRepository.save(mod);
        }

        List<ClassModificationRecord> mods = classModificationRepository.findByAuditRecordId(audit.getId());
        List<AuditRiskFinding> findings = auditRiskFindingRepository.findByAuditRecordId(audit.getId());
        return ResponseEntity.ok(AuditRecordDetailDto.fromEntity(audit, mods, findings));
    }
}
