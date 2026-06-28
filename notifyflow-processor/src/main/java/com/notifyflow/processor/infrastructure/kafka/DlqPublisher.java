package com.notifyflow.processor.infrastructure.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.processor.application.MetricsService;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Component
public class DlqPublisher {

    private static final Logger log = LoggerFactory.getLogger(DlqPublisher.class);
    private static final String DLQ_TOPIC = "notify.dlq";

    private final KafkaTemplate<String, DomainEventEnvelope> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final MetricsService metrics;

    public DlqPublisher(KafkaTemplate<String, DomainEventEnvelope> kafkaTemplate,
                         ObjectMapper objectMapper,
                         MetricsService metrics) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.metrics = metrics;
    }

    public void publish(DomainEventEnvelope event, int attempt, String errorMessage, Exception cause) {
        MDC.put("traceId", event.traceId());
        MDC.put("eventId", event.eventId());

        try {
            Map<String, Object> dlqContext = new HashMap<>();
            dlqContext.put("originalEventId", event.eventId());
            dlqContext.put("originalEventType", event.eventType());
            dlqContext.put("failedAt", Instant.now().toString());
            dlqContext.put("attempts", attempt);
            dlqContext.put("errorMessage", errorMessage);
            if (cause != null) {
                dlqContext.put("exceptionClass", cause.getClass().getName());
                dlqContext.put("exceptionMessage", cause.getMessage());
            }

            DomainEventEnvelope dlqEvent = DomainEventEnvelope.builder()
                    .eventId(event.eventId() + "-dlq-" + System.currentTimeMillis())
                    .eventType(event.eventType())
                    .tenantId(event.tenantId())
                    .traceId(event.traceId())
                    .occurredAt(event.occurredAt())
                    .receivedAt(Instant.now())
                    .sourcePlatform(event.sourcePlatform())
                    .payload(dlqContext)
                    .rawPayload(event.rawPayload())
                    .build();

            ProducerRecord<String, DomainEventEnvelope> record = new ProducerRecord<>(
                    DLQ_TOPIC, event.tenantId().toString(), dlqEvent);
            record.headers().add("traceId", event.traceId().getBytes(StandardCharsets.UTF_8));
            record.headers().add("tenantId", event.tenantId().toString().getBytes(StandardCharsets.UTF_8));

            kafkaTemplate.send(record);

            metrics.incrementDlq(event.tenantId().toString());

            log.error("Published to DLQ — eventId={} attempt={} error={}",
                    event.eventId(), attempt, errorMessage);

        } catch (Exception e) {
            log.error("Failed to publish to DLQ — eventId={}", event.eventId(), e);
        } finally {
            MDC.remove("traceId");
            MDC.remove("eventId");
        }
    }
}
