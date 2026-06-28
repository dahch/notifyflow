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

import java.time.Duration;
import java.util.Map;

@Component
public class SlackDispatcher implements ChannelDispatcher {

    private static final Logger log = LoggerFactory.getLogger(SlackDispatcher.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final WebClient webClient;

    public SlackDispatcher(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    @Override
    public ChannelType supports() {
        return ChannelType.SLACK;
    }

    @Override
    public DispatchResult dispatch(RenderedNotification notification) {
        MDC.put("traceId", notification.traceId());
        MDC.put("eventId", notification.eventId());

        Map<String, Object> config = notification.channelConfig();
        String webhookUrl = (String) config.get("webhookUrl");

        long start = System.currentTimeMillis();

        try {
            Map<String, Object> slackMessage = Map.of("text", notification.body());

            HttpStatus status = webClient.post()
                    .uri(webhookUrl)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .bodyValue(slackMessage)
                    .retrieve()
                    .toBodilessEntity()
                    .map(response -> HttpStatus.valueOf(response.getStatusCode().value()))
                    .block(TIMEOUT);

            long durationMs = System.currentTimeMillis() - start;

            if (status != null && status.is2xxSuccessful()) {
                log.info("SLACK sent — url={} durationMs={}", webhookUrl, durationMs);
                return DispatchResult.sent(null, durationMs);
            }

            int statusCode = status != null ? status.value() : 0;
            log.warn("SLACK failed — url={} status={} durationMs={}", webhookUrl, statusCode, durationMs);
            return statusCode >= 500
                    ? DispatchResult.transientFailure("HTTP " + statusCode)
                    : DispatchResult.permanentFailure("HTTP " + statusCode);

        } catch (WebClientResponseException e) {
            long durationMs = System.currentTimeMillis() - start;
            log.warn("SLACK response error — url={} status={}", webhookUrl, e.getStatusCode().value());
            return e.getStatusCode().is5xxServerError()
                    ? DispatchResult.transientFailure(e.getMessage())
                    : DispatchResult.permanentFailure(e.getMessage());

        } catch (Exception e) {
            long durationMs = System.currentTimeMillis() - start;
            log.error("SLACK connection error — url={}", webhookUrl, e);
            return DispatchResult.transientFailure(e.getMessage());

        } finally {
            MDC.remove("traceId");
            MDC.remove("eventId");
        }
    }
}
