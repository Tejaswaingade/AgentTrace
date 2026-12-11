package com.agenttrace.cli.format;

import com.agenttrace.core.model.Tier1AuditReport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Structured JSON formatter for programmatic consumption.
 */
public class JsonReportFormatter implements ReportFormatter {

    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    @Override
    public String format(Tier1AuditReport report) {
        try {
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("baseRef", report.baseRef());
            root.put("headRef", report.headRef());
            root.put("filesAnalyzed", report.filesAnalyzed());
            root.put("findingsCount", report.totalFlaggedRisks());
            root.put("summary", report.summary());
            root.put("modifications", report.modifications());
            root.put("findings", report.findings());
            return mapper.writeValueAsString(root) + "\n";
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize JSON report", e);
        }
    }
}
