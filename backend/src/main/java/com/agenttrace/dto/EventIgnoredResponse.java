package com.agenttrace.dto;

/**
 * Response returned when a webhook event or action is gracefully ignored.
 */
public record EventIgnoredResponse(
    String event,
    String action,
    String message
) {}

