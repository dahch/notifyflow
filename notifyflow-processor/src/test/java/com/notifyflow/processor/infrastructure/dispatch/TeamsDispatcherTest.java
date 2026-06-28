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

@DisplayName("TeamsDispatcher")
class TeamsDispatcherTest {

    private static final TenantId TENANT = new TenantId(UUID.randomUUID());

    private MockWebServer mockServer;
    private WebClient webClient;
    private TeamsDispatcher dispatcher;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockServer = new MockWebServer();
        webClient = WebClient.builder().baseUrl(mockServer.url("/").toString()).build();
        dispatcher = new TeamsDispatcher(WebClient.builder());
    }

    @AfterEach
    void tearDown() throws Exception {
        mockServer.shutdown();
    }

    private RenderedNotification notification(String body) {
        return RenderedNotification.builder()
                .body(body)
                .channelType(ChannelType.TEAMS)
                .channelConfig(Map.of("webhookUrl", mockServer.url("/teams-webhook").toString()))
                .tenantId(TENANT)
                .eventId("evt_teams")
                .traceId("trace_teams")
                .build();
    }

    @Nested
    @DisplayName("supports")
    class Supports {

        @Test
        @DisplayName("returns TEAMS")
        void returnsTeams() {
            assertThat(dispatcher.supports()).isEqualTo(ChannelType.TEAMS);
        }
    }

    @Nested
    @DisplayName("dispatch — successful")
    class SuccessfulDispatch {

        @Test
        @DisplayName("sends Adaptive Card to webhook URL")
        void sendsAdaptiveCard() throws Exception {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            dispatcher.dispatch(notification("Deployment successful"));

            RecordedRequest request = mockServer.takeRequest();
            String reqBody = request.getBody().readUtf8();

            @SuppressWarnings("unchecked")
            Map<String, Object> json = objectMapper.readValue(reqBody, Map.class);
            assertThat(json).containsKey("attachments");

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> attachments = (List<Map<String, Object>>) json.get("attachments");
            assertThat(attachments).hasSize(1);
            assertThat(attachments.get(0).get("contentType"))
                    .isEqualTo("application/vnd.microsoft.card.adaptive");
        }

        @Test
        @DisplayName("returns SENT on 200")
        void returnsSentOn200() {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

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
            mockServer.enqueue(new MockResponse().setResponseCode(400));

            DispatchResult result = dispatcher.dispatch(notification("test"));

            assertThat(result.success()).isFalse();
            assertThat(result.status()).isEqualTo(NotificationStatus.FAILED);
        }

        @Test
        @DisplayName("5xx → RETRYING (transient)")
        void serverErrorIsTransient() {
            mockServer.enqueue(new MockResponse().setResponseCode(503));

            DispatchResult result = dispatcher.dispatch(notification("test"));

            assertThat(result.success()).isFalse();
            assertThat(result.status()).isEqualTo(NotificationStatus.RETRYING);
        }
    }
}
