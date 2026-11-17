package com.agenttrace.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Service responsible for validating GitHub webhook payloads against HMAC-SHA256 signatures.
 */
@Slf4j
@Service
public class GitHubWebhookSecurityService {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final String SIGNATURE_PREFIX = "sha256=";

    private final String webhookSecret;

    public GitHubWebhookSecurityService(@Value("${agenttrace.github.webhook-secret:}") String webhookSecret) {
        this.webhookSecret = webhookSecret;
        if (webhookSecret == null || webhookSecret.isBlank()) {
            log.warn("GitHub webhook secret is not configured or is empty. Webhook signature verification will fail.");
        }
    }

    /**
     * Checks whether a valid webhook secret has been configured.
     *
     * @return true if secret is configured and not blank
     */
    public boolean isSecretConfigured() {
        return this.webhookSecret != null && !this.webhookSecret.isBlank();
    }

    /**
     * Verifies GitHub's X-Hub-Signature-256 header against the incoming request payload.
     *
     * @param payload         Raw request payload bytes
     * @param signatureHeader Value of the X-Hub-Signature-256 header
     * @return true if signature is authentic, false otherwise
     */
    public boolean verifySignature(byte[] payload, String signatureHeader) {
        if (payload == null) {
            log.debug("Webhook signature verification failed: Payload is null");
            return false;
        }

        if (signatureHeader == null || signatureHeader.isBlank()) {
            log.debug("Webhook signature verification failed: Signature header is missing or blank");
            return false;
        }

        if (!signatureHeader.startsWith(SIGNATURE_PREFIX)) {
            log.debug("Webhook signature verification failed: Signature header does not start with '{}'", SIGNATURE_PREFIX);
            return false;
        }

        if (webhookSecret == null || webhookSecret.isBlank()) {
            log.warn("Webhook signature verification failed: Webhook secret is not configured");
            return false;
        }

        try {
            String hexSignature = signatureHeader.substring(SIGNATURE_PREFIX.length()).trim();
            byte[] providedSignatureBytes = HexFormat.of().parseHex(hexSignature);

            Mac mac = Mac.getInstance(HMAC_SHA256); 
            SecretKeySpec secretKeySpec = new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
            mac.init(secretKeySpec);
            byte[] computedHash = mac.doFinal(payload);

            boolean isValid = MessageDigest.isEqual(computedHash, providedSignatureBytes);
            if (!isValid) {
                log.debug("Webhook signature verification failed: Digest mismatch");
            }
            return isValid;
        } catch (IllegalArgumentException e) { 
            log.debug("Webhook signature verification failed: Malformed hex in signature header: {}", e.getMessage());
            return false;
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            log.error("Crypto error during webhook signature verification: {}", e.getMessage(), e);
            return false;
        } catch (Exception e) {
            log.error("Unexpected error during webhook signature verification: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * Helper method to compute a GitHub HMAC-SHA256 signature for testing and verification with configured secret.
     *
     * @param payload Raw request payload bytes
     * @return Signature formatted as 'sha256=<hex_digest>'
     */
    public String computeSignature(byte[] payload) {
        return computeSignature(payload, this.webhookSecret);
    }

    /**
     * Helper method to compute a GitHub HMAC-SHA256 signature with an explicit secret.
     *
     * @param payload Raw request payload bytes
     * @param secret  The secret key
     * @return Signature formatted as 'sha256=<hex_digest>'
     */ 
    public static String computeSignature(byte[] payload, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            SecretKeySpec secretKeySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
            mac.init(secretKeySpec);
            byte[] hash = mac.doFinal(payload);
            return SIGNATURE_PREFIX + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Failed to calculate HMAC-SHA256 signature", e);
        }
    }
}

