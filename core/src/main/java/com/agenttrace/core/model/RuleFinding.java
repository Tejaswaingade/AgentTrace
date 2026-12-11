package com.agenttrace.core.model;

/**
 * Deterministic Tier 1 finding emitted by {@link com.agenttrace.core.engine.Tier1RuleEngine}.
 */
public record RuleFinding(
        String ruleId,
        RiskSeverity severity,
        RiskCategory category,
        String filePath,
        Integer lineNumber,
        String message,
        String codeSnippet
) {
}
