package com.agenttrace.security;

import com.agenttrace.config.AgentTraceProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Protects dashboard/admin REST endpoints with an optional API key ({@code agenttrace.security.api-key}).
 * GitHub webhooks remain protected via HMAC-SHA256 verification.
 */
@Component
public class ApiSecurityFilter extends OncePerRequestFilter {

    private final AgentTraceProperties properties;
    private final Environment environment;

    public ApiSecurityFilter(AgentTraceProperties properties, Environment environment) {
        this.properties = properties;
        this.environment = environment;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        return path == null || !path.startsWith("/api/") || path.startsWith("/api/webhooks/github");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String configuredKey = properties.getSecurity().getApiKey();
        String path = request.getRequestURI();
        boolean isProd = environment != null && environment.acceptsProfiles(Profiles.of("prod"));
        boolean isDemoRoute = "/api/audits/seed".equals(path) || "/api/audits/simulate".equals(path);

        if (isProd && isDemoRoute && (configuredKey == null || configuredKey.isBlank())) {
            writeJsonError(response, HttpStatus.FORBIDDEN,
                    "Demo endpoints require AGENTTRACE_API_KEY in production.");
            return;
        }

        if (configuredKey == null || configuredKey.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        String provided = request.getHeader("X-API-Key");
        if (provided == null || provided.isBlank()) {
            String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (authHeader != null && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
                provided = authHeader.substring(7).trim();
            }
        }

        if (provided == null || provided.isBlank() || !constantTimeEquals(configuredKey, provided)) {
            writeJsonError(response, HttpStatus.UNAUTHORIZED,
                    "Missing or invalid API key for protected AgentTrace endpoint.");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static void writeJsonError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"" + message.replace("\"", "\\\"") + "\"}");
    }
}
