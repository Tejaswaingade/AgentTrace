package com.agenttrace.cli;

import com.agenttrace.core.model.ChangeType;
import com.agenttrace.core.model.DiffFileChunk;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads changed Java and Spring configuration files between two git revisions
 * using local git commands (no remote API calls or database required).
 */
public class GitDiffLoader {

    public List<DiffFileChunk> loadChanges(Path repoDir, String baseRef, String headRef) throws IOException, InterruptedException {
        String nameStatusOutput = runGit(repoDir, true, "diff", "--name-status", baseRef, headRef);
        List<DiffFileChunk> chunks = new ArrayList<>();

        if (nameStatusOutput.isBlank()) {
            return chunks;
        }

        for (String rawLine : nameStatusOutput.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\t");
            if (parts.length < 2) {
                continue;
            }

            String statusCode = parts[0];
            String oldPath;
            String newPath;
            ChangeType changeType;

            if (statusCode.startsWith("R") && parts.length >= 3) {
                changeType = ChangeType.MODIFIED;
                oldPath = parts[1];
                newPath = parts[2];
            } else if (statusCode.startsWith("A")) {
                changeType = ChangeType.ADDED;
                oldPath = null;
                newPath = parts[1];
            } else if (statusCode.startsWith("D")) {
                changeType = ChangeType.DELETED;
                oldPath = parts[1];
                newPath = parts[1];
            } else {
                changeType = ChangeType.MODIFIED;
                oldPath = parts[1];
                newPath = parts[1];
            }

            if (!isRelevantFile(newPath)) {
                continue;
            }

            String baseContent = (changeType == ChangeType.ADDED || oldPath == null)
                    ? ""
                    : runGitOptional(repoDir, "show", baseRef + ":" + oldPath);
            String headContent = (changeType == ChangeType.DELETED)
                    ? ""
                    : runGitOptional(repoDir, "show", headRef + ":" + newPath);

            chunks.add(new DiffFileChunk(newPath, changeType, baseContent, headContent));
        }

        return chunks;
    }

    private boolean isRelevantFile(String path) {
        if (path == null) {
            return false;
        }
        String lower = path.toLowerCase();
        return lower.endsWith(".java")
                || lower.endsWith("application.yml")
                || lower.endsWith("application.yaml")
                || lower.endsWith("application.properties")
                || lower.contains("/application-");
    }

    private String runGitOptional(Path repoDir, String... args) throws IOException, InterruptedException {
        try {
            return runGit(repoDir, false, args);
        } catch (IOException ignored) {
            return "";
        }
    }

    private String runGit(Path repoDir, boolean failOnError, String... args) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.add("-C");
        command.add(repoDir.toAbsolutePath().toString());
        for (String arg : args) {
            command.add(arg);
        }

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(false);
        Process process = pb.start();

        byte[] stdout = process.getInputStream().readAllBytes();
        byte[] stderr = process.getErrorStream().readAllBytes();
        int exit = process.waitFor();

        if (exit != 0) {
            String errMsg = new String(stderr, StandardCharsets.UTF_8).trim();
            if (failOnError) {
                throw new IOException("git " + String.join(" ", args) + " failed (exit " + exit + "): " + errMsg);
            }
            throw new IOException(errMsg);
        }
        return new String(stdout, StandardCharsets.UTF_8);
    }
}
