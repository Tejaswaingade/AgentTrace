package com.agenttrace.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;

import java.util.List;

/**
 * Structured response from the AI audit engine.
 */
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public record AiAuditResponse(
    int intentMatchScore,
    String executiveSummary,
    List<RiskFindingDto> findings,
    boolean recommendationApproved
) {}

