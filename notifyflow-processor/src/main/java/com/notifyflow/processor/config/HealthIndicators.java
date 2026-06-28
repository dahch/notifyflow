package com.notifyflow.processor.config;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.DescribeClusterOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.kafka.core.KafkaAdmin;

import java.util.Properties;
import java.util.concurrent.TimeUnit;

@Configuration
public class HealthIndicators {

    private static final Logger log = LoggerFactory.getLogger(HealthIndicators.class);

    @Bean
    public HealthIndicator kafkaHealthIndicator(KafkaAdmin kafkaAdmin) {
        return () -> {
            try {
                Properties props = new Properties();
                kafkaAdmin.getConfigurationProperties().forEach((k, v) -> props.put(k, v));

                try (AdminClient adminClient = AdminClient.create(props)) {
                    adminClient.describeCluster(
                            new DescribeClusterOptions().timeoutMs(5000)
                    ).clusterId().get(5, TimeUnit.SECONDS);
                }

                return Health.up()
                        .withDetail("bootstrapServers", kafkaAdmin.getConfigurationProperties()
                                .get("bootstrap.servers"))
                        .build();

            } catch (Exception e) {
                log.warn("Kafka health check failed", e);
                return Health.down()
                        .withDetail("error", e.getMessage())
                        .build();
            }
        };
    }

    @Bean
    public HealthIndicator redisHealthIndicator(RedisConnectionFactory redisConnectionFactory) {
        return () -> {
            try {
                String ping = redisConnectionFactory.getConnection().ping();
                return Health.up()
                        .withDetail("ping", ping)
                        .build();
            } catch (Exception e) {
                log.warn("Redis health check failed", e);
                return Health.down()
                        .withDetail("error", e.getMessage())
                        .build();
            }
        };
    }
}
