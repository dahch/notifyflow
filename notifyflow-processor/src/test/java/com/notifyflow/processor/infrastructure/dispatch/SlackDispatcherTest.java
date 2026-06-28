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

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("SlackDispatcher — Incoming Webhook mode")
class SlackDispatcherTest {

    private static final TenantId TENANT = new TenantId(UUID.fromString("a1b2c3d4-e5f6-7890-abcd-ef1234567890"));

    private MockWebServer mockServer;
    private WebClient webClient;
    private SlackDispatcher dispatcher;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockServer = new MockWebServer();
        webClient = WebClient.builder().baseUrl(mockServer.url("/").toString()).build();
        WebClient.Builder builder = mock(WebClient.Builder.class);
        when(builder.build()).thenReturn(webClient);
        dispatcher = new SlackDispatcher(builder);
    }

    @AfterEach
    void tearDown() throws Exception {
        mockServer.shutdown();
    }

    private RenderedNotification notification(String body) {
        return RenderedNotification.builder()
                .body(body)
                .channelType(ChannelType.SLACK)
                .channelConfig(Map.of(
                        "webhookUrl", mockServer.url("/slack-webhook").toString()
                ))
                .tenantId(TENANT)
                .eventId("evt_001")
                .traceId("trace_slack")
                .build();
    }

    @Nested
    @DisplayName("supports")
    class Supports {

        @Test
        @DisplayName("returns SLACK")
        void returnsSlack() {
            assertThat(dispatcher.supports()).isEqualTo(ChannelType.SLACK);
        }
    }

    @Nested
    @DisplayName("dispatch — successful")
    class SuccessfulDispatch {

        @Test
        @DisplayName("sends POST to Slack webhook URL")
        void sendsPostToWebhookUrl() throws InterruptedException {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            dispatcher.dispatch(notification("Hello Slack"));

            RecordedRequest request = mockServer.takeRequest();
            assertThat(request.getPath()).isEqualTo("/slack-webhook");
            assertThat(request.getMethod()).isEqualTo("POST");
        }

        @Test
        @DisplayName("sends JSON body with text field")
        void sendsJsonBodyWithTextField() throws Exception {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            dispatcher.dispatch(notification("Something happened"));

            RecordedRequest request = mockServer.takeRequest();
            String body = request.getBody().readUtf8();

            @SuppressWarnings("unchecked")
            Map<String, Object> json = objectMapper.readValue(body, Map.class);
            assertThat(json).containsEntry("text", "Something happened");
        }

        @Test
        @DisplayName("returns SENT on success")
        void returnsSentOnSuccess() {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            DispatchResult result = dispatcher.dispatch(notification("body"));

            assertThat(result.success()).isTrue();
            assertThat(result.status()).isEqualTo(NotificationStatus.SENT);
        }
    }

    @Nested
    @DisplayName("dispatch — failure handling")
    class FailureHandling {

        @Test
        @DisplayName("4xx returns permanent FAILED")
        void clientErrorIsPermanent() {
            mockServer.enqueue(new MockResponse().setResponseCode(400));

            DispatchResult result = dispatcher.dispatch(notification("body"));

            assertThat(result.success()).isFalse();
            assertThat(result.status()).isEqualTo(NotificationStatus.FAILED);
        }

        @Test
        @DisplayName("5xx returns RETRYING (transient)")
        void serverErrorIsTransient() {
            mockServer.enqueue(new MockResponse().setResponseCode(503));

            DispatchResult result = dispatcher.dispatch(notification("body"));

            assertThat(result.success()).isFalse();
            assertThat(result.status()).isEqualTo(NotificationStatus.RETRYING);
        }

        @Test
        @DisplayName("Slack 'ok' response is treated as success")
        void slackOkResponse() throws InterruptedException {
            mockServer.enqueue(new MockResponse()
                    .setResponseCode(200)
                    .setBody("ok"));

            DispatchResult result = dispatcher.dispatch(notification("body"));

            assertThat(result.success()).isTrue();
        }
    }
}
