package com.notifyflow.common.domain;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@DisplayName("TenantId — domain value object wrapping UUID")
class TenantIdTest {

    private static final UUID SAMPLE_UUID = UUID.fromString("d4b3f2a1-1111-4aaa-9bbb-123456789abc");
    private static final String SAMPLE_UUID_STRING = "d4b3f2a1-1111-4aaa-9bbb-123456789abc";

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Nested
    @DisplayName("Construction")
    class Construction {

        @Test
        @DisplayName("creates from valid UUID")
        void shouldCreateFromUuid() {
            TenantId tenantId = new TenantId(SAMPLE_UUID);

            assertThat(tenantId.value()).isEqualTo(SAMPLE_UUID);
        }

        @Test
        @DisplayName("factory fromString parses valid UUID string")
        void shouldCreateFromValidString() {
            TenantId tenantId = TenantId.fromString(SAMPLE_UUID_STRING);

            assertThat(tenantId.value()).isEqualTo(SAMPLE_UUID);
        }

        @Test
        @DisplayName("factory fromString rejects null input")
        void shouldRejectNullString() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> TenantId.fromString(null));
        }

        @Test
        @DisplayName("factory fromString rejects invalid UUID format")
        void shouldRejectInvalidUuidString() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> TenantId.fromString("not-a-uuid"));
        }

        @Test
        @DisplayName("factory random generates a non-null TenantId")
        void randomShouldGenerateValidTenantId() {
            TenantId tenantId = TenantId.random();

            assertThat(tenantId).isNotNull();
            assertThat(tenantId.value()).isNotNull();
        }

        @Test
        @DisplayName("factory random generates unique values")
        void randomShouldGenerateUniqueValues() {
            TenantId first = TenantId.random();
            TenantId second = TenantId.random();

            assertThat(first).isNotEqualTo(second);
        }
    }

    @Nested
    @DisplayName("Value equality")
    class ValueEquality {

        @Test
        @DisplayName("same UUID values are equal")
        void shouldBeEqualForSameUuid() {
            TenantId a = new TenantId(SAMPLE_UUID);
            TenantId b = new TenantId(SAMPLE_UUID);

            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("different UUID values are not equal")
        void shouldNotBeEqualForDifferentUuid() {
            TenantId a = new TenantId(SAMPLE_UUID);
            TenantId b = new TenantId(UUID.randomUUID());

            assertThat(a).isNotEqualTo(b);
        }

        @Test
        @DisplayName("not equal to null")
        void shouldNotEqualNull() {
            TenantId a = new TenantId(SAMPLE_UUID);

            assertThat(a).isNotNull();
            assertThat(a.equals(null)).isFalse();
        }

        @Test
        @DisplayName("not equal to different type")
        void shouldNotEqualDifferentType() {
            TenantId a = new TenantId(SAMPLE_UUID);

            assertThat(a).isNotEqualTo(SAMPLE_UUID);
        }
    }

    @Nested
    @DisplayName("JSON serialization")
    class JsonSerialization {

        @Test
        @DisplayName("serializes as UUID string")
        void shouldSerializeAsUuidString() throws JsonProcessingException {
            TenantId tenantId = new TenantId(SAMPLE_UUID);

            String json = objectMapper.writeValueAsString(tenantId);

            assertThat(json).isEqualTo("\"%s\"".formatted(SAMPLE_UUID_STRING));
        }

        @Test
        @DisplayName("deserializes from UUID string")
        void shouldDeserializeFromUuidString() throws JsonProcessingException {
            String json = "\"%s\"".formatted(SAMPLE_UUID_STRING);

            TenantId tenantId = objectMapper.readValue(json, TenantId.class);

            assertThat(tenantId.value()).isEqualTo(SAMPLE_UUID);
        }

        @Test
        @DisplayName("round-trip preserves value")
        void roundTripShouldPreserveValue() throws JsonProcessingException {
            TenantId original = new TenantId(SAMPLE_UUID);

            String json = objectMapper.writeValueAsString(original);
            TenantId restored = objectMapper.readValue(json, TenantId.class);

            assertThat(restored).isEqualTo(original);
        }
    }

    @Nested
    @DisplayName("toString")
    class ToString {

        @Test
        @DisplayName("delegates to UUID toString")
        void shouldDelegateToUuidToString() {
            TenantId tenantId = new TenantId(SAMPLE_UUID);

            assertThat(tenantId.toString()).isEqualTo(SAMPLE_UUID_STRING);
        }
    }
}
