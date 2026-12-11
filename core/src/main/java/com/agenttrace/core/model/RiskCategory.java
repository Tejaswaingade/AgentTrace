package com.agenttrace.core.model;

/**
 * Category of a rule finding produced by AgentTrace.
 */
public enum RiskCategory {
    UNREQUESTED_SCOPE_CREEP,
    DROPPED_ERROR_BOUNDARY,
    PHANTOM_API,
    ARCHITECTURAL_VIOLATION
}
