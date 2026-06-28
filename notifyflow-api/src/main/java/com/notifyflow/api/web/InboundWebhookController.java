package com.notifyflow.api.web;

import com.notifyflow.api.infrastructure.inbound.InboundAdapterRegistry;
import com.notifyflow.api.infrastructure.inbound.InboundWebhookAdapter;
import com.notifyflow.api.infrastructure.inbound.InvalidSignatureException;
import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.TenantId;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/inbound")
public class InboundWebhookController {

    private static final Logger log = LoggerFactory.getLogger(InboundWebhookController.class);

    private final InboundAdapterRegistry adapterRegistry;
    private final KafkaTemplate<String, DomainEventEnvelope> kafkaTemplate;

    public InboundWebhookController(InboundAdapterRegistry adapterRegistry,
                                      KafkaTemplate<String, DomainEventEnvelope> kafkaTemplate) {
        this.adapterRegistry = adapterRegistry;
        this.kafkaTemplate = kafkaTemplate;
    }

    @PostMapping("/{platform}")
    public ResponseEntity<Map<String, String>> handle(
            @PathVariable String platform,
            HttpServletRequest request) {
        String traceId = MDC.get("traceId");
        if (traceId == null) {
            traceId = UUID.randomUUID().toString();
        }
        String tenantIdStr = MDC.get("tenantId");
        if (tenantIdStr == null || "unknown".equals(tenantIdStr)) {
            return ResponseEntity.status(401).body(Map.of("error", "UNAUTHORIZED"));
        }

        InboundWebhookAdapter adapter;
        try {
            adapter = adapterRegistry.get(platform);
        } catch (Exception e) {
            return ResponseEntity.status(404).body(Map.of("error", "Unknown platform: " + platform));
        }

        try {
            String rawBody = readBody(request);
            String signatureHeader = getSignatureHeader(platform, request);

            // Get source config from DB
            Map<String, Object> sourceConfig = Map.of();

            boolean valid = adapter.verifySignature(rawBody, signatureHeader, getSecret(platform));
            if (!valid) {
                log.warn("Invalid signature for platform={}", platform);
                return ResponseEntity.status(401).body(Map.of("error", "Invalid signature"));
            }

            DomainEventEnvelope envelope = adapter.normalize(rawBody,
                    TenantId.fromString(tenantIdStr), traceId, sourceConfig);

            kafkaTemplate.send("domain.events", tenantIdStr, envelope);

            log.info("Inbound webhook accepted — platform={} eventType={}", platform, envelope.eventType());
            return ResponseEntity.ok(Map.of("status", "ACCEPTED", "eventId", envelope.eventId()));

        } catch (InvalidSignatureException e) {
            return ResponseEntity.status(401).body(Map.of("error", "Invalid signature"));
        } catch (Exception e) {
            log.error("Inbound webhook error — platform={}", platform, e);
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    private String readBody(HttpServletRequest request) throws Exception {
        try (BufferedReader reader = request.getReader()) {
            return reader.lines().collect(Collectors.joining());
        }
    }

    private String getSignatureHeader(String platform, HttpServletRequest request) {
        return switch (platform) {
            case "stripe" -> request.getHeader("Stripe-Signature");
            case "github" -> request.getHeader("X-Hub-Signature-256");
            default -> request.getHeader("X-Signature");
        };
    }

    private String getSecret(String platform) {
        // ponytail: stub — read from inbound_sources.config in production
        return "whsec_test_secret_key_12345";
    }
}
