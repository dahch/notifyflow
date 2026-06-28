package com.notifyflow.processor.domain.routing;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.notifyflow.common.domain.Operator;
import com.notifyflow.common.domain.TenantId;
import com.notifyflow.common.domain.condition.ConditionNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("RuleEvaluator")
@ExtendWith(MockitoExtension.class)
class RuleEvaluatorTest {

    private static final TenantId TENANT = TenantId.random();
    private static final UUID CHANNEL_ID = UUID.randomUUID();
    private static final UUID RULE_ID = UUID.randomUUID();

    @Mock
    private RuleRepository ruleRepository;

    private Cache<String, List<Rule>> ruleCache;
    private RuleEvaluator evaluator;

    @BeforeEach
    void setUp() {
        ruleCache = Caffeine.newBuilder()
                .expireAfterWrite(30, TimeUnit.SECONDS)
                .maximumSize(100)
                .build();
        evaluator = new RuleEvaluator(ruleRepository, new RecursiveConditionEvaluator(), ruleCache);
    }

    @Nested
    @DisplayName("Rule loading and filtering")
    class RuleLoading {

        @Test
        @DisplayName("returns empty when no rules match eventType")
        void returnsEmptyWhenNoRules() {
            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "order.placed"))
                    .thenReturn(Collections.emptyList());

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "order.placed", Map.of());

            assertThat(results).isEmpty();
            verify(ruleRepository).findActiveByTenantAndEventType(TENANT, "order.placed");
        }

        @Test
        @DisplayName("filters rules by tenant and eventType")
        void filtersByTenantAndEventType() {
            Rule rule = new Rule(RULE_ID, TENANT, "test rule", "payment.failed",
                    null, List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(rule));

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "payment.failed", Map.of());

            assertThat(results).hasSize(1);
            assertThat(results.get(0).rule()).isEqualTo(rule);
        }
    }

    @Nested
    @DisplayName("Condition evaluation")
    class ConditionEvaluation {

        @Test
        @DisplayName("null conditions → auto-match")
        void nullConditionsAutoMatch() {
            Rule rule = new Rule(RULE_ID, TENANT, "auto-match", "payment.failed",
                    null, List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(rule));

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "payment.failed", Map.of("amount", 1500));

            assertThat(results).hasSize(1);
            assertThat(results.get(0).targetChannelIds()).containsExactly(CHANNEL_ID);
        }

        @Test
        @DisplayName("matching conditions → rule is selected")
        void matchingConditionsSelectsRule() {
            ConditionNode conditions = ConditionNode.and(List.of(
                    ConditionNode.leaf("amount", Operator.GT, 1000),
                    ConditionNode.leaf("currency", Operator.EQ, "EUR")
            ));

            Rule rule = new Rule(RULE_ID, TENANT, "high-value", "payment.failed",
                    conditions, List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(rule));

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "payment.failed",
                    Map.of("amount", 1500, "currency", "EUR"));

            assertThat(results).hasSize(1);
        }

        @Test
        @DisplayName("non-matching conditions → rule is skipped")
        void nonMatchingConditionsSkipsRule() {
            ConditionNode conditions = ConditionNode.leaf("amount", Operator.GT, 2000);

            Rule rule = new Rule(RULE_ID, TENANT, "only-large", "payment.failed",
                    conditions, List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(rule));

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "payment.failed",
                    Map.of("amount", 500));

            assertThat(results).isEmpty();
        }

        @Test
        @DisplayName("multiple rules — only matching ones selected")
        void multipleRulesOnlyMatchingSelected() {
            UUID ch1 = UUID.randomUUID();
            UUID ch2 = UUID.randomUUID();

            Rule highValue = new Rule(UUID.randomUUID(), TENANT, "high-value", "payment.failed",
                    ConditionNode.leaf("amount", Operator.GT, 1000), List.of(ch1), null, 1, true, null, null, null, null, null, null);

            Rule lowValue = new Rule(UUID.randomUUID(), TENANT, "low-value", "payment.failed",
                    ConditionNode.leaf("amount", Operator.LTE, 1000), List.of(ch2), null, 0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(highValue, lowValue));

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "payment.failed",
                    Map.of("amount", 1500));

            assertThat(results).hasSize(1);
            assertThat(results.get(0).rule().name()).isEqualTo("high-value");
        }

        @Test
        @DisplayName("rules ordered by priority desc")
        void rulesOrderedByPriorityDesc() {
            Rule lowPriority = new Rule(UUID.randomUUID(), TENANT, "low", "payment.failed",
                    null, List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);

            Rule highPriority = new Rule(UUID.randomUUID(), TENANT, "high", "payment.failed",
                    null, List.of(CHANNEL_ID), null, 10, true, null, null, null, null, null, null);

            Rule midPriority = new Rule(UUID.randomUUID(), TENANT, "mid", "payment.failed",
                    null, List.of(CHANNEL_ID), null, 5, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(lowPriority, midPriority, highPriority));

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "payment.failed", Map.of());

            assertThat(results).hasSize(3);
            assertThat(results.get(0).rule().name()).isEqualTo("high");
            assertThat(results.get(1).rule().name()).isEqualTo("mid");
            assertThat(results.get(2).rule().name()).isEqualTo("low");
        }
    }

    @Nested
    @DisplayName("Caffeine cache behavior")
    class CacheBehavior {

        @Test
        @DisplayName("first call loads from repository, second from cache")
        void cacheHitOnSecondCall() {
            Rule rule = new Rule(RULE_ID, TENANT, "cached", "payment.failed",
                    null, List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(rule));

            evaluator.evaluate(TENANT, "payment.failed", Map.of());
            evaluator.evaluate(TENANT, "payment.failed", Map.of());

            verify(ruleRepository, times(1)).findActiveByTenantAndEventType(TENANT, "payment.failed");
        }

        @Test
        @DisplayName("different eventTypes have separate cache entries")
        void separateCacheEntries() {
            Rule paymentRule = new Rule(RULE_ID, TENANT, "payment", "payment.failed",
                    null, List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);
            Rule orderRule = new Rule(UUID.randomUUID(), TENANT, "order", "order.placed",
                    null, List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(paymentRule));
            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "order.placed"))
                    .thenReturn(List.of(orderRule));

            evaluator.evaluate(TENANT, "payment.failed", Map.of());
            evaluator.evaluate(TENANT, "order.placed", Map.of());

            verify(ruleRepository, times(1)).findActiveByTenantAndEventType(TENANT, "payment.failed");
            verify(ruleRepository, times(1)).findActiveByTenantAndEventType(TENANT, "order.placed");
        }

        @Test
        @DisplayName("explicit invalidation removes cache entry")
        void explicitInvalidation() {
            Rule rule = new Rule(RULE_ID, TENANT, "invalidation-test", "payment.failed",
                    null, List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(rule));

            evaluator.evaluate(TENANT, "payment.failed", Map.of());
            evaluator.invalidateCache(TENANT, "payment.failed");
            evaluator.evaluate(TENANT, "payment.failed", Map.of());

            verify(ruleRepository, times(2)).findActiveByTenantAndEventType(TENANT, "payment.failed");
        }
    }

    @Nested
    @DisplayName("Template rendering")
    class TemplateRendering {

        @Test
        @DisplayName("renders template with payload variables")
        void rendersTemplateWithVariables() {
            Rule rule = new Rule(RULE_ID, TENANT, "templated", "payment.failed",
                    null, List.of(CHANNEL_ID),
                    "Payment of {{payload.amount}} {{payload.currency}} failed for order {{payload.orderId}}",
                    0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(rule));

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "payment.failed",
                    Map.of("amount", 1500, "currency", "EUR", "orderId", "ord_xyz"));

            assertThat(results.get(0).renderedMessage())
                    .isEqualTo("Payment of 1500 EUR failed for order ord_xyz");
        }

        @Test
        @DisplayName("null template → empty string")
        void nullTemplateIsEmpty() {
            Rule rule = new Rule(RULE_ID, TENANT, "no-template", "payment.failed",
                    null, List.of(CHANNEL_ID), null, 0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(rule));

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "payment.failed", Map.of());

            assertThat(results.get(0).renderedMessage()).isEmpty();
        }

        @Test
        @DisplayName("missing variable → placeholder remains")
        void missingVariablePlaceholderRemains() {
            Rule rule = new Rule(RULE_ID, TENANT, "partial", "payment.failed",
                    null, List.of(CHANNEL_ID),
                    "Hello {{payload.name}}",
                    0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(rule));

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "payment.failed", Map.of());

            assertThat(results.get(0).renderedMessage()).isEqualTo("Hello {{payload.name}}");
        }

        @Test
        @DisplayName("blank template → empty string")
        void blankTemplateIsEmpty() {
            Rule rule = new Rule(RULE_ID, TENANT, "blank-template", "payment.failed",
                    null, List.of(CHANNEL_ID), "   ", 0, true, null, null, null, null, null, null);

            when(ruleRepository.findActiveByTenantAndEventType(TENANT, "payment.failed"))
                    .thenReturn(List.of(rule));

            List<RuleEvaluationResult> results = evaluator.evaluate(TENANT, "payment.failed", Map.of());

            assertThat(results.get(0).renderedMessage()).isEmpty();
        }
    }
}
