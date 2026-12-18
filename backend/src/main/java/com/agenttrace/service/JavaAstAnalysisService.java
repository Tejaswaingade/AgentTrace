package com.agenttrace.service;

import com.agenttrace.core.engine.Tier1RuleEngine;
import com.agenttrace.core.model.ClassModification;
import com.agenttrace.core.model.Tier1AuditReport;
import com.agenttrace.dto.AstAnalysisResult;
import com.agenttrace.dto.DiffFileChunk;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.ChangeType;
import com.agenttrace.entity.ClassModificationRecord;
import com.github.javaparser.ast.CompilationUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Spring service delegating AST blast-radius and integrity analysis to {@link Tier1RuleEngine}.
 */
@Slf4j
@Service
public class JavaAstAnalysisService {

    private static final Tier1RuleEngine RULE_ENGINE = new Tier1RuleEngine();

    public AstAnalysisResult analyzeDiffChunks(List<DiffFileChunk> chunks, AuditRecord auditRecord) {
        if (chunks == null || chunks.isEmpty()) {
            return AstAnalysisResult.builder()
                    .modifications(Collections.emptyList())
                    .totalFlaggedRisks(0)
                    .summary("No file changes detected in diff.")
                    .build();
        }

        List<com.agenttrace.core.model.DiffFileChunk> coreChunks = chunks.stream()
                .map(this::toCoreChunk)
                .toList();

        Tier1AuditReport report = RULE_ENGINE.evaluate("base", "head", coreChunks);

        List<ClassModificationRecord> modifications = new ArrayList<>();

        for (ClassModification mod : report.modifications()) {
            ClassModificationRecord record = toEntityRecord(mod, auditRecord);
            modifications.add(record);
        }
        int totalFlaggedRisks = report.findings() != null ? report.findings().size() : 0;

        String summary = String.format(
                "Analyzed %d Java files. Flagged %d risk(s) across method signatures, dropped annotations, and defensive checks.",
                modifications.size(), totalFlaggedRisks);

        return AstAnalysisResult.builder()
                .modifications(modifications)
                .totalFlaggedRisks(totalFlaggedRisks)
                .summary(summary)
                .deterministicFindings(report.findings() != null ? report.findings() : Collections.emptyList())
                .build();
    }

    public ClassModificationRecord analyzeJavaChunk(DiffFileChunk chunk, AuditRecord auditRecord) {
        ClassModification mod = RULE_ENGINE.analyzeJavaChunk(toCoreChunk(chunk));
        return toEntityRecord(mod, auditRecord);
    }

    public Optional<CompilationUnit> parseSafely(String code) {
        return RULE_ENGINE.parseSafely(code);
    }

    private com.agenttrace.core.model.DiffFileChunk toCoreChunk(DiffFileChunk chunk) {
        com.agenttrace.core.model.ChangeType coreType = chunk.changeType() == null
                ? com.agenttrace.core.model.ChangeType.MODIFIED
                : com.agenttrace.core.model.ChangeType.valueOf(chunk.changeType().name());
        return new com.agenttrace.core.model.DiffFileChunk(
                chunk.filePath(),
                coreType,
                chunk.oldContentDelta(),
                chunk.newContentDelta()
        );
    }

    private ClassModificationRecord toEntityRecord(ClassModification mod, AuditRecord auditRecord) {
        return ClassModificationRecord.builder()
                .auditRecord(auditRecord)
                .className(mod.className())
                .packageName(mod.packageName())
                .filePath(mod.filePath())
                .changeType(ChangeType.valueOf(mod.changeType().name()))
                .modifiedMethods(mod.modifiedMethods())
                .droppedAnnotations(mod.droppedAnnotations())
                .droppedNullChecksCount(mod.droppedNullChecksCount())
                .build();
    }
}
