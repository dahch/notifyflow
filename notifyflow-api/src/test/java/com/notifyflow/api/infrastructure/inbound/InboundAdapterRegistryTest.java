package com.notifyflow.api.infrastructure.inbound;

import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.TenantId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("InboundAdapterRegistry")
class InboundAdapterRegistryTest {

    private static class FakeAdapter implements InboundWebhookAdapter {
        private final String platform;
        FakeAdapter(String platform) { this.platform = platform; }
        @Override public String platform() { return platform; }
        @Override public boolean verifySignature(String rawBody, String signatureHeader, String secret) { return true; }
        @Override public DomainEventEnvelope normalize(String rawBody, TenantId tenantId, String traceId, Map<String, Object> sourceConfig) { return null; }
    }

    @Nested
    @DisplayName("Resolution")
    class Resolution {

        @Test
        @DisplayName("returns correct adapter for registered platform")
        void returnsCorrectAdapter() {
            var stripe = new FakeAdapter("stripe");
            var github = new FakeAdapter("github");

            InboundAdapterRegistry registry = new InboundAdapterRegistry(List.of(stripe, github));

            assertThat(registry.get("stripe")).isSameAs(stripe);
            assertThat(registry.get("github")).isSameAs(github);
        }

        @Test
        @DisplayName("throws UnsupportedPlatformException for unregistered platform")
        void throwsForUnregistered() {
            InboundAdapterRegistry registry = new InboundAdapterRegistry(List.of(new FakeAdapter("stripe")));

            assertThatThrownBy(() -> registry.get("jira"))
                    .isInstanceOf(UnsupportedPlatformException.class)
                    .hasMessageContaining("jira");
        }

        @Test
        @DisplayName("empty list → all platforms unsupported")
        void emptyList() {
            InboundAdapterRegistry registry = new InboundAdapterRegistry(Collections.emptyList());

            assertThatThrownBy(() -> registry.get("stripe"))
                    .isInstanceOf(UnsupportedPlatformException.class);
        }
    }
}
