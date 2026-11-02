package com.agenttrace.dto;

import com.agenttrace.entity.ChangeType;
import lombok.Builder;

/**
 * Representation of a per-file diff chunk parsed from a multi-file unified git diff.
 */
@Builder
public record DiffFileChunk(
    String filePath,
    ChangeType changeType,
    String oldContentDelta,
    String newContentDelta
) {
    /**
     * Checks if this diff chunk corresponds to a Java source file.
     *
     * @return true if the file path ends with .java
     */
    public boolean isJavaFile() {
        return filePath != null && filePath.endsWith(".java");
    }
}

