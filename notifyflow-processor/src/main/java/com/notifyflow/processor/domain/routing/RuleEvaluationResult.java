package com.notifyflow.processor.domain.routing;

import java.util.List;
import java.util.UUID;

public record RuleEvaluationResult(
        Rule rule,
        String renderedMessage,
        List<UUID> targetChannelIds
) {

    public RuleEvaluationResult {
        if (rule == null) throw new IllegalArgumentException("rule must not be null");
        if (targetChannelIds == null || targetChannelIds.isEmpty()) {
            throw new IllegalArgumentException("targetChannelIds must not be empty");
        }
    }

    public static RuleEvaluationResult matched(Rule rule, String renderedMessage) {
        return new RuleEvaluationResult(rule, renderedMessage, rule.channelIds());
    }
}
