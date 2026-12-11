package com.agenttrace.core.model;

/**
 * Severity level of a Tier 1 rule finding, ordered from highest to lowest.
 */
public enum RiskSeverity {
    CRITICAL(3),
    WARNING(2),
    INFO(1);

    private final int rank;

    RiskSeverity(int rank) {
        this.rank = rank;
    }

    /**
     * Returns true if this severity is at least as severe as {@code threshold}.
     */
    public boolean meetsThreshold(RiskSeverity threshold) {
        return threshold != null && this.rank >= threshold.rank;
    }
}
