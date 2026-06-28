package com.notifyflow.common.domain;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.SerializationFeature;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DomainEventEnvelope — immutable event envelope for Kafka transport")
class DomainEventEnvelopeTest {

    private static final TenantId TENANT = new TenantId(UUID.fromString("a1b2c3d4-e5f6-7890-abcd-ef1234567890"));
    private static final Instant OCCURRED = Instant.parse("2026-06-27T10:30:00Z");
    private static final Instant RECEIVED = Instant.parse("2026-06-27T10:30:01Z");

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Nested
    @DisplayName("Construction")
    class Construction {

        @Test
        @DisplayName("creates with all mandatory fields")
        void shouldCreateWithMandatoryFields() {
            DomainEventEnvelope envelope = DomainEventEnvelope.builder()
                    .eventId("evt_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .payload(Map.of("amount", 1500))
                    .build();

            assertThat(envelope.eventId()).isEqualTo("evt_001");
            assertThat(envelope.eventType()).isEqualTo("payment.failed");
            assertThat(envelope.tenantId()).isEqualTo(TENANT);
            assertThat(envelope.traceId()).isEqualTo("trace_def456");
            assertThat(envelope.occurredAt()).isEqualTo(OCCURRED);
            assertThat(envelope.receivedAt()).isEqualTo(RECEIVED);
            assertThat(envelope.payload()).containsEntry("amount", 1500);
        }

        @Test
        @DisplayName("optional fields default to null")
        void optionalFieldsDefaultToNull() {
            DomainEventEnvelope envelope = DomainEventEnvelope.builder()
                    .eventId("evt_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .payload(Map.of())
                    .build();

            assertThat(envelope.sourcePlatform()).isNull();
            assertThat(envelope.rawPayload()).isNull();
        }

        @Test
        @DisplayName("creates with optional source platform and raw payload")
        void shouldCreateWithOptionalFields() {
            Map<String, Object> rawPayload = Map.of("type", "payment_intent.payment_failed");

            DomainEventEnvelope envelope = DomainEventEnvelope.builder()
                    .eventId("evt_stripe_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_stripe_001")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .sourcePlatform("stripe")
                    .payload(Map.of("amount", 1500))
                    .rawPayload(rawPayload)
                    .build();

            assertThat(envelope.sourcePlatform()).isEqualTo("stripe");
            assertThat(envelope.rawPayload()).isEqualTo(rawPayload);
        }

        @Test
        @DisplayName("immutable — record fields are final")
        void shouldBeImmutable() {
            DomainEventEnvelope envelope = DomainEventEnvelope.builder()
                    .eventId("evt_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .payload(Map.of("amount", 1500))
                    .build();

            DomainEventEnvelope copy = DomainEventEnvelope.builder()
                    .eventId(envelope.eventId())
                    .eventType(envelope.eventType())
                    .tenantId(envelope.tenantId())
                    .traceId(envelope.traceId())
                    .occurredAt(envelope.occurredAt())
                    .receivedAt(envelope.receivedAt())
                    .sourcePlatform(envelope.sourcePlatform())
                    .payload(envelope.payload())
                    .rawPayload(envelope.rawPayload())
                    .build();

            assertThat(copy).isEqualTo(envelope);
        }
    }

    @Nested
    @DisplayName("JSON serialization for Kafka")
    class JsonSerialization {

        @Test
        @DisplayName("serializes full envelope with all fields")
        void shouldSerializeFullEnvelope() throws JsonProcessingException {
            DomainEventEnvelope envelope = DomainEventEnvelope.builder()
                    .eventId("evt_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .sourcePlatform("stripe")
                    .payload(Map.of("amount", 1500, "currency", "EUR"))
                    .rawPayload(Map.of("type", "payment_intent.payment_failed"))
                    .build();

            String json = objectMapper.writeValueAsString(envelope);

            assertThat(json).contains("\"eventId\":\"evt_001\"");
            assertThat(json).contains("\"eventType\":\"payment.failed\"");
            assertThat(json).contains("\"tenantId\":\"a1b2c3d4-e5f6-7890-abcd-ef1234567890\"");
            assertThat(json).contains("\"traceId\":\"trace_def456\"");
            assertThat(json).contains("\"occurredAt\":\"2026-06-27T10:30:00Z\"");
            assertThat(json).contains("\"receivedAt\":\"2026-06-27T10:30:01Z\"");
            assertThat(json).contains("\"sourcePlatform\":\"stripe\"");
            assertThat(json).contains("\"amount\":1500");
            assertThat(json).contains("\"currency\":\"EUR\"");
            assertThat(json).contains("\"rawPayload\"");
        }

        @Test
        @DisplayName("serializes envelope with null optional fields")
        void shouldSerializeWithNullOptionalFields() throws JsonProcessingException {
            DomainEventEnvelope envelope = DomainEventEnvelope.builder()
                    .eventId("evt_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .payload(Map.of())
                    .build();

            String json = objectMapper.writeValueAsString(envelope);

            assertThat(json).contains("\"sourcePlatform\":null");
            assertThat(json).contains("\"rawPayload\":null");
        }

        @Test
        @DisplayName("deserializes full envelope preserving all fields")
        void shouldDeserializeFullEnvelope() throws JsonProcessingException {
            String json = """
                    {
                        "eventId": "evt_001",
                        "eventType": "payment.failed",
                        "tenantId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
                        "traceId": "trace_def456",
                        "occurredAt": "2026-06-27T10:30:00Z",
                        "receivedAt": "2026-06-27T10:30:01Z",
                        "sourcePlatform": "stripe",
                        "payload": { "amount": 1500, "currency": "EUR" },
                        "rawPayload": { "type": "payment_intent.payment_failed" }
                    }""";

            DomainEventEnvelope envelope = objectMapper.readValue(json, DomainEventEnvelope.class);

            assertThat(envelope.eventId()).isEqualTo("evt_001");
            assertThat(envelope.eventType()).isEqualTo("payment.failed");
            assertThat(envelope.tenantId().value()).isEqualTo(UUID.fromString("a1b2c3d4-e5f6-7890-abcd-ef1234567890"));
            assertThat(envelope.traceId()).isEqualTo("trace_def456");
            assertThat(envelope.occurredAt()).isEqualTo(OCCURRED);
            assertThat(envelope.receivedAt()).isEqualTo(RECEIVED);
            assertThat(envelope.sourcePlatform()).isEqualTo("stripe");
            assertThat(envelope.payload()).containsEntry("amount", 1500);
            assertThat(envelope.payload()).containsEntry("currency", "EUR");
            assertThat(envelope.rawPayload()).containsEntry("type", "payment_intent.payment_failed");
        }

        @Test
        @DisplayName("deserializes envelope with null optional fields")
        void shouldDeserializeWithNullOptionalFields() throws JsonProcessingException {
            String json = """
                    {
                        "eventId": "evt_001",
                        "eventType": "payment.failed",
                        "tenantId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
                        "traceId": "trace_def456",
                        "occurredAt": "2026-06-27T10:30:00Z",
                        "receivedAt": "2026-06-27T10:30:01Z",
                        "sourcePlatform": null,
                        "payload": {},
                        "rawPayload": null
                    }""";

            DomainEventEnvelope envelope = objectMapper.readValue(json, DomainEventEnvelope.class);

            assertThat(envelope.sourcePlatform()).isNull();
            assertThat(envelope.rawPayload()).isNull();
        }

        @Test
        @DisplayName("round-trip preserves all data")
        void roundTripShouldPreserveAllData() throws JsonProcessingException {
            DomainEventEnvelope original = DomainEventEnvelope.builder()
                    .eventId("evt_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .sourcePlatform("stripe")
                    .payload(Map.of("amount", 1500, "currency", "EUR"))
                    .rawPayload(Map.of("type", "payment_intent.payment_failed"))
                    .build();

            String json = objectMapper.writeValueAsString(original);
            DomainEventEnvelope restored = objectMapper.readValue(json, DomainEventEnvelope.class);

            assertThat(restored).isEqualTo(original);
        }

        @Test
        @DisplayName("Instant timestamps serialize as ISO-8601 UTC strings")
        void instantsShouldSerializeAsIsoUtc() throws JsonProcessingException {
            Instant instant = Instant.parse("2026-06-27T10:30:00.123Z");

            DomainEventEnvelope envelope = DomainEventEnvelope.builder()
                    .eventId("evt_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(instant)
                    .receivedAt(instant)
                    .payload(Map.of())
                    .build();

            String json = objectMapper.writeValueAsString(envelope);

            assertThat(json).contains("\"occurredAt\":\"2026-06-27T10:30:00.123Z\"");
            assertThat(json).contains("\"receivedAt\":\"2026-06-27T10:30:00.123Z\"");
        }

        @Test
        @DisplayName("payload preserves numeric types as-is")
        void payloadPreservesNumericTypes() throws JsonProcessingException {
            DomainEventEnvelope original = DomainEventEnvelope.builder()
                    .eventId("evt_num")
                    .eventType("order.placed")
                    .tenantId(TENANT)
                    .traceId("trace_num")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .payload(Map.of(
                            "amount", 1500.00,
                            "quantity", 3,
                            "price", 29.99
                    ))
                    .build();

            String json = objectMapper.writeValueAsString(original);
            DomainEventEnvelope restored = objectMapper.readValue(json, DomainEventEnvelope.class);

            assertThat(restored.payload()).containsEntry("amount", 1500.00);
            assertThat(restored.payload()).containsEntry("quantity", 3);
            assertThat(restored.payload()).containsEntry("price", 29.99);
        }
    }

    @Nested
    @DisplayName("Nested payloads and arrays")
    class NestedStructures {

        @Test
        @DisplayName("serializes and deserializes nested objects in payload")
        void shouldHandleNestedObjects() throws JsonProcessingException {
            DomainEventEnvelope original = DomainEventEnvelope.builder()
                    .eventId("evt_nested")
                    .eventType("order.placed")
                    .tenantId(TENANT)
                    .traceId("trace_nested")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .payload(Map.of(
                            "customer", Map.of("id", "usr_001", "email", "user@acme.com"),
                            "items", java.util.List.of(
                                    Map.of("sku", "SKU-001", "qty", 2),
                                    Map.of("sku", "SKU-002", "qty", 1)
                            )
                    ))
                    .build();

            String json = objectMapper.writeValueAsString(original);
            DomainEventEnvelope restored = objectMapper.readValue(json, DomainEventEnvelope.class);

            @SuppressWarnings("unchecked")
            Map<String, Object> customer = (Map<String, Object>) restored.payload().get("customer");
            assertThat(customer).containsEntry("id", "usr_001");
            assertThat(customer).containsEntry("email", "user@acme.com");

            @SuppressWarnings("unchecked")
            var items = (java.util.List<Map<String, Object>>) restored.payload().get("items");
            assertThat(items).hasSize(2);
        }
    }

    @Nested
    @DisplayName("Value equality")
    class ValueEquality {

        @Test
        @DisplayName("equal envelopes with same values")
        void shouldBeEqualForSameValues() {
            DomainEventEnvelope a = DomainEventEnvelope.builder()
                    .eventId("evt_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .payload(Map.of("amount", 1500))
                    .build();

            DomainEventEnvelope b = DomainEventEnvelope.builder()
                    .eventId("evt_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .payload(Map.of("amount", 1500))
                    .build();

            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("different eventId means not equal")
        void shouldNotEqualForDifferentEventId() {
            DomainEventEnvelope a = DomainEventEnvelope.builder()
                    .eventId("evt_001")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .payload(Map.of())
                    .build();

            DomainEventEnvelope b = DomainEventEnvelope.builder()
                    .eventId("evt_002")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_def456")
                    .occurredAt(OCCURRED)
                    .receivedAt(RECEIVED)
                    .payload(Map.of())
                    .build();

            assertThat(a).isNotEqualTo(b);
        }
    }
}
