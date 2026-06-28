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
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class DiscordDispatcher implements ChannelDispatcher {

    private static final Logger log = LoggerFactory.getLogger(DiscordDispatcher.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final WebClient webClient;

    public DiscordDispatcher(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    @Override
    public ChannelType supports() {
        return ChannelType.DISCORD;
    }

    @Override
    public DispatchResult dispatch(RenderedNotification notification) {
        MDC.put("traceId", notification.traceId());
        MDC.put("eventId", notification.eventId());

        Map<String, Object> config = notification.channelConfig();
        String webhookUrl = (String) config.get("webhookUrl");

        long start = System.currentTimeMillis();

        try {
            Map<String, Object> discordMessage = buildDiscordMessage(notification);

            HttpStatus status = webClient.post()
                    .uri(webhookUrl)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .bodyValue(discordMessage)
                    .retrieve()
                    .toBodilessEntity()
                    .map(response -> HttpStatus.valueOf(response.getStatusCode().value()))
                    .block(TIMEOUT);

            long durationMs = System.currentTimeMillis() - start;

            if (status != null && (status.is2xxSuccessful() || status == HttpStatus.NO_CONTENT)) {
                log.info("DISCORD sent — durationMs={}", durationMs);
                return DispatchResult.sent(null, durationMs);
            }

            int statusCode = status != null ? status.value() : 0;
            log.warn("DISCORD failed — status={}", statusCode);
            return statusCode >= 500
                    ? DispatchResult.transientFailure("HTTP " + statusCode)
                    : DispatchResult.permanentFailure("HTTP " + statusCode);

        } catch (WebClientResponseException e) {
            log.warn("DISCORD response error — status={}", e.getStatusCode().value());
            return e.getStatusCode().is5xxServerError()
                    ? DispatchResult.transientFailure(e.getMessage())
                    : DispatchResult.permanentFailure(e.getMessage());

        } catch (Exception e) {
            log.error("DISCORD connection error", e);
            return DispatchResult.transientFailure(e.getMessage());

        } finally {
            MDC.remove("traceId");
            MDC.remove("eventId");
        }
    }

    private Map<String, Object> buildDiscordMessage(RenderedNotification notification) {
        return Map.of(
                "embeds", List.of(Map.of(
                        "title", notification.subject() != null ? notification.subject() : "Notification",
                        "description", truncate(notification.body(), 4096),
                        "color", 0x4F8FF7,
                        "timestamp", Instant.now().toString(),
                        "footer", Map.of("text", "NotifyFlow — evt:" + notification.eventId())
                ))
        );
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() > maxLength ? text.substring(0, maxLength - 3) + "..." : text;
    }
}
