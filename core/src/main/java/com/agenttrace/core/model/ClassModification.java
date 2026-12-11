package com.agenttrace.core.model;

import java.util.List;

/**
 * AST structural summary for a single Java source file.
 */
public record ClassModification(
        String className,
        String packageName,
        String filePath,
        ChangeType changeType,
        List<String> modifiedMethods,
        List<String> droppedAnnotations,
        int droppedNullChecksCount
) {
}
