package com.notifyflow.processor.domain.routing;

import com.notifyflow.common.domain.condition.ConditionNode;

import java.util.Map;

public interface ConditionEvaluator {

    boolean evaluate(ConditionNode condition, Map<String, Object> payload);
}
