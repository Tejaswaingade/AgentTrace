package com.agenttrace.core.model;

import java.util.List;

/**
 * Complete Tier 1 AST & static integrity audit output for a set of file changes.
 */
public record Tier1AuditReport(
        String baseRef,
        String headRef,
        int filesAnalyzed,
        List<ClassModification> modifications,
        List<RuleFinding> findings,
        String summary
) {
    public int totalFlaggedRisks() {
        return findings == null ? 0 : findings.size();
    }

    public boolean hasFindingAtLeast(RiskSeverity threshold) {
        if (threshold == null || findings == null) {
            return false;
        }
        return findings.stream().anyMatch(f -> f.severity().meetsThreshold(threshold));
    }
}
