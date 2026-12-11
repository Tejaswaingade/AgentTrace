package com.agenttrace.dto;

import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;

/**
 * DTO representing an individual risk finding within the AI audit response.
 */
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public record RiskFindingDto(
    String ruleId,
    RiskSeverity severity,
    RiskCategory category,
    String filePath,
    Integer lineNumber,
    String description,
    String codeSnippet
) {
    public RiskFindingDto(
            RiskSeverity severity,
            RiskCategory category,
            String filePath,
            Integer lineNumber,
            String description,
            String codeSnippet) {
        this(null, severity, category, filePath, lineNumber, description, codeSnippet);
    }
}
