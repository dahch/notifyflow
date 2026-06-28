package com.notifyflow.processor.infrastructure.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.processor.application.EventProcessorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class ScheduledEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ScheduledEventConsumer.class);

    private final EventProcessorService processorService;

    public ScheduledEventConsumer(EventProcessorService processorService) {
        this.processorService = processorService;
    }

    @KafkaListener(topics = "notify.scheduled", groupId = "notifyflow-scheduled-processor")
    public void consume(DomainEventEnvelope event) {
        MDC.put("traceId", event.traceId());
        MDC.put("tenantId", event.tenantId().toString());
        MDC.put("eventId", event.eventId());

        try {
            log.info("Processing scheduled event — eventId={} eventType={}",
                    event.eventId(), event.eventType());
            processorService.process(event);
            log.info("Scheduled event dispatched — eventId={}", event.eventId());
        } finally {
            MDC.remove("traceId");
            MDC.remove("tenantId");
            MDC.remove("eventId");
        }
    }
}
