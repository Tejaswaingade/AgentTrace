package com.agenttrace.security;

import java.util.regex.Pattern;

/**
 * Validates GitHub repository identifiers and actor usernames before interpolating into URLs or logs.
 */
public final class GitHubIdentifierValidator {

    private static final Pattern REPO_FULL_NAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$");
    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9-]+(?:\\[bot\\])?$");

    private GitHubIdentifierValidator() {
    }

    public static boolean isValidRepositoryFullName(String repositoryFullName) {
        if (repositoryFullName == null || repositoryFullName.length() > 200) {
            return false;
        }
        if (repositoryFullName.contains("..") || repositoryFullName.startsWith("/") || repositoryFullName.endsWith("/")) {
            return false;
        }
        return REPO_FULL_NAME_PATTERN.matcher(repositoryFullName).matches();
    }

    public static boolean isValidUsername(String username) {
        if (username == null || username.isBlank() || username.length() > 64) {
            return false;
        }
        return USERNAME_PATTERN.matcher(username).matches();
    }

    public static String sanitizeLogValue(String value) {
        if (value == null) {
            return "null";
        }
        String sanitized = value.replace('\r', '_').replace('\n', '_').replace('\t', '_');
        return sanitized.length() > 200 ? sanitized.substring(0, 200) + "..." : sanitized;
    }
}
