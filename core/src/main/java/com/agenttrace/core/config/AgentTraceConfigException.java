package com.agenttrace.core.config;

/**
 * Thrown when a repository {@code .agenttrace.yml} configuration fails parsing or validation.
 */
public class AgentTraceConfigException extends RuntimeException {
    public AgentTraceConfigException(String message) {
        super(message);
    }

    public AgentTraceConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}
