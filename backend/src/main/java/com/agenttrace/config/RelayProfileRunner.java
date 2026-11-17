package com.agenttrace.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Runner activated when the Spring profile 'relay' is enabled:
 * (e.g. via --spring.profiles.active=relay or SPRING_PROFILES_ACTIVE=relay).
 * Sets up diagnostic logging and instructions for Smee.io / Ngrok live relay testing.
 */
@Slf4j
@Component
@Profile("relay")
public class RelayProfileRunner implements CommandLineRunner {

    @Value("${agenttrace.relay.smee-url:https://smee.io/agenttrace-demo}")
    private String smeeUrl;

    @Value("${server.port:8080}")
    private int serverPort;

    @Override
    public void run(String... args) {
        log.info("""
            
            ========================================================================
            🚀 AGENTTRACE LIVE WEBHOOK RELAY RUNNER ACTIVE (Profile: 'relay')
            ========================================================================
            AgentTrace is running in local relay gateway mode.
            Local Webhook Ingress : http://localhost:{}/api/webhooks/github
            Health / Ping Probe   : http://localhost:{}/api/webhooks/github/ping
            
            To forward live GitHub Pull Requests to this machine without public IP:
            1. Open or create a Smee channel: {}
            2. Run in a terminal:
               npx smee-client --url {} --target http://localhost:{}/api/webhooks/github
            3. Set Payload URL in your GitHub repo Webhook settings to your Smee URL.
            ========================================================================
            """,
            serverPort, serverPort, smeeUrl, smeeUrl, serverPort);
    }
}
