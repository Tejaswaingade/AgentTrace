package com.agenttrace.core.config;

import com.agenttrace.core.engine.Tier1RuleEngine;
import com.agenttrace.core.model.RiskSeverity;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Validated repository configuration loaded from {@code .agenttrace.yml}.
 */
public record AgentTraceConfig(
        Map<String, RuleConfig> rules,
        List<String> protectedAnnotations,
        List<String> protectedPaths,
        RiskSeverity failOn,
        boolean failOnNone,
        int maxFindingsShown,
        List<String> ignorePaths
) {

    public static final int DEFAULT_MAX_FINDINGS_SHOWN = 50;

    public static final List<String> DEFAULT_PROTECTED_ANNOTATIONS = List.of(
            "Transactional",
            "PreAuthorize",
            "Secured",
            "RolesAllowed",
            "Valid",
            "Validated",
            "NotNull"
    );

    public record RuleConfig(boolean enabled, RiskSeverity severity) {
    }

    public static AgentTraceConfig defaults() {
        Map<String, RuleConfig> defaultRules = new LinkedHashMap<>();
        defaultRules.put(Tier1RuleEngine.RULE_DROPPED_ANNOTATION, new RuleConfig(true, RiskSeverity.CRITICAL));
        defaultRules.put(Tier1RuleEngine.RULE_DROPPED_ERROR_BOUNDARY, new RuleConfig(true, RiskSeverity.WARNING));
        defaultRules.put(Tier1RuleEngine.RULE_MISSING_ENDPOINT_AUTH, new RuleConfig(true, RiskSeverity.CRITICAL));
        defaultRules.put(Tier1RuleEngine.RULE_WEAKENED_SECURITY_CONFIG, new RuleConfig(true, RiskSeverity.CRITICAL));
        defaultRules.put(Tier1RuleEngine.RULE_INFRA_CONFIG_CHANGE, new RuleConfig(true, RiskSeverity.WARNING));

        return new AgentTraceConfig(
                Collections.unmodifiableMap(defaultRules),
                DEFAULT_PROTECTED_ANNOTATIONS,
                Collections.emptyList(),
                RiskSeverity.WARNING,
                false,
                DEFAULT_MAX_FINDINGS_SHOWN,
                Collections.emptyList()
        );
    }

    public boolean isRuleEnabled(String ruleId) {
        RuleConfig cfg = rules.get(ruleId);
        return cfg == null || cfg.enabled();
    }

    public RiskSeverity resolveSeverity(String ruleId, RiskSeverity defaultSeverity) {
        RuleConfig cfg = rules.get(ruleId);
        return (cfg != null && cfg.severity() != null) ? cfg.severity() : defaultSeverity;
    }
}
