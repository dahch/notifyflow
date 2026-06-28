package com.notifyflow.processor.infrastructure.dispatch;

import com.notifyflow.common.domain.ChannelType;
import com.notifyflow.common.domain.DispatchResult;
import com.notifyflow.common.domain.RenderedNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;

@Component
public class WebhookDispatcher implements ChannelDispatcher {

    private static final Logger log = LoggerFactory.getLogger(WebhookDispatcher.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final WebClient webClient;

    public WebhookDispatcher(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    @Override
    public ChannelType supports() {
        return ChannelType.WEBHOOK;
    }

    @Override
    public DispatchResult dispatch(RenderedNotification notification) {
        MDC.put("traceId", notification.traceId());
        MDC.put("eventId", notification.eventId());

        Map<String, Object> config = notification.channelConfig();
        String url = (String) config.get("url");
        String method = (String) config.getOrDefault("method", "POST");
        String signingSecret = (String) config.get("signingSecret");
        String signatureHeader = (String) config.getOrDefault("signatureHeader", "X-NotifyFlow-Signature");
        @SuppressWarnings("unchecked")
        Map<String, String> headers = (Map<String, String>) config.get("headers");

        long start = System.currentTimeMillis();

        try {
            WebClient.RequestBodySpec request = webClient.method(org.springframework.http.HttpMethod.valueOf(method.toUpperCase()))
                    .uri(url)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON);

            if (headers != null) {
                headers.forEach(request::header);
            }

            String signature = signPayload(notification.body(), signingSecret);
            if (signature != null) {
                request.header(signatureHeader, signature);
            }

            HttpStatus status = request.bodyValue(notification.body())
                    .retrieve()
                    .toBodilessEntity()
                    .map(response -> HttpStatus.valueOf(response.getStatusCode().value()))
                    .block(TIMEOUT);

            long durationMs = System.currentTimeMillis() - start;

            if (status != null && status.is2xxSuccessful()) {
                log.info("WEBHOOK sent — url={} status={} durationMs={}", url, status.value(), durationMs);
                return DispatchResult.sent(null, durationMs);
            }

            int statusCode = status != null ? status.value() : 0;
            log.warn("WEBHOOK failed — url={} status={} durationMs={}", url, statusCode, durationMs);
            return statusCode >= 500
                    ? DispatchResult.transientFailure("HTTP " + statusCode)
                    : DispatchResult.permanentFailure("HTTP " + statusCode);

        } catch (WebClientResponseException e) {
            long durationMs = System.currentTimeMillis() - start;
            log.warn("WEBHOOK response error — url={} status={} durationMs={}", url, e.getStatusCode().value(), durationMs);
            return e.getStatusCode().is5xxServerError()
                    ? DispatchResult.transientFailure(e.getMessage())
                    : DispatchResult.permanentFailure(e.getMessage());

        } catch (Exception e) {
            long durationMs = System.currentTimeMillis() - start;
            log.error("WEBHOOK connection error — url={} durationMs={}", url, durationMs, e);
            return DispatchResult.transientFailure(e.getMessage());

        } finally {
            MDC.remove("traceId");
            MDC.remove("eventId");
        }
    }

    String signPayload(String payload, String secret) {
        if (secret == null || secret.isBlank()) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] signature = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(signature);
        } catch (Exception e) {
            log.error("Failed to sign webhook payload", e);
            return null;
        }
    }
}
