package com.agenttrace.core.parser;

import com.agenttrace.core.model.ChangeType;
import com.agenttrace.core.model.DiffFileChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Parses multi-file unified git diffs into per-file {@link DiffFileChunk} entries.
 */
public class UnifiedDiffParser {

    private static final Logger log = LoggerFactory.getLogger(UnifiedDiffParser.class);

    public List<DiffFileChunk> parse(String rawDiff) {
        if (rawDiff == null || rawDiff.isBlank()) {
            return Collections.emptyList();
        }

        List<DiffFileChunk> chunks = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new StringReader(rawDiff))) {
            String line;
            String currentFilePath = null;
            ChangeType currentChangeType = ChangeType.MODIFIED;
            StringBuilder oldContentBuilder = new StringBuilder();
            StringBuilder newContentBuilder = new StringBuilder();
            boolean inHunk = false;

            while ((line = reader.readLine()) != null) {
                if (line.startsWith("diff --git ")) {
                    if (currentFilePath != null) {
                        chunks.add(new DiffFileChunk(
                                currentFilePath,
                                currentChangeType,
                                oldContentBuilder.toString(),
                                newContentBuilder.toString()
                        ));
                    }

                    currentFilePath = extractFilePath(line);
                    currentChangeType = ChangeType.MODIFIED;
                    oldContentBuilder = new StringBuilder();
                    newContentBuilder = new StringBuilder();
                    inHunk = false;
                } else if (line.startsWith("new file mode")) {
                    currentChangeType = ChangeType.ADDED;
                } else if (line.startsWith("deleted file mode")) {
                    currentChangeType = ChangeType.DELETED;
                } else if (line.startsWith("--- ")) {
                    if (line.contains("/dev/null")) {
                        currentChangeType = ChangeType.ADDED;
                    }
                } else if (line.startsWith("+++ ")) {
                    if (line.contains("/dev/null")) {
                        currentChangeType = ChangeType.DELETED;
                    } else if (line.length() > 6) {
                        String bPath = line.substring(4).trim();
                        if (bPath.startsWith("b/")) {
                            currentFilePath = bPath.substring(2);
                        }
                    }
                } else if (line.startsWith("@@")) {
                    inHunk = true;
                } else if (inHunk) {
                    if (line.startsWith("+")) {
                        newContentBuilder.append(line.substring(1)).append("\n");
                    } else if (line.startsWith("-")) {
                        oldContentBuilder.append(line.substring(1)).append("\n");
                    } else if (line.startsWith(" ")) {
                        String contextLine = line.substring(1);
                        oldContentBuilder.append(contextLine).append("\n");
                        newContentBuilder.append(contextLine).append("\n");
                    }
                }
            }

            if (currentFilePath != null) {
                chunks.add(new DiffFileChunk(
                        currentFilePath,
                        currentChangeType,
                        oldContentBuilder.toString(),
                        newContentBuilder.toString()
                ));
            }
        } catch (IOException e) {
            log.error("Error parsing unified git diff: {}", e.getMessage(), e);
        }

        return chunks;
    }

    private String extractFilePath(String diffGitLine) {
        String[] parts = diffGitLine.split(" ");
        if (parts.length >= 4) {
            String bPath = parts[3];
            if (bPath.startsWith("b/")) {
                return bPath.substring(2);
            }
            return bPath;
        }
        return "unknown/file";
    }
}
