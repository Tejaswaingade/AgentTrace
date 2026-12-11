package com.agenttrace.core.config;

import com.agenttrace.core.engine.Tier1RuleEngine;
import com.agenttrace.core.model.ChangeType;
import com.agenttrace.core.model.DiffFileChunk;
import com.agenttrace.core.model.RiskSeverity;
import com.agenttrace.core.model.RuleFinding;
import com.agenttrace.core.model.Tier1AuditReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentTraceConfigLoaderTest {

    private final AgentTraceConfigLoader loader = new AgentTraceConfigLoader();
    private final Tier1RuleEngine engine = new Tier1RuleEngine();

    @Test
    @DisplayName("Parses valid .agenttrace.yml with rules, protectedAnnotations, ignorePaths, and failOn")
    void parsesValidConfig() {
        String yaml = """
                failOn: critical
                maxFindingsShown: 12
                protectedAnnotations:
                  - Transactional
                  - AuditRequired
                protectedPaths:
                  - "**/security/**"
                ignorePaths:
                  - "**/generated/**"
                rules:
                  AT001:
                    enabled: false
                  AT002:
                    severity: info
                """;

        AgentTraceConfig config = loader.parse(yaml);
        assertEquals(RiskSeverity.CRITICAL, config.failOn());
        assertFalse(config.failOnNone());
        assertEquals(12, config.maxFindingsShown());
        assertFalse(config.isRuleEnabled("AT001"));
        assertTrue(config.isRuleEnabled("AT002"));
        assertEquals(RiskSeverity.INFO, config.resolveSeverity("AT002", RiskSeverity.WARNING));
        assertTrue(config.protectedAnnotations().contains("AuditRequired"));
        assertTrue(config.ignorePaths().contains("**/generated/**"));
    }

    @Test
    @DisplayName("Rejects unknown top-level keys, unknown rules, and invalid values with clear messages")
    void rejectsInvalidConfigurations() {
        AgentTraceConfigException unknownKey = assertThrows(AgentTraceConfigException.class,
                () -> loader.parse("unknownSection: true\n"));
        assertTrue(unknownKey.getMessage().contains("unknownSection"));

        AgentTraceConfigException unknownRule = assertThrows(AgentTraceConfigException.class,
                () -> loader.parse("rules:\n  AT999:\n    enabled: false\n"));
        assertTrue(unknownRule.getMessage().contains("AT999"));

        AgentTraceConfigException badFailOn = assertThrows(AgentTraceConfigException.class,
                () -> loader.parse("failOn: blocker\n"));
        assertTrue(badFailOn.getMessage().contains("failOn"));

        AgentTraceConfigException badMax = assertThrows(AgentTraceConfigException.class,
                () -> loader.parse("maxFindingsShown: 0\n"));
        assertTrue(badMax.getMessage().contains("maxFindingsShown"));
    }

    @Test
    @DisplayName("Engine honors ignorePaths, disabled rules, severity overrides, and custom protectedAnnotations")
    void engineAppliesConfigOverrides() {
        String oldService = """
                package com.acme;
                public class PaymentService {
                    @Transactional
                    @AuditRequired
                    public void charge(String id) {
                        Objects.requireNonNull(id);
                    }
                }
                """;
        String newService = """
                package com.acme;
                public class PaymentService {
                    public void charge(String id) {
                    }
                }
                """;

        DiffFileChunk activeChunk = new DiffFileChunk("src/main/java/com/acme/PaymentService.java",
                ChangeType.MODIFIED, oldService, newService);
        DiffFileChunk ignoredChunk = new DiffFileChunk("src/main/java/com/acme/generated/GenService.java",
                ChangeType.MODIFIED, oldService, newService);

        AgentTraceConfig config = loader.parse("""
                protectedAnnotations:
                  - AuditRequired
                ignorePaths:
                  - "**/generated/**"
                rules:
                  AT002:
                    severity: info
                """);

        Tier1AuditReport report = engine.evaluate("main", "HEAD", List.of(activeChunk, ignoredChunk), config);

        // Ignored generated file produces zero findings
        assertTrue(report.findings().stream().noneMatch(f -> f.filePath().contains("/generated/")));

        // Custom protected annotation @AuditRequired flagged under AT001, @Transactional not in custom list
        List<RuleFinding> at001 = report.findings().stream()
                .filter(f -> "AT001".equals(f.ruleId()))
                .toList();
        assertEquals(1, at001.size());
        assertTrue(at001.get(0).message().contains("@AuditRequired"));

        // Severity override turns AT002 WARNING -> INFO
        RuleFinding at002 = report.findings().stream()
                .filter(f -> "AT002".equals(f.ruleId()))
                .findFirst()
                .orElseThrow();
        assertEquals(RiskSeverity.INFO, at002.severity());

        // Disabling AT001 removes AT001 completely
        AgentTraceConfig disabledAt001 = loader.parse("""
                rules:
                  AT001:
                    enabled: false
                """);
        Tier1AuditReport filteredReport = engine.evaluate("main", "HEAD", List.of(activeChunk), disabledAt001);
        assertTrue(filteredReport.findings().stream().noneMatch(f -> "AT001".equals(f.ruleId())));
    }
}
