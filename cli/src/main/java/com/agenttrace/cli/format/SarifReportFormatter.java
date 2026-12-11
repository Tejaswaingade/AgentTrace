package com.agenttrace.cli.format;

import com.agenttrace.core.engine.Tier1RuleEngine;
import com.agenttrace.core.model.RiskSeverity;
import com.agenttrace.core.model.RuleFinding;
import com.agenttrace.core.model.Tier1AuditReport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Produces SARIF 2.1.0 compliant JSON output for GitHub Code Scanning upload.
 */
public class SarifReportFormatter implements ReportFormatter {

    private static final String SARIF_SCHEMA =
            "https://json.schemastore.org/sarif-2.1.0.json";

    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    @Override
    public String format(Tier1AuditReport report) {
        try {
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("$schema", SARIF_SCHEMA);
            root.put("version", "2.1.0");

            Map<String, Object> driver = new LinkedHashMap<>();
            driver.put("name", "AgentTrace");
            driver.put("semanticVersion", "1.0.0");
            driver.put("informationUri", "https://github.com/Tejaswaingade/AgentTrace");
            driver.put("rules", buildRuleDescriptors());

            Map<String, Object> tool = new LinkedHashMap<>();
            tool.put("driver", driver);

            List<Map<String, Object>> results = new ArrayList<>();
            for (RuleFinding finding : report.findings()) {
                results.add(buildResult(finding));
            }

            Map<String, Object> run = new LinkedHashMap<>();
            run.put("tool", tool);
            run.put("results", results);

            root.put("runs", List.of(run));
            return mapper.writeValueAsString(root) + "\n";
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize SARIF 2.1.0 report", e);
        }
    }

    private List<Map<String, Object>> buildRuleDescriptors() {
        return List.of(
                rule(Tier1RuleEngine.RULE_DROPPED_ANNOTATION, "DroppedSecurityOrTransactionAnnotation",
                        "Security or transactional annotation (@PreAuthorize, @Secured, @RolesAllowed, @Transactional) was removed.", "error"),
                rule(Tier1RuleEngine.RULE_DROPPED_ERROR_BOUNDARY, "DroppedErrorBoundary",
                        "Defensive null check or error boundary was removed without declarative Bean Validation replacement.", "warning"),
                rule(Tier1RuleEngine.RULE_MISSING_ENDPOINT_AUTH, "NewEndpointMissingAuthorization",
                        "New controller endpoint lacks authorization annotation present on sibling endpoints.", "error"),
                rule(Tier1RuleEngine.RULE_WEAKENED_SECURITY_CONFIG, "WeakenedSecurityConfiguration",
                        "Spring Security configuration weakens CSRF or endpoint access controls.", "error"),
                rule(Tier1RuleEngine.RULE_INFRA_CONFIG_CHANGE, "SensitiveInfrastructureConfigChange",
                        "Sensitive application configuration (connection pool or auth toggle) modified.", "warning")
        );
    }

    private Map<String, Object> rule(String id, String name, String description, String level) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", id);
        r.put("name", name);
        r.put("shortDescription", Map.of("text", description));
        r.put("defaultConfiguration", Map.of("level", level));
        return r;
    }

    private Map<String, Object> buildResult(RuleFinding finding) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ruleId", finding.ruleId());
        result.put("level", toSarifLevel(finding.severity()));
        result.put("message", Map.of("text", finding.message()));

        String uri = finding.filePath() == null ? "unknown" : finding.filePath().replace('\\', '/');
        int startLine = finding.lineNumber() != null && finding.lineNumber() > 0 ? finding.lineNumber() : 1;

        Map<String, Object> physicalLocation = new LinkedHashMap<>();
        physicalLocation.put("artifactLocation", Map.of("uri", uri, "uriBaseId", "%SRCROOT%"));
        physicalLocation.put("region", Map.of("startLine", startLine));

        result.put("locations", List.of(Map.of("physicalLocation", physicalLocation)));
        return result;
    }

    private String toSarifLevel(RiskSeverity severity) {
        if (severity == RiskSeverity.CRITICAL) {
            return "error";
        }
        if (severity == RiskSeverity.WARNING) {
            return "warning";
        }
        return "note";
    }
}
