package com.notifyflow.api.infrastructure.inbound;

import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.TenantId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("StripeInboundAdapter")
class StripeInboundAdapterTest {

    private static final TenantId TENANT = new TenantId(UUID.randomUUID());
    private static final String WEBHOOK_SECRET = "whsec_test_secret_key_12345";
    private static final String TRACE_ID = "trace_stripe_001";

    private final StripeInboundAdapter adapter = new StripeInboundAdapter();

    private String sign(String rawBody, String secret) throws Exception {
        long timestamp = Instant.now().getEpochSecond();
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec keySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        mac.init(keySpec);
        String payload = timestamp + "." + rawBody;
        byte[] sig = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(sig);
    }

    @Nested
    @DisplayName("platform")
    class Platform {

        @Test
        @DisplayName("returns 'stripe'")
        void returnsStripe() {
            assertThat(adapter.platform()).isEqualTo("stripe");
        }
    }

    @Nested
    @DisplayName("Signature verification")
    class SignatureVerification {

        @Test
        @DisplayName("valid signature returns true")
        void validSignature() throws Exception {
            String body = "{\"type\":\"payment_intent.payment_failed\"}";
            String signature = sign(body, WEBHOOK_SECRET);

            assertThat(adapter.verifySignature(body, signature, WEBHOOK_SECRET)).isTrue();
        }

        @Test
        @DisplayName("invalid signature returns false")
        void invalidSignature() {
            String body = "{\"type\":\"test\"}";

            assertThat(adapter.verifySignature(body, "t=123,v1=bad_signature", WEBHOOK_SECRET)).isFalse();
        }

        @Test
        @DisplayName("missing header parts returns false")
        void missingHeaderParts() {
            String body = "{\"type\":\"test\"}";

            assertThat(adapter.verifySignature(body, "", WEBHOOK_SECRET)).isFalse();
            assertThat(adapter.verifySignature(body, null, WEBHOOK_SECRET)).isFalse();
        }

        @Test
        @DisplayName("wrong secret returns false")
        void wrongSecret() throws Exception {
            String body = "{\"type\":\"payment_intent.payment_failed\"}";
            String signature = sign(body, WEBHOOK_SECRET);

            assertThat(adapter.verifySignature(body, signature, "whsec_wrong_secret")).isFalse();
        }
    }

    @Nested
    @DisplayName("Event normalization")
    class Normalization {

        @Test
        @DisplayName("maps payment_intent.payment_failed → payment.failed")
        void mapsPaymentIntentFailed() {
            String rawBody = """
                    {
                        "id": "evt_1ABCDEF",
                        "type": "payment_intent.payment_failed",
                        "created": 1719000000,
                        "data": {
                            "object": {
                                "id": "pi_123456",
                                "amount": 1500,
                                "currency": "eur"
                            }
                        }
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID, Map.of());

            assertThat(envelope.eventType()).isEqualTo("payment.failed");
            assertThat(envelope.eventId()).isEqualTo("evt_1ABCDEF");
            assertThat(envelope.sourcePlatform()).isEqualTo("stripe");
            assertThat(envelope.tenantId()).isEqualTo(TENANT);
            assertThat(envelope.traceId()).isEqualTo(TRACE_ID);
            assertThat(envelope.rawPayload()).isNotNull();
            assertThat(envelope.payload()).containsEntry("amount", 1500);
            assertThat(envelope.payload()).containsEntry("currency", "eur");
            assertThat(envelope.payload()).containsEntry("stripePaymentIntentId", "pi_123456");
        }

        @Test
        @DisplayName("maps customer.subscription.deleted → subscription.cancelled")
        void mapsSubscriptionDeleted() {
            String rawBody = """
                    {
                        "id": "evt_2BCD",
                        "type": "customer.subscription.deleted",
                        "created": 1719000000,
                        "data": {
                            "object": {
                                "id": "sub_789",
                                "customer": "cus_001"
                            }
                        }
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID, Map.of());

            assertThat(envelope.eventType()).isEqualTo("subscription.cancelled");
            assertThat(envelope.sourcePlatform()).isEqualTo("stripe");
        }

        @Test
        @DisplayName("passthrough for unmapped event types")
        void passthroughUnmapped() {
            String rawBody = """
                    {
                        "id": "evt_3CDE",
                        "type": "charge.succeeded",
                        "created": 1719000000,
                        "data": {
                            "object": {
                                "id": "ch_001"
                            }
                        }
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID, Map.of());

            assertThat(envelope.eventType()).isEqualTo("charge.succeeded");
        }

        @Test
        @DisplayName("generates eventId from Stripe event id")
        void usesStripeEventId() {
            String rawBody = """
                    {
                        "id": "evt_stripe_abc123",
                        "type": "payment_intent.succeeded",
                        "created": 1719000000,
                        "data": { "object": {} }
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID, Map.of());

            assertThat(envelope.eventId()).isEqualTo("evt_stripe_abc123");
        }

        @Test
        @DisplayName("occurredAt is parsed from created timestamp")
        void occurredAtFromCreated() {
            String rawBody = """
                    {
                        "id": "evt_1",
                        "type": "payment_intent.payment_failed",
                        "created": 1719000000,
                        "data": { "object": {} }
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID, Map.of());

            assertThat(envelope.occurredAt()).isEqualTo(Instant.ofEpochSecond(1719000000));
        }

        @Test
        @DisplayName("raw payload preserves full Stripe body")
        void rawPayloadPreserved() {
            String rawBody = """
                    {"id":"evt_x","type":"payment_intent.payment_failed","created":1719000000,"data":{"object":{"amount":1500}}}""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID, Map.of());

            @SuppressWarnings("unchecked")
            Map<String, Object> raw = envelope.rawPayload();
            assertThat(raw).containsEntry("id", "evt_x");
            assertThat(raw).containsEntry("type", "payment_intent.payment_failed");
        }

        @Test
        @DisplayName("receivedAt is set to current time")
        void receivedAtSet() {
            Instant before = Instant.now();
            DomainEventEnvelope envelope = adapter.normalize(
                    "{\"id\":\"evt_x\",\"type\":\"test.event\",\"created\":1719000000,\"data\":{\"object\":{}}}",
                    TENANT, TRACE_ID, Map.of());
            Instant after = Instant.now();

            assertThat(envelope.receivedAt()).isBetween(before, after);
        }
    }
}
