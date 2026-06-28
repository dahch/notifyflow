package com.notifyflow.api.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.TenantId;
import com.notifyflow.common.dto.EventMessageDto;
import com.notifyflow.common.dto.EventResponseDto;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class EventIngestionService {

    private static final Logger log = LoggerFactory.getLogger(EventIngestionService.class);
    private static final String TOPIC = "domain.events";
    private static final Duration MAX_CLOCK_SKEW = Duration.ofHours(24);

    private final KafkaTemplate<String, DomainEventEnvelope> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public EventIngestionService(KafkaTemplate<String, DomainEventEnvelope> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public EventResponseDto ingest(EventMessageDto dto, String tenantIdStr, String traceId) {
        TenantId tenantId = TenantId.fromString(tenantIdStr);

        validateOccurredAt(dto.occurredAt());

        String eventId = dto.eventId();
        if (eventId == null || eventId.isBlank()) {
            eventId = UUID.randomUUID().toString();
        }

        DomainEventEnvelope envelope = DomainEventEnvelope.builder()
                .eventId(eventId)
                .eventType(dto.eventType())
                .tenantId(tenantId)
                .traceId(traceId)
                .occurredAt(dto.occurredAt())
                .receivedAt(Instant.now())
                .payload(dto.payload())
                .build();

        ProducerRecord<String, DomainEventEnvelope> record = new ProducerRecord<>(
                TOPIC, tenantId.toString(), envelope);
        record.headers().add("traceId", traceId.getBytes(StandardCharsets.UTF_8));
        record.headers().add("tenantId", tenantIdStr.getBytes(StandardCharsets.UTF_8));

        kafkaTemplate.send(record);

        log.info("Event accepted — eventId={} eventType={} tenant={} traceId={}",
                eventId, dto.eventType(), tenantId, traceId);

        return new EventResponseDto(eventId, "ACCEPTED", traceId);
    }

    private void validateOccurredAt(Instant occurredAt) {
        Instant now = Instant.now();
        if (occurredAt.isBefore(now.minus(MAX_CLOCK_SKEW))) {
            throw new IllegalArgumentException("occurredAt is too far in the past (max 24h)");
        }
        if (occurredAt.isAfter(now.plus(MAX_CLOCK_SKEW))) {
            throw new IllegalArgumentException("occurredAt is too far in the future (max 24h)");
        }
    }
}
