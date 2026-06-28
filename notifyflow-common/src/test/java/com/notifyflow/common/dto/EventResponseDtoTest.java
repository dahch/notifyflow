package com.notifyflow.common.dto;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("EventResponseDto — ingestion response DTO")
class EventResponseDtoTest {

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Nested
    @DisplayName("Construction")
    class Construction {

        @Test
        @DisplayName("creates with all fields")
        void shouldCreateWithAllFields() {
            EventResponseDto dto = EventResponseDto.builder()
                    .eventId("evt_abc123")
                    .status("ACCEPTED")
                    .traceId("trace_def456")
                    .build();

            assertThat(dto.eventId()).isEqualTo("evt_abc123");
            assertThat(dto.status()).isEqualTo("ACCEPTED");
            assertThat(dto.traceId()).isEqualTo("trace_def456");
        }

        @Test
        @DisplayName("allows null traceId")
        void allowsNullTraceId() {
            EventResponseDto dto = EventResponseDto.builder()
                    .eventId("evt_abc123")
                    .status("ACCEPTED")
                    .traceId(null)
                    .build();

            assertThat(dto.traceId()).isNull();
        }
    }

    @Nested
    @DisplayName("JSON serialization")
    class JsonSerialization {

        @Test
        @DisplayName("serializes to JSON with all fields")
        void shouldSerializeToJson() throws JsonProcessingException {
            EventResponseDto dto = EventResponseDto.builder()
                    .eventId("evt_abc123")
                    .status("ACCEPTED")
                    .traceId("trace_def456")
                    .build();

            String json = objectMapper.writeValueAsString(dto);

            assertThat(json).contains("\"eventId\":\"evt_abc123\"");
            assertThat(json).contains("\"status\":\"ACCEPTED\"");
            assertThat(json).contains("\"traceId\":\"trace_def456\"");
        }

        @Test
        @DisplayName("serializes with null traceId")
        void shouldSerializeWithNullTraceId() throws JsonProcessingException {
            EventResponseDto dto = EventResponseDto.builder()
                    .eventId("evt_abc123")
                    .status("ACCEPTED")
                    .traceId(null)
                    .build();

            String json = objectMapper.writeValueAsString(dto);

            assertThat(json).contains("\"traceId\":null");
        }

        @Test
        @DisplayName("deserializes from JSON")
        void shouldDeserializeFromJson() throws JsonProcessingException {
            String json = """
                    {
                        "eventId": "evt_abc123",
                        "status": "ACCEPTED",
                        "traceId": "trace_def456"
                    }""";

            EventResponseDto dto = objectMapper.readValue(json, EventResponseDto.class);

            assertThat(dto.eventId()).isEqualTo("evt_abc123");
            assertThat(dto.status()).isEqualTo("ACCEPTED");
            assertThat(dto.traceId()).isEqualTo("trace_def456");
        }

        @Test
        @DisplayName("deserializes with null traceId")
        void shouldDeserializeWithNullTraceId() throws JsonProcessingException {
            String json = """
                    {
                        "eventId": "evt_abc123",
                        "status": "ACCEPTED",
                        "traceId": null
                    }""";

            EventResponseDto dto = objectMapper.readValue(json, EventResponseDto.class);

            assertThat(dto.traceId()).isNull();
        }

        @Test
        @DisplayName("round-trip preserves all fields")
        void roundTripShouldPreserveAllFields() throws JsonProcessingException {
            EventResponseDto original = EventResponseDto.builder()
                    .eventId("evt_abc123")
                    .status("ACCEPTED")
                    .traceId("trace_def456")
                    .build();

            String json = objectMapper.writeValueAsString(original);
            EventResponseDto restored = objectMapper.readValue(json, EventResponseDto.class);

            assertThat(restored.eventId()).isEqualTo(original.eventId());
            assertThat(restored.status()).isEqualTo(original.status());
            assertThat(restored.traceId()).isEqualTo(original.traceId());
        }

        @Test
        @DisplayName("status DUPLICATE serializes correctly")
        void duplicateStatusSerializesCorrectly() throws JsonProcessingException {
            EventResponseDto dto = EventResponseDto.builder()
                    .eventId("evt_dup")
                    .status("DUPLICATE")
                    .traceId("trace_dup")
                    .build();

            String json = objectMapper.writeValueAsString(dto);

            assertThat(json).contains("\"status\":\"DUPLICATE\"");
        }
    }

    @Nested
    @DisplayName("Immutability")
    class Immutability {

        @Test
        @DisplayName("DTO is an immutable record")
        void shouldBeImmutableRecord() {
            EventResponseDto dto = EventResponseDto.builder()
                    .eventId("evt_abc123")
                    .status("ACCEPTED")
                    .traceId("trace_def456")
                    .build();

            assertThat(dto.getClass().isRecord()).isTrue();
        }

        @Test
        @DisplayName("equals and hashCode based on all fields")
        void equalsAndHashCodeBasedOnFields() {
            EventResponseDto a = EventResponseDto.builder()
                    .eventId("evt_abc123")
                    .status("ACCEPTED")
                    .traceId("trace_def456")
                    .build();

            EventResponseDto b = EventResponseDto.builder()
                    .eventId("evt_abc123")
                    .status("ACCEPTED")
                    .traceId("trace_def456")
                    .build();

            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }
}
