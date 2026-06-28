package com.notifyflow.processor.infrastructure.dispatch;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.common.domain.ChannelType;
import com.notifyflow.common.domain.DispatchResult;
import com.notifyflow.common.domain.NotificationStatus;
import com.notifyflow.common.domain.RenderedNotification;
import com.notifyflow.common.domain.TenantId;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DiscordDispatcher")
class DiscordDispatcherTest {

    private static final TenantId TENANT = new TenantId(UUID.randomUUID());

    private MockWebServer mockServer;
    private DiscordDispatcher dispatcher;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockServer = new MockWebServer();
        WebClient webClient = WebClient.builder().baseUrl(mockServer.url("/").toString()).build();
        dispatcher = new DiscordDispatcher(WebClient.builder());
    }

    @AfterEach
    void tearDown() throws Exception {
        mockServer.shutdown();
    }

    private RenderedNotification notification(String body) {
        return RenderedNotification.builder()
                .body(body)
                .subject("Alert")
                .channelType(ChannelType.DISCORD)
                .channelConfig(Map.of("webhookUrl", mockServer.url("/discord-webhook").toString()))
                .tenantId(TENANT)
                .eventId("evt_discord")
                .traceId("trace_discord")
                .build();
    }

    @Nested
    @DisplayName("supports")
    class Supports {

        @Test
        @DisplayName("returns DISCORD")
        void returnsDiscord() {
            assertThat(dispatcher.supports()).isEqualTo(ChannelType.DISCORD);
        }
    }

    @Nested
    @DisplayName("dispatch — successful")
    class SuccessfulDispatch {

        @Test
        @DisplayName("sends embed message to webhook")
        void sendsEmbedMessage() throws Exception {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            dispatcher.dispatch(notification("Something happened"));

            RecordedRequest request = mockServer.takeRequest();
            String reqBody = request.getBody().readUtf8();

            @SuppressWarnings("unchecked")
            Map<String, Object> json = objectMapper.readValue(reqBody, Map.class);
            assertThat(json).containsKey("embeds");

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> embeds = (List<Map<String, Object>>) json.get("embeds");
            assertThat(embeds).hasSize(1);
            assertThat(embeds.get(0)).containsEntry("title", "Alert");
            assertThat(embeds.get(0)).containsEntry("color", 0x4F8FF7);
        }

        @Test
        @DisplayName("returns SENT on 200")
        void returnsSentOn200() {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            DispatchResult result = dispatcher.dispatch(notification("test"));

            assertThat(result.success()).isTrue();
            assertThat(result.status()).isEqualTo(NotificationStatus.SENT);
        }

        @Test
        @DisplayName("returns SENT on 204")
        void returnsSentOn204() {
            mockServer.enqueue(new MockResponse().setResponseCode(204));

            DispatchResult result = dispatcher.dispatch(notification("test"));

            assertThat(result.success()).isTrue();
            assertThat(result.status()).isEqualTo(NotificationStatus.SENT);
        }
    }

    @Nested
    @DisplayName("dispatch — failure")
    class FailureHandling {

        @Test
        @DisplayName("4xx → permanent FAILED")
        void clientErrorIsPermanent() {
            mockServer.enqueue(new MockResponse().setResponseCode(429).setBody("Too Many Requests"));

            DispatchResult result = dispatcher.dispatch(notification("test"));

            assertThat(result.success()).isFalse();
            assertThat(result.status()).isEqualTo(NotificationStatus.FAILED);
        }

        @Test
        @DisplayName("5xx → RETRYING")
        void serverErrorIsTransient() {
            mockServer.enqueue(new MockResponse().setResponseCode(502));

            DispatchResult result = dispatcher.dispatch(notification("test"));

            assertThat(result.success()).isFalse();
            assertThat(result.status()).isEqualTo(NotificationStatus.RETRYING);
        }
    }
}
