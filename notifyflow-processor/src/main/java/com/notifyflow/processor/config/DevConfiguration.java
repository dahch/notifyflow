package com.notifyflow.processor.config;

import com.notifyflow.common.domain.TenantId;
import com.notifyflow.processor.domain.routing.Rule;
import com.notifyflow.processor.domain.routing.RuleRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.Collections;
import java.util.List;

@Configuration
@Profile("!production")
public class DevConfiguration {

    @Bean
    public RuleRepository ruleRepository() {
        return new RuleRepository() {
            @Override
            public List<Rule> findActiveByTenantAndEventType(TenantId tenantId, String eventType) {
                return Collections.emptyList();
            }
        };
    }
}
