package com.agenttrace.service;

import com.agenttrace.dto.AiAuditResponse;
import com.agenttrace.dto.AstAnalysisResult;
import com.agenttrace.dto.DiffFileChunk;
import com.agenttrace.dto.RiskFindingDto;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.AuditRiskFinding;
import com.agenttrace.entity.AuditStatus;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.entity.RiskSeverity;
import com.agenttrace.repository.AuditRecordRepository;
import com.agenttrace.repository.AuditRiskFindingRepository;
import com.agenttrace.repository.ClassModificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Service orchestrating the asynchronous ingestion of diffs, AST analysis,
 * AI semantic intent validation, and persistence of risk findings.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrAuditOrchestrationService {

    private final AuditRecordRepository auditRecordRepository;
    private final ClassModificationRepository classModificationRepository;
    private final AuditRiskFindingRepository auditRiskFindingRepository;
    private final GitHubDiffService diffService;
    private final JavaAstAnalysisService astAnalysisService;
    private final AiAuditService aiAuditService;
    private final GitHubPrCommentService githubPrCommentService;

    /**
     * Asynchronously processes a pull request audit:
     * 1. Updates AuditRecord status to ANALYZING.
     * 2. Fetches PR diff via GitHubDiffService.
     * 3. Parses and analyzes modified Java files via JavaAstAnalysisService.
     * 4. Persists detected ClassModificationRecord entries.
     * 5. Runs semantic intent audit via AiAuditService.
     * 6. Persists AuditRiskFinding records.
     * 7. Updates AuditRecord with score, summary, and status COMPLETED.
     *
     * @param auditRecordId     The ID of the initial AuditRecord
     * @param repositoryName    Repository in 'owner/repo' format
     * @param pullRequestNumber Pull request number
     * @return CompletableFuture for optional test synchronization
     */
    @Async
    @Transactional
    public CompletableFuture<Void> orchestrateAudit(UUID auditRecordId, String repositoryName, int pullRequestNumber) {
        return runAuditPipeline(auditRecordId, repositoryName, pullRequestNumber, null);
    }

    /**
     * Asynchronously processes a pull request audit, optionally using an inline diff
     * (used by local CLI webhook simulation scripts when PR does not exist on GitHub).
     */
    @Async
    @Transactional
    public CompletableFuture<Void> orchestrateAudit(UUID auditRecordId, String repositoryName, int pullRequestNumber, String inlineDiff) {
        return runAuditPipeline(auditRecordId, repositoryName, pullRequestNumber, inlineDiff);
    }

    private CompletableFuture<Void> runAuditPipeline(UUID auditRecordId, String repositoryName, int pullRequestNumber, String inlineDiff) {
        log.info("Starting asynchronous PR audit orchestration for AuditRecord ID: {}, repo='{}', PR #{}",
                auditRecordId, repositoryName, pullRequestNumber);

        AuditRecord auditRecord = auditRecordRepository.findById(auditRecordId).orElse(null);
        if (auditRecord == null) {
            log.error("AuditRecord with ID {} not found. Aborting orchestration.", auditRecordId);
            return CompletableFuture.completedFuture(null);
        }

        // Update status to ANALYZING during processing
        auditRecord.setStatus(AuditStatus.ANALYZING);
        auditRecordRepository.save(auditRecord);

        try {
            // 1. Use inline simulated diff if provided, otherwise fetch raw PR diff from GitHub
            String rawDiff = (inlineDiff != null && !inlineDiff.isBlank())
                    ? inlineDiff
                    : diffService.fetchPrDiff(repositoryName, pullRequestNumber, null);
            log.info("Loaded diff for {} #{} (length: {} chars, inline={})",
                    repositoryName, pullRequestNumber, rawDiff.length(), inlineDiff != null && !inlineDiff.isBlank());

            // 2. Parse diff into file chunks
            List<DiffFileChunk> chunks = diffService.parseDiff(rawDiff);
            log.info("Parsed {} file chunk(s) from diff for {} #{}", chunks.size(), repositoryName, pullRequestNumber);

            // 3. Perform AST analysis on Java file chunks
            AstAnalysisResult analysisResult = astAnalysisService.analyzeDiffChunks(chunks, auditRecord);

            // 4. Persist ClassModificationRecord entries
            for (ClassModificationRecord mod : analysisResult.modifications()) {
                mod.setAuditRecord(auditRecord);
                classModificationRepository.save(mod);
            }

            // 5. Semantic Intent Audit executed via AiAuditService
            AiAuditResponse aiResponse = aiAuditService.performAudit(
                    auditRecord.getPrTitle(),
                    auditRecord.getPrDescription(),
                    analysisResult,
                    rawDiff
            );

            // 6. Persist deterministic Tier-1 findings first (LLM cannot suppress/downgrade code findings),
            //    then append additional non-duplicate findings from AI semantic evaluation
            java.util.List<AuditRiskFinding> savedFindings = new java.util.ArrayList<>();
            java.util.Set<String> deterministicKeys = new java.util.HashSet<>();

            if (analysisResult.deterministicFindings() != null) {
                for (com.agenttrace.core.model.RuleFinding rf : analysisResult.deterministicFindings()) {
                    AuditRiskFinding finding = AuditRiskFinding.builder()
                            .auditRecord(auditRecord)
                            .ruleId(rf.ruleId())
                            .severity(mapSeverity(rf.severity()))
                            .category(mapCategory(rf.category()))
                            .filePath(rf.filePath())
                            .lineNumber(rf.lineNumber())
                            .description(rf.message())
                            .codeSnippet(rf.codeSnippet())
                            .status(com.agenttrace.entity.FindingStatus.OPEN)
                            .build();
                    savedFindings.add(auditRiskFindingRepository.save(finding));
                    deterministicKeys.add(dedupKey(rf.ruleId(), rf.filePath()));
                }
            }

            if (aiResponse.findings() != null) {
                for (RiskFindingDto dto : aiResponse.findings()) {
                    String resolvedRule = resolveRuleId(dto);
                    if (deterministicKeys.contains(dedupKey(resolvedRule, dto.filePath()))) {
                        continue;
                    }
                    AuditRiskFinding finding = AuditRiskFinding.builder()
                            .auditRecord(auditRecord)
                            .ruleId(resolvedRule)
                            .severity(dto.severity() != null ? dto.severity() : RiskSeverity.WARNING)
                            .category(dto.category() != null ? dto.category() : com.agenttrace.entity.RiskCategory.ARCHITECTURAL_VIOLATION)
                            .filePath(dto.filePath())
                            .lineNumber(dto.lineNumber())
                            .description(dto.description())
                            .codeSnippet(dto.codeSnippet())
                            .status(com.agenttrace.entity.FindingStatus.OPEN)
                            .build();
                    savedFindings.add(auditRiskFindingRepository.save(finding));
                }
            }

            // 7. Calculate total flagged OPEN risks and update AuditRecord to COMPLETED
            int flaggedRisks = (int) savedFindings.stream()
                    .filter(f -> f.getStatus() != com.agenttrace.entity.FindingStatus.ACCEPTED)
                    .filter(f -> f.getSeverity() == RiskSeverity.CRITICAL || f.getSeverity() == RiskSeverity.WARNING)
                    .count();
            if (flaggedRisks == 0 && savedFindings.isEmpty() && analysisResult.totalFlaggedRisks() > 0) {
                flaggedRisks = analysisResult.totalFlaggedRisks();
            }

            boolean hasOpenCritical = savedFindings.stream()
                    .anyMatch(f -> f.getStatus() != com.agenttrace.entity.FindingStatus.ACCEPTED
                            && f.getSeverity() == RiskSeverity.CRITICAL);
            int finalScore = hasOpenCritical
                    ? Math.min(aiResponse.intentMatchScore(), 55)
                    : aiResponse.intentMatchScore();

            auditRecord.setIntentMatchScore(finalScore);
            auditRecord.setIntentCheckAvailable(aiResponse.intentCheckAvailable());
            if (aiResponse.requirementsChecklist() != null && !aiResponse.requirementsChecklist().isEmpty()) {
                auditRecord.setRequirementsChecklist(String.join("\n", aiResponse.requirementsChecklist()));
            }
            auditRecord.setAuditSummary(aiResponse.executiveSummary());
            auditRecord.setFlaggedRisksCount(flaggedRisks);
            auditRecord.setStatus(AuditStatus.COMPLETED);
            auditRecordRepository.save(auditRecord);

            // 8. Publish or update automated review comment on GitHub PR (Phase 4)
            List<AuditRiskFinding> persistedFindings = auditRiskFindingRepository.findByAuditRecordId(auditRecord.getId());
            try {
                githubPrCommentService.postOrUpdateReviewComment(
                        repositoryName,
                        pullRequestNumber,
                        auditRecord,
                        persistedFindings,
                        analysisResult.modifications()
                );
            } catch (Exception commentEx) {
                log.error("Failed to post or update GitHub PR review comment for {} PR #{}: {}",
                        repositoryName, pullRequestNumber, commentEx.getMessage(), commentEx);
            }

            log.info("Completed full PR audit for ID: {}. Status: COMPLETED, Score: {}, Flagged Risks: {}",
                    auditRecordId, aiResponse.intentMatchScore(), flaggedRisks);

        } catch (Exception e) {
            log.error("Error during PR audit orchestration for AuditRecord ID: {}: {}", auditRecordId, e.getMessage(), e);
            auditRecord.setStatus(AuditStatus.FAILED);
            auditRecord.setAuditSummary("Audit failed: " + e.getMessage());
            auditRecordRepository.save(auditRecord);
        }

        return CompletableFuture.completedFuture(null);
    }

    private String resolveRuleId(RiskFindingDto dto) {
        if (dto.ruleId() != null && !dto.ruleId().isBlank()) {
            return dto.ruleId().trim().toUpperCase();
        }
        String desc = dto.description() != null ? dto.description().toLowerCase() : "";
        String file = dto.filePath() != null ? dto.filePath().toLowerCase() : "";

        if (desc.contains("securityconfig") || desc.contains("permitall") || desc.contains("csrf")) {
            return "AT004";
        }
        if (desc.contains("sibling") || desc.contains("endpoint without authorization")) {
            return "AT003";
        }
        if (desc.contains("@preauthorize") || desc.contains("@transactional") || desc.contains("@secured") || desc.contains("annotation")) {
            return "AT001";
        }
        if (dto.category() == com.agenttrace.entity.RiskCategory.DROPPED_ERROR_BOUNDARY || desc.contains("requirenonnull") || desc.contains("null check") || desc.contains("try-catch")) {
            return "AT002";
        }
        if (dto.category() == com.agenttrace.entity.RiskCategory.UNREQUESTED_SCOPE_CREEP || file.endsWith(".yml") || file.endsWith(".yaml") || file.endsWith(".xml")) {
            return "AT005";
        }
        return dto.category() == com.agenttrace.entity.RiskCategory.ARCHITECTURAL_VIOLATION ? "AT001" : "AT005";
    }

    private String dedupKey(String ruleId, String filePath) {
        String r = ruleId == null ? "" : ruleId.trim().toUpperCase();
        String f = filePath == null ? "" : filePath.trim().toLowerCase();
        return r + "::" + f;
    }

    private RiskSeverity mapSeverity(com.agenttrace.core.model.RiskSeverity severity) {
        return severity == null ? RiskSeverity.WARNING : RiskSeverity.valueOf(severity.name());
    }

    private com.agenttrace.entity.RiskCategory mapCategory(com.agenttrace.core.model.RiskCategory category) {
        return category == null
                ? com.agenttrace.entity.RiskCategory.ARCHITECTURAL_VIOLATION
                : com.agenttrace.entity.RiskCategory.valueOf(category.name());
    }
}
