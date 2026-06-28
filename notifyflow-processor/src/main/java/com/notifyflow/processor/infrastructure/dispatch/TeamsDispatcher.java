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
public class TeamsDispatcher implements ChannelDispatcher {

    private static final Logger log = LoggerFactory.getLogger(TeamsDispatcher.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final WebClient webClient;

    public TeamsDispatcher(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    @Override
    public ChannelType supports() {
        return ChannelType.TEAMS;
    }

    @Override
    public DispatchResult dispatch(RenderedNotification notification) {
        MDC.put("traceId", notification.traceId());
        MDC.put("eventId", notification.eventId());

        Map<String, Object> config = notification.channelConfig();
        String webhookUrl = (String) config.get("webhookUrl");

        long start = System.currentTimeMillis();

        try {
            Map<String, Object> adaptiveCard = buildAdaptiveCard(notification.body());

            HttpStatus status = webClient.post()
                    .uri(webhookUrl)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .bodyValue(adaptiveCard)
                    .retrieve()
                    .toBodilessEntity()
                    .map(response -> HttpStatus.valueOf(response.getStatusCode().value()))
                    .block(TIMEOUT);

            long durationMs = System.currentTimeMillis() - start;

            if (status != null && status.is2xxSuccessful()) {
                log.info("TEAMS sent — durationMs={}", durationMs);
                return DispatchResult.sent(null, durationMs);
            }

            int statusCode = status != null ? status.value() : 0;
            log.warn("TEAMS failed — status={}", statusCode);
            return statusCode >= 500
                    ? DispatchResult.transientFailure("HTTP " + statusCode)
                    : DispatchResult.permanentFailure("HTTP " + statusCode);

        } catch (WebClientResponseException e) {
            log.warn("TEAMS response error — status={}", e.getStatusCode().value());
            return e.getStatusCode().is5xxServerError()
                    ? DispatchResult.transientFailure(e.getMessage())
                    : DispatchResult.permanentFailure(e.getMessage());

        } catch (Exception e) {
            log.error("TEAMS connection error", e);
            return DispatchResult.transientFailure(e.getMessage());

        } finally {
            MDC.remove("traceId");
            MDC.remove("eventId");
        }
    }

    private Map<String, Object> buildAdaptiveCard(String body) {
        return Map.of(
                "type", "message",
                "attachments", java.util.List.of(Map.of(
                        "contentType", "application/vnd.microsoft.card.adaptive",
                        "content", Map.of(
                                "type", "AdaptiveCard",
                                "version", "1.4",
                                "body", java.util.List.of(
                                        Map.of("type", "TextBlock", "text", body, "wrap", true)
                                )
                        )
                ))
        );
    }
}
