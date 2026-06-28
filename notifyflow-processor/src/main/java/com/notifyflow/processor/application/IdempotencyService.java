package com.notifyflow.processor.application;

import com.notifyflow.common.domain.TenantId;
import com.notifyflow.processor.infrastructure.persistence.NotificationLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    private static final Duration TTL = Duration.ofHours(24);
    private static final String KEY_PREFIX = "idempotency:";

    private final StringRedisTemplate redisTemplate;
    private final NotificationLogRepository notificationLogRepository;
    private final MetricsService metrics;

    public IdempotencyService(StringRedisTemplate redisTemplate,
                               NotificationLogRepository notificationLogRepository,
                               MetricsService metrics) {
        this.redisTemplate = redisTemplate;
        this.notificationLogRepository = notificationLogRepository;
        this.metrics = metrics;
    }

    public boolean isDuplicate(TenantId tenantId, String eventId) {
        String key = buildKey(tenantId, eventId);

        try {
            Boolean exists = redisTemplate.hasKey(key);
            if (Boolean.TRUE.equals(exists)) {
                log.debug("Duplicate detected via Redis — tenant={} eventId={}", tenantId, eventId);
                metrics.incrementDuplicate(tenantId.toString());
                return true;
            }
            redisTemplate.opsForValue().set(key, "1", TTL);
            return false;
        } catch (Exception e) {
            log.warn("Redis unavailable, falling back to PostgreSQL — tenant={} eventId={}", tenantId, eventId);
            return checkDuplicatePostgres(tenantId, eventId);
        }
    }

    private boolean checkDuplicatePostgres(TenantId tenantId, String eventId) {
        boolean exists = notificationLogRepository.existsByTenantIdAndEventId(tenantId.value(), eventId);
        if (exists) {
            log.debug("Duplicate detected via PostgreSQL — tenant={} eventId={}", tenantId, eventId);
            metrics.incrementDuplicate(tenantId.toString());
        }
        return exists;
    }

    private String buildKey(TenantId tenantId, String eventId) {
        return KEY_PREFIX + tenantId.value() + ":" + eventId;
    }
}
