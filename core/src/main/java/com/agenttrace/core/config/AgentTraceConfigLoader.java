package com.agenttrace.core.config;

import com.agenttrace.core.config.AgentTraceConfig.RuleConfig;
import com.agenttrace.core.engine.Tier1RuleEngine;
import com.agenttrace.core.model.RiskSeverity;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Loads and strictly validates {@code .agenttrace.yml} repository configuration files.
 */
public class AgentTraceConfigLoader {

    private static final Set<String> ALLOWED_TOP_KEYS = Set.of(
            "rules",
            "protectedAnnotations",
            "protectedPaths",
            "failOn",
            "maxFindingsShown",
            "ignorePaths"
    );

    private static final Set<String> KNOWN_RULES = Set.of(
            Tier1RuleEngine.RULE_DROPPED_ANNOTATION,
            Tier1RuleEngine.RULE_DROPPED_ERROR_BOUNDARY,
            Tier1RuleEngine.RULE_MISSING_ENDPOINT_AUTH,
            Tier1RuleEngine.RULE_WEAKENED_SECURITY_CONFIG,
            Tier1RuleEngine.RULE_INFRA_CONFIG_CHANGE
    );

    private static final Set<String> ALLOWED_RULE_KEYS = Set.of("enabled", "severity");

    public AgentTraceConfig loadIfPresent(Path repoDir) {
        if (repoDir == null) {
            return AgentTraceConfig.defaults();
        }
        Path candidate = repoDir.resolve(".agenttrace.yml");
        if (!Files.exists(candidate)) {
            Path alt = repoDir.resolve(".agenttrace.yaml");
            if (Files.exists(alt)) {
                candidate = alt;
            } else {
                return AgentTraceConfig.defaults();
            }
        }
        return load(candidate);
    }

    public AgentTraceConfig load(Path configPath) {
        try {
            String content = Files.readString(configPath, StandardCharsets.UTF_8);
            return parse(content);
        } catch (IOException e) {
            throw new AgentTraceConfigException("Failed to read configuration file '" + configPath + "': " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    public AgentTraceConfig parse(String yamlContent) {
        if (yamlContent == null || yamlContent.isBlank()) {
            return AgentTraceConfig.defaults();
        }

        Object parsed;
        try {
            parsed = new Yaml().load(yamlContent);
        } catch (YAMLException e) {
            throw new AgentTraceConfigException("Invalid .agenttrace.yml YAML syntax: " + e.getMessage(), e);
        }

        if (parsed == null) {
            return AgentTraceConfig.defaults();
        }
        if (!(parsed instanceof Map<?, ?> rawMap)) {
            throw new AgentTraceConfigException("Invalid .agenttrace.yml: root document must be a YAML mapping/object.");
        }

        List<String> errors = new ArrayList<>();
        for (Object keyObj : rawMap.keySet()) {
            String key = String.valueOf(keyObj);
            if (!ALLOWED_TOP_KEYS.contains(key)) {
                errors.add("Unknown top-level key '" + key + "'. Allowed keys: " + ALLOWED_TOP_KEYS);
            }
        }

        AgentTraceConfig defaults = AgentTraceConfig.defaults();
        Map<String, RuleConfig> rules = new LinkedHashMap<>(defaults.rules());
        if (rawMap.containsKey("rules")) {
            Object rulesObj = rawMap.get("rules");
            if (!(rulesObj instanceof Map<?, ?> rulesMap)) {
                errors.add("'rules' must be a mapping of rule IDs (e.g., AT001) to { enabled, severity }.");
            } else {
                for (Map.Entry<?, ?> entry : rulesMap.entrySet()) {
                    String ruleId = String.valueOf(entry.getKey()).trim().toUpperCase(Locale.ROOT);
                    if (!KNOWN_RULES.contains(ruleId)) {
                        errors.add("Unknown rule ID '" + ruleId + "' in 'rules'. Supported rules: " + KNOWN_RULES);
                        continue;
                    }
                    if (!(entry.getValue() instanceof Map<?, ?> ruleSpec)) {
                        errors.add("'rules." + ruleId + "' must be a mapping with 'enabled' and/or 'severity'.");
                        continue;
                    }
                    for (Object rk : ruleSpec.keySet()) {
                        String rkStr = String.valueOf(rk);
                        if (!ALLOWED_RULE_KEYS.contains(rkStr)) {
                            errors.add("Unknown key '" + rkStr + "' in 'rules." + ruleId + "'. Allowed: " + ALLOWED_RULE_KEYS);
                        }
                    }
                    RuleConfig base = rules.get(ruleId);
                    boolean enabled = base.enabled();
                    RiskSeverity severity = base.severity();

                    if (ruleSpec.containsKey("enabled")) {
                        Object enObj = ruleSpec.get("enabled");
                        if (enObj instanceof Boolean b) {
                            enabled = b;
                        } else {
                            errors.add("'rules." + ruleId + ".enabled' must be a boolean (true or false).");
                        }
                    }
                    if (ruleSpec.containsKey("severity")) {
                        severity = parseSeverity(ruleSpec.get("severity"), "rules." + ruleId + ".severity", errors);
                    }
                    rules.put(ruleId, new RuleConfig(enabled, severity));
                }
            }
        }

        List<String> protectedAnnotations = rawMap.containsKey("protectedAnnotations")
                ? parseStringList(rawMap.get("protectedAnnotations"), "protectedAnnotations", true, errors)
                : defaults.protectedAnnotations();

        List<String> protectedPaths = rawMap.containsKey("protectedPaths")
                ? parseStringList(rawMap.get("protectedPaths"), "protectedPaths", false, errors)
                : defaults.protectedPaths();

        List<String> ignorePaths = rawMap.containsKey("ignorePaths")
                ? parseStringList(rawMap.get("ignorePaths"), "ignorePaths", false, errors)
                : defaults.ignorePaths();

        RiskSeverity failOn = defaults.failOn();
        boolean failOnNone = defaults.failOnNone();
        if (rawMap.containsKey("failOn")) {
            Object fo = rawMap.get("failOn");
            if (fo == null) {
                errors.add("'failOn' must not be null. Use one of: CRITICAL, WARNING, INFO, NONE.");
            } else {
                String raw = String.valueOf(fo).trim().toUpperCase(Locale.ROOT);
                if ("NONE".equals(raw)) {
                    failOn = null;
                    failOnNone = true;
                } else {
                    failOn = parseSeverity(fo, "failOn", errors);
                    failOnNone = false;
                }
            }
        }

        int maxFindingsShown = defaults.maxFindingsShown();
        if (rawMap.containsKey("maxFindingsShown")) {
            Object mf = rawMap.get("maxFindingsShown");
            if (mf instanceof Number n && (n.doubleValue() == Math.floor(n.doubleValue()))) {
                int val = n.intValue();
                if (val < 1 || val > 1000) {
                    errors.add("'maxFindingsShown' must be between 1 and 1000, got " + val + ".");
                } else {
                    maxFindingsShown = val;
                }
            } else {
                errors.add("'maxFindingsShown' must be a positive integer.");
            }
        }

        if (!errors.isEmpty()) {
            throw new AgentTraceConfigException("Invalid .agenttrace.yml configuration:\n - " + String.join("\n - ", errors));
        }

        return new AgentTraceConfig(
                Map.copyOf(rules),
                List.copyOf(protectedAnnotations),
                List.copyOf(protectedPaths),
                failOn,
                failOnNone,
                maxFindingsShown,
                List.copyOf(ignorePaths)
        );
    }

    private RiskSeverity parseSeverity(Object val, String fieldName, List<String> errors) {
        if (val == null) {
            errors.add("'" + fieldName + "' must be one of [CRITICAL, WARNING, INFO], got null.");
            return RiskSeverity.WARNING;
        }
        String raw = String.valueOf(val).trim().toUpperCase(Locale.ROOT);
        try {
            return RiskSeverity.valueOf(raw);
        } catch (IllegalArgumentException e) {
            errors.add("'" + fieldName + "' must be one of [CRITICAL, WARNING, INFO], got '" + val + "'.");
            return RiskSeverity.WARNING;
        }
    }

    private List<String> parseStringList(Object val, String fieldName, boolean stripAt, List<String> errors) {
        if (!(val instanceof List<?> rawList)) {
            errors.add("'" + fieldName + "' must be a YAML list of non-empty strings.");
            return List.of();
        }
        List<String> items = new ArrayList<>();
        for (int i = 0; i < rawList.size(); i++) {
            Object elem = rawList.get(i);
            if (!(elem instanceof String s) || s.isBlank()) {
                errors.add("'" + fieldName + "[" + i + "]' must be a non-empty string.");
            } else {
                String cleaned = s.trim();
                if (stripAt && cleaned.startsWith("@")) {
                    cleaned = cleaned.substring(1);
                }
                items.add(cleaned);
            }
        }
        return items;
    }
}
