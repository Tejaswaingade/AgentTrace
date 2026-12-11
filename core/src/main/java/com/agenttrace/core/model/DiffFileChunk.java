package com.agenttrace.core.model;

/**
 * Per-file change representation comparing base and head content (full source or unified delta).
 */
public record DiffFileChunk(
        String filePath,
        ChangeType changeType,
        String oldContent,
        String newContent
) {
    public boolean isJavaFile() {
        return filePath != null && filePath.endsWith(".java");
    }

    public boolean isConfigFile() {
        if (filePath == null) {
            return false;
        }
        String lower = filePath.toLowerCase();
        return lower.endsWith("application.yml")
                || lower.endsWith("application.yaml")
                || lower.endsWith("application.properties")
                || lower.contains("/application-");
    }
}
