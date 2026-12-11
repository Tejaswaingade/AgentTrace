package com.agenttrace.cli.format;

import com.agenttrace.core.model.Tier1AuditReport;

/**
 * Formats a {@link Tier1AuditReport} into a specific CLI output representation.
 */
public interface ReportFormatter {
    String format(Tier1AuditReport report);
}
