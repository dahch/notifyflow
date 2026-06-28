package com.notifyflow.common.dto;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.SerializationFeature;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("EventMessageDto — ingestion request DTO")
class EventMessageDtoTest {

    private static final Instant OCCURRED = Instant.parse("2026-06-27T10:30:00Z");
    private static Validator validator;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @BeforeAll
    static void setUpValidator() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    @Nested
    @DisplayName("JSON serialization")
    class JsonSerialization {

        @Test
        @DisplayName("serializes to JSON with all fields")
        void shouldSerializeToJson() throws JsonProcessingException {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("payment.failed")
                    .eventId("evt_abc123")
                    .occurredAt(OCCURRED)
                    .payload(Map.of("amount", 1500.00, "currency", "EUR"))
                    .build();

            String json = objectMapper.writeValueAsString(dto);

            assertThat(json).contains("\"eventType\":\"payment.failed\"");
            assertThat(json).contains("\"eventId\":\"evt_abc123\"");
            assertThat(json).contains("\"occurredAt\":\"2026-06-27T10:30:00Z\"");
            assertThat(json).contains("\"amount\":1500.0");
            assertThat(json).contains("\"currency\":\"EUR\"");
        }

        @Test
        @DisplayName("deserializes from JSON")
        void shouldDeserializeFromJson() throws JsonProcessingException {
            String json = """
                    {
                        "eventType": "payment.failed",
                        "eventId": "evt_abc123",
                        "occurredAt": "2026-06-27T10:30:00Z",
                        "payload": { "amount": 1500.00, "currency": "EUR" }
                    }""";

            EventMessageDto dto = objectMapper.readValue(json, EventMessageDto.class);

            assertThat(dto.eventType()).isEqualTo("payment.failed");
            assertThat(dto.eventId()).isEqualTo("evt_abc123");
            assertThat(dto.occurredAt()).isEqualTo(OCCURRED);
            assertThat(dto.payload()).containsEntry("amount", 1500.00);
            assertThat(dto.payload()).containsEntry("currency", "EUR");
        }

        @Test
        @DisplayName("round-trip preserves all fields")
        void roundTripPreservesAllFields() throws JsonProcessingException {
            EventMessageDto original = EventMessageDto.builder()
                    .eventType("user.registered")
                    .eventId("evt_usr_001")
                    .occurredAt(OCCURRED)
                    .payload(Map.of(
                            "userId", "usr_001",
                            "email", "user@acme.com",
                            "plan", "premium"
                    ))
                    .build();

            String json = objectMapper.writeValueAsString(original);
            EventMessageDto restored = objectMapper.readValue(json, EventMessageDto.class);

            assertThat(restored.eventType()).isEqualTo(original.eventType());
            assertThat(restored.eventId()).isEqualTo(original.eventId());
            assertThat(restored.occurredAt()).isEqualTo(original.occurredAt());
            assertThat(restored.payload()).isEqualTo(original.payload());
        }

        @Test
        @DisplayName("payload preserves numeric types")
        void payloadPreservesNumericTypes() throws JsonProcessingException {
            String json = """
                    {
                        "eventType": "order.placed",
                        "eventId": "evt_num",
                        "occurredAt": "2026-06-27T10:30:00Z",
                        "payload": {
                            "amount": 1500.00,
                            "quantity": 3,
                            "price": 29.99
                        }
                    }""";

            EventMessageDto dto = objectMapper.readValue(json, EventMessageDto.class);

            assertThat(dto.payload()).containsEntry("amount", 1500.00);
            assertThat(dto.payload()).containsEntry("quantity", 3);
            assertThat(dto.payload()).containsEntry("price", 29.99);
        }

        @Test
        @DisplayName("payload supports nested objects")
        void payloadSupportsNestedObjects() throws JsonProcessingException {
            String json = """
                    {
                        "eventType": "order.placed",
                        "eventId": "evt_nested",
                        "occurredAt": "2026-06-27T10:30:00Z",
                        "payload": {
                            "customer": { "id": "usr_001", "email": "user@acme.com" },
                            "items": [
                                { "sku": "SKU-001", "qty": 2 },
                                { "sku": "SKU-002", "qty": 1 }
                            ]
                        }
                    }""";

            EventMessageDto dto = objectMapper.readValue(json, EventMessageDto.class);

            @SuppressWarnings("unchecked")
            Map<String, Object> customer = (Map<String, Object>) dto.payload().get("customer");
            assertThat(customer).containsEntry("id", "usr_001");
            assertThat(customer).containsEntry("email", "user@acme.com");
        }

        @Test
        @DisplayName("payload serializes arrays correctly")
        void payloadSerializesArraysCorrectly() throws JsonProcessingException {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("batch.processed")
                    .eventId("evt_batch")
                    .occurredAt(OCCURRED)
                    .payload(Map.of("ids", java.util.List.of("a", "b", "c")))
                    .build();

            String json = objectMapper.writeValueAsString(dto);
            assertThat(json).contains("\"ids\":[\"a\",\"b\",\"c\"]");
        }
    }

    @Nested
    @DisplayName("Bean validation — field constraints")
    class BeanValidation {

        @Test
        @DisplayName("valid DTO passes validation")
        void validDtoShouldPassValidation() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("payment.failed")
                    .eventId("evt_abc123")
                    .occurredAt(OCCURRED)
                    .payload(Map.of("amount", 1500))
                    .build();

            Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

            assertThat(violations).isEmpty();
        }

        @Test
        @DisplayName("eventType must not be blank")
        void eventTypeMustNotBeBlank() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("")
                    .eventId("evt_abc123")
                    .occurredAt(OCCURRED)
                    .payload(Map.of("amount", 1500))
                    .build();

            Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().contains("eventType"));
        }

        @Test
        @DisplayName("eventType must not be null")
        void eventTypeMustNotBeNull() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType(null)
                    .eventId("evt_abc123")
                    .occurredAt(OCCURRED)
                    .payload(Map.of("amount", 1500))
                    .build();

            Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().contains("eventType"));
        }

        @Test
        @DisplayName("eventType with only whitespace is invalid")
        void eventTypeWhitespaceIsInvalid() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("   ")
                    .eventId("evt_abc123")
                    .occurredAt(OCCURRED)
                    .payload(Map.of("amount", 1500))
                    .build();

            Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().contains("eventType"));
        }

        @Test
        @DisplayName("eventId must not be blank")
        void eventIdMustNotBeBlank() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("payment.failed")
                    .eventId("")
                    .occurredAt(OCCURRED)
                    .payload(Map.of("amount", 1500))
                    .build();

            Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().contains("eventId"));
        }

        @Test
        @DisplayName("eventId must not be null")
        void eventIdMustNotBeNull() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("payment.failed")
                    .eventId(null)
                    .occurredAt(OCCURRED)
                    .payload(Map.of("amount", 1500))
                    .build();

            Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().contains("eventId"));
        }

        @Test
        @DisplayName("occurredAt must not be null")
        void occurredAtMustNotBeNull() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("payment.failed")
                    .eventId("evt_abc123")
                    .occurredAt(null)
                    .payload(Map.of("amount", 1500))
                    .build();

            Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().contains("occurredAt"));
        }

        @Test
        @DisplayName("payload must not be null")
        void payloadMustNotBeNull() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("payment.failed")
                    .eventId("evt_abc123")
                    .occurredAt(OCCURRED)
                    .payload(null)
                    .build();

            Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().contains("payload"));
        }

        @Test
        @DisplayName("eventType must match pattern a-z[0-9a-z]*.a-z[0-9a-z._]*")
        void eventTypeMustMatchPattern() {
            String[] invalidTypes = {
                    "Payment.Failed",   // uppercase
                    "123.event",        // starts with digit
                    ".starts",          // starts with dot
                    "ends.",            // ends with dot
                    "no dot at all",    // no dot
                    ""                  // empty
            };

            for (String invalidType : invalidTypes) {
                EventMessageDto dto = EventMessageDto.builder()
                        .eventType(invalidType)
                        .eventId("evt_abc123")
                        .occurredAt(OCCURRED)
                        .payload(Map.of("amount", 1500))
                        .build();

                Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

                assertThat(violations)
                        .as("eventType '%s' should be invalid".formatted(invalidType))
                        .isNotEmpty();
            }
        }

        @Test
        @DisplayName("valid eventType patterns pass validation")
        void validEventTypePatternsShouldPass() {
            String[] validTypes = {
                    "payment.failed",
                    "order.placed",
                    "user.registered",
                    "a.b",
                    "github.push",
                    "stripe.payment_intent.succeeded",
                    "jira.issue.updated",
                    "a1.b2",
                    "service.v1_2.event"
            };

            for (String validType : validTypes) {
                EventMessageDto dto = EventMessageDto.builder()
                        .eventType(validType)
                        .eventId("evt_abc123")
                        .occurredAt(OCCURRED)
                        .payload(Map.of("amount", 1500))
                        .build();

                Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

                assertThat(violations)
                        .as("eventType '%s' should be valid".formatted(validType))
                        .isEmpty();
            }
        }

        @Test
        @DisplayName("payload with empty map is valid (zero entries)")
        void emptyPayloadIsValid() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("test.event")
                    .eventId("evt_empty")
                    .occurredAt(OCCURRED)
                    .payload(Map.of())
                    .build();

            Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

            assertThat(violations).isEmpty();
        }

        @Test
        @DisplayName("multiple violations are reported together")
        void multipleViolationsReportedTogether() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType(null)
                    .eventId(null)
                    .occurredAt(null)
                    .payload(null)
                    .build();

            Set<ConstraintViolation<EventMessageDto>> violations = validator.validate(dto);

            assertThat(violations).hasSizeGreaterThanOrEqualTo(4);
        }
    }

    @Nested
    @DisplayName("Immutability")
    class Immutability {

        @Test
        @DisplayName("DTO is an immutable record")
        void shouldBeImmutableRecord() {
            EventMessageDto dto = EventMessageDto.builder()
                    .eventType("payment.failed")
                    .eventId("evt_abc123")
                    .occurredAt(OCCURRED)
                    .payload(Map.of("amount", 1500))
                    .build();

            assertThat(dto.getClass().isRecord()).isTrue();
        }
    }
}
