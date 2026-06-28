package com.notifyflow.api.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.api.infrastructure.persistence.NotificationLogEntity;
import com.notifyflow.api.infrastructure.persistence.NotificationLogRepository;
import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.NotificationStatus;
import com.notifyflow.common.domain.TenantId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class NotificationReplayService {

    private static final Logger log = LoggerFactory.getLogger(NotificationReplayService.class);
    private static final List<String> REPLAYABLE_STATUSES = List.of(
            NotificationStatus.FAILED.name(),
            NotificationStatus.DLQ.name()
    );

    private final NotificationLogRepository repository;
    private final KafkaTemplate<String, DomainEventEnvelope> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public NotificationReplayService(NotificationLogRepository repository,
                                      KafkaTemplate<String, DomainEventEnvelope> kafkaTemplate,
                                      ObjectMapper objectMapper) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public void replay(UUID notificationId) {
        NotificationLogEntity entity = repository.findByIdAndStatusIn(notificationId, REPLAYABLE_STATUSES)
                .orElseThrow(() -> new NotificationNotFoundOrNotReplayableException(notificationId));

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.readValue(entity.getPayload(), Map.class);

            String replayEventId = entity.getEventId() + "-replay-" + UUID.randomUUID().toString().substring(0, 8);

            DomainEventEnvelope replayEvent = DomainEventEnvelope.builder()
                    .eventId(replayEventId)
                    .eventType(entity.getEventType())
                    .tenantId(new TenantId(entity.getTenantId()))
                    .traceId("replay-" + UUID.randomUUID())
                    .occurredAt(entity.getCreatedAt())
                    .receivedAt(Instant.now())
                    .sourcePlatform(entity.getSourcePlatform())
                    .payload(payload)
                    .build();

            kafkaTemplate.send("domain.events", entity.getTenantId().toString(), replayEvent);

            log.info("Notification replayed — id={} eventId={} eventType={}",
                    notificationId, entity.getEventId(), entity.getEventType());

        } catch (Exception e) {
            log.error("Failed to replay notification — id={}", notificationId, e);
            throw new ReplayFailedException(notificationId, e);
        }
    }
}
