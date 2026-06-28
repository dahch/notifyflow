package com.notifyflow.processor.infrastructure.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.TenantId;
import com.notifyflow.processor.application.MetricsService;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("DlqPublisher")
@ExtendWith(MockitoExtension.class)
class DlqPublisherTest {

    private static final TenantId TENANT = new TenantId(UUID.randomUUID());

    @Mock
    private KafkaTemplate<String, DomainEventEnvelope> kafkaTemplate;

    @Mock
    private ObjectMapper objectMapper;

    @Captor
    private ArgumentCaptor<ProducerRecord<String, DomainEventEnvelope>> recordCaptor;

    @Nested
    @DisplayName("publish")
    class Publish {

        @Test
        @DisplayName("publishes to notify.dlq topic with headers")
        void publishesToDlqTopicWithHeaders() {
            when(kafkaTemplate.send(any(ProducerRecord.class)))
                    .thenReturn(CompletableFuture.completedFuture(new SendResult<>(null, null)));

            DlqPublisher publisher = new DlqPublisher(kafkaTemplate, new ObjectMapper(), mock(MetricsService.class));

            DomainEventEnvelope event = DomainEventEnvelope.builder()
                    .eventId("evt_fail")
                    .eventType("payment.failed")
                    .tenantId(TENANT)
                    .traceId("trace_fail")
                    .occurredAt(Instant.now())
                    .receivedAt(Instant.now())
                    .payload(Map.of("amount", 1500))
                    .build();

            publisher.publish(event, 3, "SMTP timeout", new RuntimeException("Connection refused"));

            verify(kafkaTemplate).send(recordCaptor.capture());

            ProducerRecord<String, DomainEventEnvelope> record = recordCaptor.getValue();
            assertThat(record.topic()).isEqualTo("notify.dlq");
            assertThat(record.key()).isEqualTo(TENANT.toString());
            assertThat(record.value().tenantId()).isEqualTo(TENANT);

            var payload = record.value().payload();
            assertThat(payload).containsEntry("errorMessage", "SMTP timeout");
            assertThat(payload).containsEntry("attempts", 3);

            var headers = record.headers();
            assertThat(headers.lastHeader("traceId")).isNotNull();
            assertThat(headers.lastHeader("tenantId")).isNotNull();
        }
    }
}
