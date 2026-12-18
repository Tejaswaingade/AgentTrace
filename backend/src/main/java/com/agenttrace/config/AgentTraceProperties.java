package com.agenttrace.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for AgentTrace.
 */
@ConfigurationProperties(prefix = "agenttrace")
@Getter
@Setter
public class AgentTraceProperties {

    private Github github = new Github();
    private Gemini gemini = new Gemini();
    private Ai ai = new Ai();
    private Security security = new Security();
    private String dashboardUrl = "http://localhost:5173";

    @Getter
    @Setter
    public static class Security {
        /**
         * Optional API key protecting /api/audits/** and /api/approvals/** endpoints.
         */
        private String apiKey = "";
    }

    @Getter
    @Setter
    public static class Github {
        /**
         * GitHub Webhook secret used to compute and verify HMAC-SHA256 signatures.
         */
        private String webhookSecret = "agenttrace-development-secret";

        /**
         * GitHub Personal Access Token for authenticated GitHub API and diff requests.
         */
        private String token = "";

        /**
         * Base URL for GitHub REST API (defaults to https://api.github.com).
         */
        private String apiBaseUrl = "https://api.github.com";
    }

    @Getter
    @Setter
    public static class Gemini {
        /**
         * API key for Google Gemini model calls (legacy / fallback location).
         */
        private String apiKey = "placeholder-gemini-api-key";
    }

    @Getter
    @Setter
    public static class Ai {
        /**
         * Active AI provider: "gemini" or "groq".
         */
        private String provider = "gemini";

        private GeminiConfig gemini = new GeminiConfig();
        private GroqConfig groq = new GroqConfig();
    }

    @Getter
    @Setter
    public static class GeminiConfig {
        private String apiKey = "";
        private String model = "gemini-1.5-flash";
        private String baseUrl = "https://generativelanguage.googleapis.com/v1beta";
    }

    @Getter
    @Setter
    public static class GroqConfig {
        private String apiKey = "";
        private String model = "llama-3.3-70b-versatile";
        private String baseUrl = "https://api.groq.com/openai/v1";
    }
}
