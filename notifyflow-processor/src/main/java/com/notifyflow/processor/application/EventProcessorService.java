package com.notifyflow.processor.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.NotificationStatus;
import com.notifyflow.common.domain.RenderedNotification;
import com.notifyflow.processor.domain.routing.RuleEvaluationResult;
import com.notifyflow.processor.domain.routing.RuleEvaluator;
import com.notifyflow.processor.infrastructure.dispatch.ChannelDispatcher;
import com.notifyflow.processor.infrastructure.dispatch.DispatcherRegistry;
import com.notifyflow.processor.infrastructure.kafka.DlqPublisher;
import com.notifyflow.processor.infrastructure.persistence.NotificationLogEntity;
import com.notifyflow.processor.infrastructure.persistence.NotificationLogRepository;
import com.notifyflow.processor.infrastructure.dispatch.DispatchTransientException;
import com.notifyflow.processor.infrastructure.dispatch.DispatchPermanentException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class EventProcessorService {

    private static final Logger log = LoggerFactory.getLogger(EventProcessorService.class);

    private final IdempotencyService idempotencyService;
    private final RuleEvaluator ruleEvaluator;
    private final ScheduleCheckerService scheduleCheckerService;
    private final DispatcherRegistry dispatcherRegistry;
    private final DlqPublisher dlqPublisher;
    private final NotificationLogRepository notificationLogRepository;
    private final ObjectMapper objectMapper;
    private final MetricsService metrics;
    private final RetryTemplate dispatchRetryTemplate;

    public EventProcessorService(IdempotencyService idempotencyService,
                                  RuleEvaluator ruleEvaluator,
                                  ScheduleCheckerService scheduleCheckerService,
                                  DispatcherRegistry dispatcherRegistry,
                                  DlqPublisher dlqPublisher,
                                  NotificationLogRepository notificationLogRepository,
                                  ObjectMapper objectMapper,
                                  MetricsService metrics,
                                  RetryTemplate dispatchRetryTemplate) {
        this.idempotencyService = idempotencyService;
        this.ruleEvaluator = ruleEvaluator;
        this.scheduleCheckerService = scheduleCheckerService;
        this.dispatcherRegistry = dispatcherRegistry;
        this.dlqPublisher = dlqPublisher;
        this.notificationLogRepository = notificationLogRepository;
        this.objectMapper = objectMapper;
        this.metrics = metrics;
        this.dispatchRetryTemplate = dispatchRetryTemplate;
    }

    public void process(DomainEventEnvelope event) {
        if (idempotencyService.isDuplicate(event.tenantId(), event.eventId())) {
            log.info("Duplicate event skipped — eventId={}", event.eventId());
            writeLog(event, null, null, NotificationStatus.DUPLICATE, 1, null);
            return;
        }

        long start = System.currentTimeMillis();
        var results = ruleEvaluator.evaluate(event.tenantId(), event.eventType(), event.payload());
        metrics.recordRoutingDuration(System.currentTimeMillis() - start);

        for (RuleEvaluationResult result : results) {
            if (!scheduleCheckerService.isWithinWindow(result.rule(), Instant.now())) {
                Instant activationTime = scheduleCheckerService.computeNextActivation(result.rule(), Instant.now());
                writeLog(event, result, null, NotificationStatus.SCHEDULED, 1, null);
                metrics.setScheduledPending(event.tenantId().toString(), 1);
                log.info("Event scheduled — eventId={} rule={} activationTime={}",
                        event.eventId(), result.rule().name(), activationTime);
                continue;
            }

            for (UUID channelId : result.targetChannelIds()) {
                dispatchWithRetry(event, result, channelId);
            }
        }
    }

    private void dispatchWithRetry(DomainEventEnvelope event, RuleEvaluationResult result, UUID channelId) {
        var channelType = findChannelType(channelId);

        try {
            dispatchRetryTemplate.execute(ctx -> {
                dispatchToChannel(event, result, channelId, ctx.getRetryCount() + 1);
                return null;
            }, ctx -> {
                int attempt = ctx.getRetryCount() + 1;
                log.error("Dispatch exhausted retries — eventId={} channelId={} attempt={}",
                        event.eventId(), channelId, attempt);
                dlqPublisher.publish(event, attempt,
                        ctx.getLastThrowable() != null ? ctx.getLastThrowable().getMessage() : "Unknown error",
                        (Exception) ctx.getLastThrowable());
                writeLog(event, result, channelId, NotificationStatus.DLQ, attempt,
                        ctx.getLastThrowable() != null ? ctx.getLastThrowable().getMessage() : null);
                return null;
            });
        } catch (Exception e) {
            log.error("Dispatch failed permanently — eventId={} channelId={}", event.eventId(), channelId, e);
            writeLog(event, result, channelId, NotificationStatus.FAILED, 3, e.getMessage());
        }
    }

    private void dispatchToChannel(DomainEventEnvelope event, RuleEvaluationResult result, UUID channelId, int attempt) {
        try {
            ChannelDispatcher dispatcher = dispatcherRegistry.get(findChannelType(channelId));
            String provider = extractProvider(result, dispatcher.supports());

            RenderedNotification notification = RenderedNotification.builder()
                    .body(result.renderedMessage())
                    .subject(result.renderedMessage() != null && !result.renderedMessage().isBlank()
                            ? result.renderedMessage().substring(0, Math.min(result.renderedMessage().length(), 80))
                            : result.rule().name())
                    .channelType(dispatcher.supports())
                    .channelConfig(Map.of())
                    .tenantId(event.tenantId())
                    .eventId(event.eventId())
                    .traceId(event.traceId())
                    .build();

            long start = System.currentTimeMillis();
            var dispatchResult = dispatcher.dispatch(notification);
            long durationMs = System.currentTimeMillis() - start;

            metrics.recordDispatchDuration(
                    dispatcher.supports().name(), provider, durationMs);

            var status = dispatchResult.success() ? NotificationStatus.SENT : dispatchResult.status();
            metrics.incrementNotificationDispatched(
                    event.tenantId().toString(),
                    dispatcher.supports().name(),
                    provider,
                    status.name());

            writeLog(event, result, channelId, status, attempt, dispatchResult.errorMessage());

            if (!dispatchResult.success()) {
                if (dispatchResult.status() == NotificationStatus.RETRYING) {
                    throw new DispatchTransientException(dispatchResult.errorMessage());
                } else {
                    throw new DispatchPermanentException(dispatchResult.errorMessage());
                }
            }

        } catch (DispatchTransientException | DispatchPermanentException e) {
            throw e;
        } catch (Exception e) {
            writeLog(event, result, channelId, NotificationStatus.FAILED, attempt, e.getMessage());
            throw new DispatchTransientException("Unexpected dispatch error", e);
        }
    }

    private String extractProvider(RuleEvaluationResult result, com.notifyflow.common.domain.ChannelType channelType) {
        if (channelType == com.notifyflow.common.domain.ChannelType.EMAIL) {
            return "smtp";
        }
        return null;
    }

    private com.notifyflow.common.domain.ChannelType findChannelType(UUID channelId) {
        return com.notifyflow.common.domain.ChannelType.EMAIL;
    }

    private void writeLog(DomainEventEnvelope event, RuleEvaluationResult result, UUID channelId,
                          NotificationStatus status, int attempt, String errorMessage) {
        try {
            NotificationLogEntity entity = new NotificationLogEntity();
            entity.setId(UUID.randomUUID());
            entity.setTenantId(event.tenantId().value());
            entity.setRuleId(result != null ? result.rule().id() : null);
            entity.setChannelId(channelId);
            entity.setEventId(event.eventId());
            entity.setEventType(event.eventType());
            entity.setSourcePlatform(event.sourcePlatform());
            entity.setStatus(status.name());
            entity.setAttempt(attempt);
            entity.setErrorMessage(errorMessage);
            entity.setPayload(objectMapper.writeValueAsString(event.payload()));
            entity.setRawPayload(event.rawPayload() != null ? objectMapper.writeValueAsString(event.rawPayload()) : null);
            entity.setDispatchedAt(status == NotificationStatus.SENT ? Instant.now() : null);
            entity.setCreatedAt(Instant.now());
            notificationLogRepository.save(entity);
        } catch (Exception e) {
            log.error("Failed to write notification log — eventId={}", event.eventId(), e);
        }
    }
}
