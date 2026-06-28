package com.notifyflow.api.infrastructure.inbound;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.TenantId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;

@Component
public class StripeInboundAdapter implements InboundWebhookAdapter {

    private static final Logger log = LoggerFactory.getLogger(StripeInboundAdapter.class);

    private static final Map<String, String> EVENT_TYPE_MAPPING = Map.ofEntries(
            Map.entry("payment_intent.payment_failed", "payment.failed"),
            Map.entry("customer.subscription.deleted", "subscription.cancelled"),
            Map.entry("customer.subscription.updated", "subscription.updated"),
            Map.entry("invoice.payment_failed", "invoice.payment_failed"),
            Map.entry("invoice.payment_succeeded", "invoice.paid")
    );

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String platform() {
        return "stripe";
    }

    @Override
    public boolean verifySignature(String rawBody, String signatureHeader, String secret) {
        if (rawBody == null || signatureHeader == null || secret == null) {
            return false;
        }

        try {
            String[] parts = signatureHeader.split(",");
            String timestamp = null;
            String signatureV1 = null;

            for (String part : parts) {
                String trimmed = part.trim();
                if (trimmed.startsWith("t=")) {
                    timestamp = trimmed.substring(2);
                } else if (trimmed.startsWith("v1=")) {
                    signatureV1 = trimmed.substring(3);
                }
            }

            if (timestamp == null || signatureV1 == null) {
                log.warn("Invalid Stripe-Signature header format: missing t= or v1=");
                return false;
            }

            String payload = timestamp + "." + rawBody;

            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] computedSig = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));

            String computedHex = HexFormat.of().formatHex(computedSig);

            return MessageDigest.isEqual(computedHex.getBytes(StandardCharsets.UTF_8),
                    signatureV1.getBytes(StandardCharsets.UTF_8));

        } catch (Exception e) {
            log.warn("Failed to verify Stripe signature", e);
            return false;
        }
    }

    @Override
    public DomainEventEnvelope normalize(String rawBody, TenantId tenantId, String traceId, Map<String, Object> sourceConfig) {
        try {
            Map<String, Object> rawEvent = objectMapper.readValue(rawBody, new TypeReference<>() {});
            String stripeEventId = (String) rawEvent.get("id");
            String rawType = (String) rawEvent.get("type");
            long created = rawEvent.get("created") instanceof Number num ? num.longValue() : Instant.now().getEpochSecond();

            String normalizedType = EVENT_TYPE_MAPPING.getOrDefault(rawType, rawType);

            @SuppressWarnings("unchecked")
            Map<String, Object> dataObject = (Map<String, Object>) rawEvent.getOrDefault("data", Map.of());
            @SuppressWarnings("unchecked")
            Map<String, Object> innerObject = (Map<String, Object>) dataObject.getOrDefault("object", Map.of());

            Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("stripeEventId", stripeEventId);
            if (innerObject.containsKey("amount")) payload.put("amount", innerObject.get("amount"));
            if (innerObject.containsKey("currency")) payload.put("currency", innerObject.get("currency"));
            if (innerObject.containsKey("id")) payload.put("stripePaymentIntentId", innerObject.get("id"));
            if (innerObject.containsKey("customer")) payload.put("stripeCustomerId", innerObject.get("customer"));

            log.info("Stripe webhook normalized — rawType={} normalizedType={} eventId={}",
                    rawType, normalizedType, stripeEventId);

            return DomainEventEnvelope.builder()
                    .eventId(stripeEventId)
                    .eventType(normalizedType)
                    .tenantId(tenantId)
                    .traceId(traceId)
                    .occurredAt(Instant.ofEpochSecond(created))
                    .receivedAt(Instant.now())
                    .sourcePlatform("stripe")
                    .payload(payload)
                    .rawPayload(rawEvent)
                    .build();

        } catch (Exception e) {
            throw new NormalizationException("stripe", e);
        }
    }
}
