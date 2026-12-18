package com.agenttrace.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

/**
 * Cross-Origin Resource Sharing (CORS) configuration for AgentTrace REST APIs.
 * Supports local development (Vite @ 5173, Docker @ 3000), 127.0.0.1 variants,
 * and production frontend deployments via the CORS_ALLOWED_ORIGINS environment variable.
 */
@Slf4j
@Configuration
public class WebCorsConfig implements WebMvcConfigurer {

    @Value("${agenttrace.cors.allowed-origins:http://localhost:5173,http://localhost:3000,http://127.0.0.1:5173,http://127.0.0.1:3000}")
    private String allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty() && !"*".equals(s))
                .toList();

        log.info("AgentTrace CORS initialized with allowed origins: {}", origins);

        for (String pathPattern : new String[]{"/api/audits/**", "/api/approvals/**", "/api/webhooks/github/ping"}) {
            registry.addMapping(pathPattern)
                    .allowedOriginPatterns(origins.toArray(new String[0]))
                    .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "HEAD", "PATCH")
                    .allowedHeaders("Content-Type", "Accept", "Authorization", "X-API-Key")
                    .exposedHeaders("Location")
                    .allowCredentials(true)
                    .maxAge(3600);
        }
    }
}
