package com.notifyflow.processor.config;

import com.notifyflow.processor.infrastructure.dispatch.DispatchPermanentException;
import com.notifyflow.processor.infrastructure.dispatch.DispatchTransientException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.retry.support.RetryTemplate;

@Configuration
@EnableRetry
public class RetryConfig {

    @Bean
    public RetryTemplate dispatchRetryTemplate() {
        return RetryTemplate.builder()
                .maxAttempts(3)
                .exponentialBackoff(2000, 2.0, 30000)
                .retryOn(DispatchTransientException.class)
                .build();
    }
}
