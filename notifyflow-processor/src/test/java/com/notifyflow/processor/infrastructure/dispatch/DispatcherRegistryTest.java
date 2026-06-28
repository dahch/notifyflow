package com.notifyflow.processor.infrastructure.dispatch;

import com.notifyflow.common.domain.ChannelType;
import com.notifyflow.common.domain.DispatchResult;
import com.notifyflow.common.domain.RenderedNotification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("DispatcherRegistry")
class DispatcherRegistryTest {

    private static class FakeDispatcher implements ChannelDispatcher {
        private final ChannelType type;
        FakeDispatcher(ChannelType type) { this.type = type; }
        @Override public ChannelType supports() { return type; }
        @Override public DispatchResult dispatch(RenderedNotification notification) { return DispatchResult.sent("ok", 0); }
    }

    @Nested
    @DisplayName("Resolution")
    class Resolution {

        @Test
        @DisplayName("returns correct dispatcher for registered type")
        void returnsCorrectDispatcher() {
            var webhook = new FakeDispatcher(ChannelType.WEBHOOK);
            var slack = new FakeDispatcher(ChannelType.SLACK);

            DispatcherRegistry registry = new DispatcherRegistry(List.of(webhook, slack));

            assertThat(registry.get(ChannelType.WEBHOOK)).isSameAs(webhook);
            assertThat(registry.get(ChannelType.SLACK)).isSameAs(slack);
        }

        @Test
        @DisplayName("throws UnsupportedChannelException for unregistered type")
        void throwsForUnregisteredType() {
            DispatcherRegistry registry = new DispatcherRegistry(List.of(
                    new FakeDispatcher(ChannelType.EMAIL)
            ));

            assertThatThrownBy(() -> registry.get(ChannelType.SLACK))
                    .isInstanceOf(UnsupportedChannelException.class)
                    .hasMessageContaining("SLACK");
        }

        @Test
        @DisplayName("empty dispatcher list — all types unsupported")
        void emptyListAllUnsupported() {
            DispatcherRegistry registry = new DispatcherRegistry(Collections.emptyList());

            assertThatThrownBy(() -> registry.get(ChannelType.EMAIL))
                    .isInstanceOf(UnsupportedChannelException.class);
        }
    }

    @Nested
    @DisplayName("OCP — new dispatcher visible without registry changes")
    class OpenClosedPrinciple {

        @Test
        @DisplayName("adding new dispatcher type requires no registry changes")
        void newDispatcherVisibleWithoutRegistryChanges() {
            var discord = new FakeDispatcher(ChannelType.DISCORD);
            var existing = new FakeDispatcher(ChannelType.EMAIL);

            DispatcherRegistry registry = new DispatcherRegistry(List.of(existing, discord));

            assertThat(registry.get(ChannelType.DISCORD)).isSameAs(discord);
            assertThat(registry.get(ChannelType.EMAIL)).isSameAs(existing);
        }
    }
}
