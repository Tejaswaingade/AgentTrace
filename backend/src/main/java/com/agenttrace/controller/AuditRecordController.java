package com.agenttrace.controller;

import com.agenttrace.dto.AuditRecordDetailDto;
import com.agenttrace.dto.AuditRecordSummaryDto;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.repository.AuditRecordRepository;
import com.agenttrace.repository.AuditRiskFindingRepository;
import com.agenttrace.repository.ClassModificationRepository;
import com.agenttrace.config.DatabaseSeeder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * REST Controller exposing audit records and detailed blast-radius findings for dashboard consumption.
 */
@Slf4j
@RestController
@RequestMapping("/api/audits")
@CrossOrigin(origins = "*", allowedHeaders = "*")
@RequiredArgsConstructor
public class AuditRecordController {

    private final AuditRecordRepository auditRecordRepository;
    private final ClassModificationRepository classModificationRepository;
    private final AuditRiskFindingRepository auditRiskFindingRepository;
    private final DatabaseSeeder databaseSeeder;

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
    /**
     * Seed or reset demo PR audits for instant live telemetry evaluation.
     */
    @PostMapping("/seed")
    public ResponseEntity<String> seedDemoData() {
        log.info("Manual seed requested via /api/audits/seed");
        databaseSeeder.seedDemoData();
        return ResponseEntity.ok("Demo PR audit records seeded successfully. Total records: " + auditRecordRepository.count());
    }
}

