package com.agenttrace.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GitHubWebhookSecurityService Tests")
class GitHubWebhookSecurityServiceTest {

    private static final String SAMPLE_SECRET = "my-secure-webhook-secret-token-12345";
    private GitHubWebhookSecurityService securityService;

    @BeforeEach
    void setUp() {
        securityService = new GitHubWebhookSecurityService(SAMPLE_SECRET);
    }

    @Test
    @DisplayName("Should successfully verify a valid HMAC-SHA256 signature matching sample secret")
    void shouldVerifyValidSignatureSuccessfully() {
        byte[] payload = "{\"action\":\"opened\",\"number\":42}".getBytes(StandardCharsets.UTF_8);
        String validSignature = securityService.computeSignature(payload);

        assertThat(validSignature).startsWith("sha256=");

        boolean result = securityService.verifySignature(payload, validSignature);
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should fail verification when payload has been tampered with")
    void shouldFailVerificationWhenPayloadIsTampered() {
        byte[] originalPayload = "{\"action\":\"opened\",\"number\":42}".getBytes(StandardCharsets.UTF_8);
        byte[] tamperedPayload = "{\"action\":\"opened\",\"number\":43}".getBytes(StandardCharsets.UTF_8);

        String signatureForOriginal = securityService.computeSignature(originalPayload);

        boolean result = securityService.verifySignature(tamperedPayload, signatureForOriginal);
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("Should fail verification when signature header is missing or blank")
    void shouldFailVerificationWhenSignatureHeaderIsMissing() {
        byte[] payload = "{\"action\":\"opened\"}".getBytes(StandardCharsets.UTF_8);

        assertThat(securityService.verifySignature(payload, null)).isFalse();
        assertThat(securityService.verifySignature(payload, "")).isFalse();
        assertThat(securityService.verifySignature(payload, "   ")).isFalse();
    }

    @Test
    @DisplayName("Should fail verification when payload is null")
    void shouldFailVerificationWhenPayloadIsNull() {
        String signature = "sha256=1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef";
        assertThat(securityService.verifySignature(null, signature)).isFalse();
    }

    @Test
    @DisplayName("Should fail verification when signature header does not have 'sha256=' prefix")
    void shouldFailVerificationWhenHeaderPrefixIsMissing() {
        byte[] payload = "{\"action\":\"opened\"}".getBytes(StandardCharsets.UTF_8);
        String validSignature = securityService.computeSignature(payload);
        String rawHexWithoutPrefix = validSignature.substring("sha256=".length());

        assertThat(securityService.verifySignature(payload, rawHexWithoutPrefix)).isFalse();
        assertThat(securityService.verifySignature(payload, "sha1=" + rawHexWithoutPrefix)).isFalse();
    }

    @Test
    @DisplayName("Should fail verification gracefully when signature header contains malformed hex")
    void shouldFailVerificationWhenHexIsMalformed() {
        byte[] payload = "{\"action\":\"opened\"}".getBytes(StandardCharsets.UTF_8);

        assertThat(securityService.verifySignature(payload, "sha256=not-a-valid-hex-digest")).isFalse();
        assertThat(securityService.verifySignature(payload, "sha256=abc")).isFalse(); // odd length
    }

    @Test
    @DisplayName("Should fail verification when service is configured with null or empty secret")
    void shouldFailVerificationWhenSecretIsBlankOrNull() {
        GitHubWebhookSecurityService serviceWithBlankSecret = new GitHubWebhookSecurityService("");
        byte[] payload = "{\"action\":\"opened\"}".getBytes(StandardCharsets.UTF_8);
        String dummySignature = "sha256=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

        assertThat(serviceWithBlankSecret.verifySignature(payload, dummySignature)).isFalse();

        GitHubWebhookSecurityService serviceWithNullSecret = new GitHubWebhookSecurityService(null);
        assertThat(serviceWithNullSecret.verifySignature(payload, dummySignature)).isFalse();
    }

    @Test
    @DisplayName("Static computeSignature should match instance computeSignature")
    void shouldMatchStaticAndInstanceComputeSignature() {
        byte[] payload = "hello world".getBytes(StandardCharsets.UTF_8);
        String instanceSig = securityService.computeSignature(payload);
        String staticSig = GitHubWebhookSecurityService.computeSignature(payload, SAMPLE_SECRET);

        assertThat(instanceSig).isEqualTo(staticSig);
    }
}

