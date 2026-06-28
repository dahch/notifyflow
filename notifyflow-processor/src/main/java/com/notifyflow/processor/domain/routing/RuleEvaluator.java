package com.notifyflow.processor.domain.routing;

import com.github.benmanes.caffeine.cache.Cache;
import com.notifyflow.common.domain.TenantId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
public class RuleEvaluator {

    private static final Logger log = LoggerFactory.getLogger(RuleEvaluator.class);

    private final RuleRepository ruleRepository;
    private final ConditionEvaluator conditionEvaluator;
    private final Cache<String, List<Rule>> ruleCache;

    public RuleEvaluator(RuleRepository ruleRepository,
                         ConditionEvaluator conditionEvaluator,
                         Cache<String, List<Rule>> ruleCache) {
        this.ruleRepository = ruleRepository;
        this.conditionEvaluator = conditionEvaluator;
        this.ruleCache = ruleCache;
    }

    public List<RuleEvaluationResult> evaluate(TenantId tenantId, String eventType, Map<String, Object> payload) {
        MDC.put("eventType", eventType);

        try {
            List<Rule> rules = loadRules(tenantId, eventType);
            if (rules.isEmpty()) {
                log.debug("No rules found for tenant={} eventType={}", tenantId, eventType);
                return Collections.emptyList();
            }

            List<RuleEvaluationResult> results = new ArrayList<>();
            for (Rule rule : rules) {
                if (conditionEvaluator.evaluate(rule.conditions(), payload)) {
                    String renderedMessage = renderTemplate(rule.template(), payload);
                    results.add(RuleEvaluationResult.matched(rule, renderedMessage));
                    log.debug("Rule matched — ruleId={} name={} eventType={}", rule.id(), rule.name(), rule.eventType());
                }
            }

            log.info("Rule evaluation complete — tenant={} eventType={} totalRules={} matched={}",
                    tenantId, eventType, rules.size(), results.size());
            return results;
        } finally {
            MDC.remove("eventType");
        }
    }

    public void invalidateCache(TenantId tenantId, String eventType) {
        String cacheKey = buildCacheKey(tenantId, eventType);
        ruleCache.invalidate(cacheKey);
        log.info("Cache invalidated for tenant={} eventType={}", tenantId, eventType);
    }

    public void invalidateAllCache() {
        ruleCache.invalidateAll();
        log.info("Rule cache fully invalidated");
    }

    private List<Rule> loadRules(TenantId tenantId, String eventType) {
        String cacheKey = buildCacheKey(tenantId, eventType);

        List<Rule> rules = ruleCache.get(cacheKey, k -> {
            log.debug("Cache miss — loading rules for tenant={} eventType={}", tenantId, eventType);
            List<Rule> loaded = new ArrayList<>(ruleRepository.findActiveByTenantAndEventType(tenantId, eventType));
            loaded.sort(Comparator.comparingInt(Rule::priority).reversed());
            return Collections.unmodifiableList(loaded);
        });

        return rules != null ? rules : Collections.emptyList();
    }

    private String buildCacheKey(TenantId tenantId, String eventType) {
        return tenantId.toString() + ":" + eventType;
    }

    String renderTemplate(String template, Map<String, Object> payload) {
        if (template == null || template.isBlank()) {
            return "";
        }
        String result = template;
        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            String placeholder = "{{payload." + entry.getKey() + "}}";
            String value = entry.getValue() != null ? entry.getValue().toString() : "";
            result = result.replace(placeholder, value);
        }
        return result;
    }
}
