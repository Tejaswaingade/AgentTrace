package com.agenttrace;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Main entry point for AgentTrace - AI Pull-Request Blast Radius & Integrity Auditor.
 */
@SpringBootApplication
@EnableAsync
@ConfigurationPropertiesScan
public class AgentTraceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgentTraceApplication.class, args);
    }
}

