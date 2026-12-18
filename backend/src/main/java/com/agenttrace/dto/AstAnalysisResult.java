package com.agenttrace.dto;

import com.agenttrace.core.model.RuleFinding;
import com.agenttrace.entity.ClassModificationRecord;
import lombok.Builder;

import java.util.Collections;
import java.util.List;

/**
 * Result of AST blast-radius analysis across all modified Java files in a PR.
 */
@Builder
public record AstAnalysisResult(
    List<ClassModificationRecord> modifications,
    int totalFlaggedRisks,
    String summary,
    List<RuleFinding> deterministicFindings
) {
    public AstAnalysisResult(
            List<ClassModificationRecord> modifications,
            int totalFlaggedRisks,
            String summary) {
        this(modifications, totalFlaggedRisks, summary, Collections.emptyList());
    }
}
