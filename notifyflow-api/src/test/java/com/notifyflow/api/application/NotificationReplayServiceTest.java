package com.notifyflow.api.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.api.infrastructure.persistence.NotificationLogEntity;
import com.notifyflow.api.infrastructure.persistence.NotificationLogRepository;
import com.notifyflow.common.domain.DomainEventEnvelope;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("NotificationReplayService")
@ExtendWith(MockitoExtension.class)
class NotificationReplayServiceTest {

    @Mock
    private NotificationLogRepository repository;

    @Mock
    private KafkaTemplate<String, DomainEventEnvelope> kafkaTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Nested
    @DisplayName("replay")
    class Replay {

        @Test
        @DisplayName("replay publishes to domain.events topic")
        void replayPublishesToDomainEvents() throws Exception {
            UUID notificationId = UUID.randomUUID();
            NotificationLogEntity entity = new NotificationLogEntity();
            entity.setId(notificationId);
            entity.setTenantId(UUID.randomUUID());
            entity.setEventId("evt_001");
            entity.setEventType("payment.failed");
            entity.setStatus("FAILED");
            entity.setPayload(objectMapper.writeValueAsString(Map.of("amount", 1500)));
            entity.setCreatedAt(Instant.now());

            when(repository.findByIdAndStatusIn(eq(notificationId), any()))
                    .thenReturn(Optional.of(entity));

            NotificationReplayService service = new NotificationReplayService(repository, kafkaTemplate, objectMapper);

            service.replay(notificationId);

            verify(kafkaTemplate).send(eq("domain.events"), any(), any());
        }

        @Test
        @DisplayName("replay throws if notification not found or not replayable")
        void throwsIfNotFoundOrNotReplayable() {
            UUID notificationId = UUID.randomUUID();

            when(repository.findByIdAndStatusIn(eq(notificationId), any()))
                    .thenReturn(Optional.empty());

            NotificationReplayService service = new NotificationReplayService(repository, kafkaTemplate, objectMapper);

            assertThatThrownBy(() -> service.replay(notificationId))
                    .isInstanceOf(NotificationNotFoundOrNotReplayableException.class);
        }
    }
}
