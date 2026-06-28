package com.notifyflow.processor.application;

import com.notifyflow.common.domain.TenantId;
import com.notifyflow.processor.infrastructure.persistence.NotificationLogRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("IdempotencyService")
@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    private static final TenantId TENANT = TenantId.random();
    private static final String EVENT_ID = "evt_test_123";

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private NotificationLogRepository notificationLogRepository;

    @Mock
    private MetricsService metrics;

    @Nested
    @DisplayName("Redis path")
    class RedisPath {

        @Test
        @DisplayName("new event → not duplicate → stores key in Redis")
        void newEventNotDuplicate() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(redisTemplate.hasKey(anyString())).thenReturn(false);

            IdempotencyService service = new IdempotencyService(redisTemplate, notificationLogRepository, metrics);

            boolean result = service.isDuplicate(TENANT, EVENT_ID);

            assertThat(result).isFalse();
            verify(valueOperations).set(anyString(), eq("1"), eq(Duration.ofHours(24)));
        }

        @Test
        @DisplayName("existing event → duplicate")
        void existingEventIsDuplicate() {
            when(redisTemplate.hasKey(anyString())).thenReturn(true);

            IdempotencyService service = new IdempotencyService(redisTemplate, notificationLogRepository, metrics);

            boolean result = service.isDuplicate(TENANT, EVENT_ID);

            assertThat(result).isTrue();
            verify(redisTemplate, never()).opsForValue();
        }
    }

    @Nested
    @DisplayName("PostgreSQL fallback")
    class PostgresFallback {

        @Test
        @DisplayName("Redis unavailable → falls back to PostgreSQL")
        void fallsBackToPostgres() {
            when(redisTemplate.hasKey(anyString())).thenThrow(new RuntimeException("Connection refused"));
            when(notificationLogRepository.existsByTenantIdAndEventId(TENANT.value(), EVENT_ID)).thenReturn(false);

            IdempotencyService service = new IdempotencyService(redisTemplate, notificationLogRepository, metrics);

            boolean result = service.isDuplicate(TENANT, EVENT_ID);

            assertThat(result).isFalse();
            verify(notificationLogRepository).existsByTenantIdAndEventId(TENANT.value(), EVENT_ID);
        }

        @Test
        @DisplayName("Redis unavailable but event exists in PostgreSQL → duplicate")
        void postgresFallbackDuplicate() {
            when(redisTemplate.hasKey(anyString())).thenThrow(new RuntimeException("Connection refused"));
            when(notificationLogRepository.existsByTenantIdAndEventId(TENANT.value(), EVENT_ID)).thenReturn(true);

            IdempotencyService service = new IdempotencyService(redisTemplate, notificationLogRepository, metrics);

            boolean result = service.isDuplicate(TENANT, EVENT_ID);

            assertThat(result).isTrue();
        }
    }
}
