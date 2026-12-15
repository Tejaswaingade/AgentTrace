package com.agenttrace.service;

import com.agenttrace.config.AgentTraceProperties;
import com.agenttrace.dto.AiAuditResponse;
import com.agenttrace.dto.AstAnalysisResult;
import com.agenttrace.dto.RiskFindingDto;
import com.agenttrace.entity.ClassModificationRecord;
import com.agenttrace.entity.RiskCategory;
import com.agenttrace.entity.RiskSeverity;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Service providing LLM-backed semantic intent validation and architectural audit,
 * with resilient offline heuristic fallback.
 */
@Slf4j
@Service
public class AiAuditService {

    private static final int MAX_DIFF_CHARS = 12000;

    private final AgentTraceProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    @Autowired
    @SuppressWarnings("deprecation")
    public AiAuditService(AgentTraceProperties properties, ObjectMapper objectMapper, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.objectMapper = objectMapper.copy()
                .configure(com.fasterxml.jackson.core.JsonParser.Feature.ALLOW_UNQUOTED_CONTROL_CHARS, true);
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(25));
        this.restClient = restClientBuilder.requestFactory(factory).build();
    }

    /**
     * Constructor allowing injection of a pre-configured RestClient (for testing).
     */
    @SuppressWarnings("deprecation")
    public AiAuditService(AgentTraceProperties properties, ObjectMapper objectMapper, RestClient restClient) {
        this.properties = properties;
        this.objectMapper = objectMapper.copy()
                .configure(com.fasterxml.jackson.core.JsonParser.Feature.ALLOW_UNQUOTED_CONTROL_CHARS, true);
        this.restClient = restClient;
    }

    /**
     * Executes semantic intent audit using the configured AI provider (Gemini / Groq),
     * automatically falling back to an offline heuristic score if the provider is unavailable.
     *
     * @param prTitle         PR Title (ticket intent)
     * @param prDescription   PR Body (detailed scope)
     * @param astResult       Phase 2 AST analysis findings
     * @param rawDiff         Unified git diff
     * @return Structured AiAuditResponse
     */
    public AiAuditResponse performAudit(String prTitle, String prDescription, AstAnalysisResult astResult, String rawDiff) {
        String provider = properties.getAi().getProvider();
        log.info("Initiating semantic intent audit via provider '{}' for PR: '{}'", provider, prTitle);

        try {
            if ("groq".equalsIgnoreCase(provider)) {
                return callGroqAi(prTitle, prDescription, astResult, rawDiff);
            } else {
                return callGeminiAi(prTitle, prDescription, astResult, rawDiff);
            }
        } catch (Exception e) {
            log.warn("AI Provider ({}) invocation failed: {}. Triggering offline heuristic fallback.", provider, e.getMessage());
            return executeOfflineHeuristicFallback(prTitle, prDescription, astResult, rawDiff);
        }
    }

    // --- Google Gemini Integration ---

    private AiAuditResponse callGeminiAi(String prTitle, String prDescription, AstAnalysisResult astResult, String rawDiff) throws Exception {
        String apiKey = properties.getAi().getGemini().getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            // Check legacy fallback
            apiKey = properties.getGemini().getApiKey();
        }

        if (apiKey == null || apiKey.isBlank() || "placeholder-gemini-api-key".equals(apiKey)) {
            log.info("Gemini API key is not configured. Using offline heuristic fallback.");
            return executeOfflineHeuristicFallback(prTitle, prDescription, astResult, rawDiff);
        }

        String model = properties.getAi().getGemini().getModel();
        String baseUrl = properties.getAi().getGemini().getBaseUrl();
        String targetUrl = String.format("%s/models/%s:generateContent?key=%s", baseUrl, model, apiKey);

        String prompt = buildPrompt(prTitle, prDescription, astResult, rawDiff);

        Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                        Map.of(
                                "role", "user",
                                "parts", List.of(Map.of("text", prompt))
                        )
                ),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "temperature", 0.2
                )
        );

        String responseString = restClient.post()
                .uri(targetUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(String.class);

        AiAuditResponse parsed = parseGeminiResponse(responseString);
        if (parsed.intentCheckAvailable() == null) {
            return new AiAuditResponse(
                    parsed.intentMatchScore(),
                    parsed.executiveSummary(),
                    parsed.findings(),
                    parsed.recommendationApproved(),
                    Boolean.TRUE,
                    parsed.requirementsChecklist()
            );
        }
        return parsed;
    }

    private AiAuditResponse parseGeminiResponse(String responseJson) throws JsonProcessingException {
        JsonNode root = objectMapper.readTree(responseJson);
        JsonNode candidates = root.path("candidates");
        if (candidates.isArray() && !candidates.isEmpty()) {
            JsonNode textNode = candidates.get(0).path("content").path("parts").get(0).path("text");
            if (!textNode.isMissingNode()) {
                String innerJson = sanitizeJson(textNode.asText());
                return objectMapper.readValue(innerJson, AiAuditResponse.class);
            }
        }
        throw new IllegalStateException("Failed to extract JSON content from Gemini response structure");
    }

    // --- Groq Cloud Integration ---

    private AiAuditResponse callGroqAi(String prTitle, String prDescription, AstAnalysisResult astResult, String rawDiff) throws Exception {
        String apiKey = properties.getAi().getGroq().getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            log.info("Groq API key is not configured. Using offline heuristic fallback.");
            return executeOfflineHeuristicFallback(prTitle, prDescription, astResult, rawDiff);
        }

        String model = properties.getAi().getGroq().getModel();
        String baseUrl = properties.getAi().getGroq().getBaseUrl();
        String targetUrl = baseUrl + "/chat/completions";

        String prompt = buildPrompt(prTitle, prDescription, astResult, rawDiff);

        Map<String, Object> requestBody = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", getSystemPromptDirective()),
                        Map.of("role", "user", "content", prompt)
                ),
                "response_format", Map.of("type", "json_object"),
                "temperature", 0.2
        );

        String responseString = restClient.post()
                .uri(targetUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(String.class);

        AiAuditResponse parsed = parseGroqResponse(responseString);
        if (parsed.intentCheckAvailable() == null) {
            return new AiAuditResponse(
                    parsed.intentMatchScore(),
                    parsed.executiveSummary(),
                    parsed.findings(),
                    parsed.recommendationApproved(),
                    Boolean.TRUE,
                    parsed.requirementsChecklist()
            );
        }
        return parsed;
    }

    private AiAuditResponse parseGroqResponse(String responseJson) throws JsonProcessingException {
        JsonNode root = objectMapper.readTree(responseJson);
        JsonNode choices = root.path("choices");
        if (choices.isArray() && !choices.isEmpty()) {
            JsonNode contentNode = choices.get(0).path("message").path("content");
            if (!contentNode.isMissingNode()) {
                String innerJson = sanitizeJson(contentNode.asText());
                return objectMapper.readValue(innerJson, AiAuditResponse.class);
            }
        }
        throw new IllegalStateException("Failed to extract JSON content from Groq response structure");
    }

    private String sanitizeJson(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```json")) {
            trimmed = trimmed.substring(7);
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3);
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }

    // --- Prompt Engineering ---

    private String getSystemPromptDirective() {
        return """
            You are a battle-hardened Staff Software Architect and Security Auditor auditing a Pull Request.
            Zero tolerance for fluff or style nitpicks. Focus strictly on intent integrity, security regressions, and scope creep.

            EVALUATION RULES:
            1. Scope & Intent: Compare stated ticket scope against modified diff lines. If files or business logic outside scope were altered, penalize intentMatchScore heavily (category: UNREQUESTED_SCOPE_CREEP).
            2. Defensive Boundaries: Flag removed @Transactional, stripped @PreAuthorize/@Secured authorization, or removed null-checks as critical risks (category: DROPPED_ERROR_BOUNDARY or ARCHITECTURAL_VIOLATION).
            3. API & Dependency Integrity: Flag unknown third-party calls or phantom/hallucinated APIs (category: PHANTOM_API).

            Output strictly in valid JSON matching the specified schema.
            """;
    }

    private String buildPrompt(String prTitle, String prDescription, AstAnalysisResult astResult, String rawDiff) {
        String condensedDiff = condenseDiff(rawDiff);
        String astSummary = (astResult != null) ? astResult.summary() : "No AST findings";

        return String.format("""
            %s

            === PULL REQUEST DETAILS ===
            Title: %s
            Description: %s

            === AST BLAST RADIUS ANALYSIS ===
            %s

            === GIT UNIFIED DIFF ===
            %s

            === OUTPUT JSON SCHEMA ===
            Respond with ONLY a valid JSON object matching this exact structure:
            {
              "intentMatchScore": <integer 0-100>,
              "executiveSummary": "<3-4 crisp bullet points detailing architectural blast radius and integrity assessment>",
              "findings": [
                {
                  "severity": "<CRITICAL | WARNING | INFO>",
                  "category": "<UNREQUESTED_SCOPE_CREEP | DROPPED_ERROR_BOUNDARY | PHANTOM_API | ARCHITECTURAL_VIOLATION>",
                  "filePath": "<file path or empty>",
                  "lineNumber": <integer or null>,
                  "description": "<concise risk explanation>",
                  "codeSnippet": "<relevant code snippet or null>"
                }
              ],
              "requirementsChecklist": ["[x] <verified ticket requirement>", "[ ] <missing or risky requirement>"],
              "recommendationApproved": <boolean: true if no CRITICAL findings and intentMatchScore >= 70, otherwise false>
            }
            """,
                getSystemPromptDirective(),
                prTitle,
                (prDescription != null && !prDescription.isBlank()) ? prDescription : "No description provided.",
                astSummary,
                condensedDiff
        );
    }

    private String condenseDiff(String rawDiff) {
        if (rawDiff == null || rawDiff.isBlank()) {
            return "No diff content.";
        }
        if (rawDiff.length() <= MAX_DIFF_CHARS) {
            return rawDiff;
        }
        return rawDiff.substring(0, MAX_DIFF_CHARS) + "\n... [Diff truncated for token boundary optimization]";
    }

    // --- Offline Heuristic Fallback Engine ---

    /**
     * Computes an offline heuristic audit response based on AST analysis and diff inspection,
     * ensuring the pipeline is completely resilient even without AI API availability.
     */
    public AiAuditResponse executeOfflineHeuristicFallback(String prTitle, String prDescription, AstAnalysisResult astResult, String rawDiff) {
        int score = 100;
        List<RiskFindingDto> findings = new ArrayList<>();

        if (astResult != null && astResult.modifications() != null) {
            for (ClassModificationRecord mod : astResult.modifications()) {
                // Penalize dropped critical annotations heavily
                for (String ann : mod.getDroppedAnnotations()) {
                    score -= 25;
                    findings.add(RiskFindingDto.builder()
                            .severity(RiskSeverity.CRITICAL)
                            .category(RiskCategory.ARCHITECTURAL_VIOLATION)
                            .filePath(mod.getFilePath())
                            .description(String.format("Critical annotation '%s' was stripped from %s", ann, mod.getClassName()))
                            .codeSnippet("- " + ann)
                            .build());
                }

                // Penalize dropped null checks
                if (mod.getDroppedNullChecksCount() > 0) {
                    int penalty = Math.min(30, mod.getDroppedNullChecksCount() * 10);
                    score -= penalty;
                    findings.add(RiskFindingDto.builder()
                            .severity(RiskSeverity.WARNING)
                            .category(RiskCategory.DROPPED_ERROR_BOUNDARY)
                            .filePath(mod.getFilePath())
                            .description(String.format("Removed %d defensive null check(s) in %s", mod.getDroppedNullChecksCount(), mod.getClassName()))
                            .codeSnippet("Removed null validations")
                            .build());
                }
            }
        }

        // Scope check: if diff touches configuration / security files unexpectedly
        if (rawDiff != null && (rawDiff.contains("SecurityConfig") || rawDiff.contains("pom.xml") || rawDiff.contains("application.yml"))) {
            if (prTitle != null && !prTitle.toLowerCase().contains("security") && !prTitle.toLowerCase().contains("config") && !prTitle.toLowerCase().contains("dependency")) {
                score -= 15;
                findings.add(RiskFindingDto.builder()
                        .severity(RiskSeverity.WARNING)
                        .category(RiskCategory.UNREQUESTED_SCOPE_CREEP)
                        .description("Modified critical security or project configuration files outside stated PR intent")
                        .build());
            }
        }

        score = Math.max(0, Math.min(100, score));
        boolean hasCritical = findings.stream().anyMatch(f -> f.severity() == RiskSeverity.CRITICAL);
        boolean approved = (score >= 70) && !hasCritical;

        String summary = String.format("""
            • Heuristic Audit (Offline fallback activated: AI API unreachable or unconfigured).
            • Stated Intent: %s.
            • Blast Radius: %d modified class(es) inspected, %d risk finding(s) flagged.
            • Recommendation: %s.""",
                prTitle,
                (astResult != null && astResult.modifications() != null) ? astResult.modifications().size() : 0,
                findings.size(),
                approved ? "APPROVED (Within acceptable risk tolerance)" : "BLOCKED (Critical architectural or security boundary risks flagged)"
        );

        return AiAuditResponse.builder()
                .intentMatchScore(score)
                .executiveSummary(summary)
                .findings(findings)
                .recommendationApproved(approved)
                .intentCheckAvailable(Boolean.FALSE)
                .build();
    }
}
