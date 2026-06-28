package com.notifyflow.processor.infrastructure.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.common.domain.TenantId;
import com.notifyflow.common.domain.condition.ConditionNode;
import com.notifyflow.processor.domain.routing.Rule;
import com.notifyflow.processor.domain.routing.RuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
@Primary
public class JpaRuleRepository implements RuleRepository {

    private static final Logger log = LoggerFactory.getLogger(JpaRuleRepository.class);

    private final NotificationRuleRepository ruleRepo;
    private final ObjectMapper objectMapper;

    public JpaRuleRepository(NotificationRuleRepository ruleRepo, ObjectMapper objectMapper) {
        this.ruleRepo = ruleRepo;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<Rule> findActiveByTenantAndEventType(TenantId tenantId, String eventType) {
        var entities = ruleRepo.findByTenantIdAndEventTypeAndActiveTrue(tenantId.value(), eventType);
        List<Rule> rules = new ArrayList<>();

        for (var e : entities) {
            Rule rule = new Rule(
                    e.getId(),
                    tenantId,
                    e.getName(),
                    e.getEventType(),
                    parseConditions(e.getConditions()),
                    e.getChannelIds(),
                    e.getTemplate(),
                    e.getPriority(),
                    e.isActive(),
                    e.getScheduleTz(),
                    e.getScheduleDays(),
                    e.getScheduleFrom(),
                    e.getScheduleUntil(),
                    e.getRateLimitMax(),
                    parseRateLimitSeconds(e.getRateLimitPer())
            );
            rules.add(rule);
        }

        log.debug("Loaded {} rules for tenant={} eventType={}", rules.size(), tenantId, eventType);
        return rules;
    }

    private ConditionNode parseConditions(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, ConditionNode.class);
        } catch (Exception e) {
            log.warn("Failed to parse conditions JSONB: {}", json, e);
            return null;
        }
    }

    private Long parseRateLimitSeconds(String interval) {
        if (interval == null) return null;
        try {
            Object pgInterval = objectMapper.readValue("\"" + interval + "\"", Object.class);
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
