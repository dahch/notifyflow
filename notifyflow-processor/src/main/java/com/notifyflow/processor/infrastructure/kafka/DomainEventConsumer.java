package com.notifyflow.processor.infrastructure.kafka;

import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.processor.application.EventProcessorService;
import com.notifyflow.processor.application.MetricsService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class DomainEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(DomainEventConsumer.class);

    private final EventProcessorService processorService;
    private final MetricsService metrics;

    public DomainEventConsumer(EventProcessorService processorService, MetricsService metrics) {
        this.processorService = processorService;
        this.metrics = metrics;
    }

    @KafkaListener(topics = "domain.events", groupId = "notifyflow-processor")
    @Retryable(
            maxAttempts = 3,
            backoff = @Backoff(delay = 2000, multiplier = 2.0, maxDelay = 30000)
    )
    public void consume(@Payload DomainEventEnvelope event,
                        @Header(KafkaHeaders.RECEIVED_KEY) String key,
                        @Header(value = "traceId", required = false) byte[] headerTraceId) {
        String traceId = headerTraceId != null ? new String(headerTraceId, StandardCharsets.UTF_8) : event.traceId();
        MDC.put("traceId", traceId);
        MDC.put("tenantId", event.tenantId().toString());
        MDC.put("eventId", event.eventId());

        metrics.incrementEventsReceived(
                event.tenantId().toString(),
                event.eventType(),
                event.sourcePlatform() != null ? event.sourcePlatform() : "direct");

        try {
            log.info("Received event — eventType={} sourcePlatform={}",
                    event.eventType(), event.sourcePlatform());
            processorService.process(event);
            log.info("Event processed — eventId={} eventType={}", event.eventId(), event.eventType());
        } finally {
            MDC.remove("traceId");
            MDC.remove("tenantId");
            MDC.remove("eventId");
        }
    }
}
