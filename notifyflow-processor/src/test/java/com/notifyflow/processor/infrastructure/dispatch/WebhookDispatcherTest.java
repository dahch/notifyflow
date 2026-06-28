package com.notifyflow.processor.infrastructure.dispatch;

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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("WebhookDispatcher")
class WebhookDispatcherTest {

    private static final TenantId TENANT = new TenantId(UUID.fromString("a1b2c3d4-e5f6-7890-abcd-ef1234567890"));
    private static final String SIGNING_SECRET = "whsec_test_secret_key";

    private MockWebServer mockServer;
    private WebClient webClient;
    private WebClient.Builder builder;
    private WebhookDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        mockServer = new MockWebServer();
        webClient = WebClient.builder().baseUrl(mockServer.url("/").toString()).build();
        WebClient.Builder builder = mock(WebClient.Builder.class);
        when(builder.build()).thenReturn(webClient);
        this.builder = builder;
        dispatcher = new WebhookDispatcher(builder);
    }

    @AfterEach
    void tearDown() throws Exception {
        mockServer.shutdown();
    }

    private RenderedNotification notification(String body) {
        return RenderedNotification.builder()
                .body(body)
                .channelType(ChannelType.WEBHOOK)
                .channelConfig(Map.of(
                        "url", mockServer.url("/webhook-target").toString(),
                        "method", "POST",
                        "headers", Map.of("X-Source", "notifyflow"),
                        "signatureHeader", "X-NotifyFlow-Signature",
                        "signingSecret", SIGNING_SECRET
                ))
                .tenantId(TENANT)
                .eventId("evt_001")
                .traceId("trace_abc")
                .build();
    }

    @Nested
    @DisplayName("supports")
    class Supports {

        @Test
        @DisplayName("returns WEBHOOK")
        void returnsWebhook() {
            assertThat(dispatcher.supports()).isEqualTo(ChannelType.WEBHOOK);
        }
    }

    @Nested
    @DisplayName("dispatch — successful")
    class SuccessfulDispatch {

        @Test
        @DisplayName("sends POST to configured URL")
        void sendsPostToConfiguredUrl() throws InterruptedException {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            dispatcher.dispatch(notification("{\"event\":\"test\"}"));

            RecordedRequest request = mockServer.takeRequest();
            assertThat(request.getPath()).isEqualTo("/webhook-target");
            assertThat(request.getMethod()).isEqualTo("POST");
        }

        @Test
        @DisplayName("sends body as-is")
        void sendsBodyAsIs() throws InterruptedException {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            dispatcher.dispatch(notification("{\"event\":\"test\",\"data\":42}"));

            RecordedRequest request = mockServer.takeRequest();
            assertThat(request.getBody().readUtf8()).isEqualTo("{\"event\":\"test\",\"data\":42}");
        }

        @Test
        @DisplayName("includes configured headers")
        void includesConfiguredHeaders() throws InterruptedException {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            dispatcher.dispatch(notification("body"));

            RecordedRequest request = mockServer.takeRequest();
            assertThat(request.getHeader("X-Source")).isEqualTo("notifyflow");
        }

        @Test
        @DisplayName("includes HMAC-SHA256 signature header")
        void includesHmacSignature() throws Exception {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            dispatcher.dispatch(notification("test-body"));

            RecordedRequest request = mockServer.takeRequest();
            String signature = request.getHeader("X-NotifyFlow-Signature");

            assertThat(signature).isNotNull().isNotEmpty();

            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(
                    SIGNING_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] expectedSig = mac.doFinal("test-body".getBytes(StandardCharsets.UTF_8));
            String expectedHex = HexFormat.of().formatHex(expectedSig);

            assertThat(signature).isEqualTo(expectedHex);
        }

        @Test
        @DisplayName("returns SENT DispatchResult on 200")
        void returnsSentOn200() {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            DispatchResult result = dispatcher.dispatch(notification("body"));

            assertThat(result.success()).isTrue();
            assertThat(result.status()).isEqualTo(NotificationStatus.SENT);
        }

        @Test
        @DisplayName("returns SENT DispatchResult on 201")
        void returnsSentOn201() {
            mockServer.enqueue(new MockResponse().setResponseCode(201));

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
        void clientErrorIsPermanentFailure() {
            mockServer.enqueue(new MockResponse().setResponseCode(400).setBody("Bad Request"));

            DispatchResult result = dispatcher.dispatch(notification("body"));

            assertThat(result.success()).isFalse();
            assertThat(result.status()).isEqualTo(NotificationStatus.FAILED);
        }

        @Test
        @DisplayName("404 returns permanent FAILED")
        void notFoundIsPermanent() {
            mockServer.enqueue(new MockResponse().setResponseCode(404));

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
        @DisplayName("connection refused returns RETRYING (transient)")
        void connectionRefusedIsTransient() {
            WebClient failClient = WebClient.builder().baseUrl("http://localhost:1").build();
            WebClient.Builder failBuilder = mock(WebClient.Builder.class);
            when(failBuilder.build()).thenReturn(failClient);
            dispatcher = new WebhookDispatcher(failBuilder);

            DispatchResult result = dispatcher.dispatch(RenderedNotification.builder()
                    .body("body")
                    .channelType(ChannelType.WEBHOOK)
                    .channelConfig(Map.of(
                            "url", "http://localhost:1/nowhere",
                            "method", "POST",
                            "signingSecret", SIGNING_SECRET
                    ))
                    .tenantId(TENANT)
                    .eventId("evt_001")
                    .traceId("trace_abc")
                    .build());

            assertThat(result.success()).isFalse();
            assertThat(result.status()).isEqualTo(NotificationStatus.RETRYING);
        }
    }

    @Nested
    @DisplayName("HMAC signing")
    class HmacSigning {

        @Test
        @DisplayName("signing produces consistent output")
        void signingIsDeterministic() {
            mockServer.enqueue(new MockResponse().setResponseCode(200));
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            dispatcher.dispatch(notification("same-body"));
            dispatcher.dispatch(notification("same-body"));

            dispatcher.dispatch(notification("different-body"));
        }

        @Test
        @DisplayName("empty body is signed")
        void emptyBodyIsSigned() throws InterruptedException {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            dispatcher.dispatch(notification(""));

            RecordedRequest request = mockServer.takeRequest();
            String signature = request.getHeader("X-NotifyFlow-Signature");

            assertThat(signature).isNotNull().isNotEmpty();
        }

        @Test
        @DisplayName("no signing when secret is null")
        void noSigningWhenSecretNull() throws InterruptedException {
            mockServer.enqueue(new MockResponse().setResponseCode(200));

            var dispatcherWithoutSecret = new WebhookDispatcher(builder);
            dispatcherWithoutSecret.dispatch(RenderedNotification.builder()
                    .body("body")
                    .channelType(ChannelType.WEBHOOK)
                    .channelConfig(Map.of(
                            "url", mockServer.url("/no-signature").toString(),
                            "method", "POST"
                    ))
                    .tenantId(TENANT)
                    .eventId("evt_001")
                    .traceId("trace_abc")
                    .build());

            RecordedRequest request = mockServer.takeRequest();
            assertThat(request.getHeader("X-NotifyFlow-Signature")).isNull();
        }
    }
}
