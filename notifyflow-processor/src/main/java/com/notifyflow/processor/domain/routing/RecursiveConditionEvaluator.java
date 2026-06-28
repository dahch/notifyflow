package com.notifyflow.processor.domain.routing;

import com.notifyflow.common.domain.Operator;
import com.notifyflow.common.domain.condition.ConditionNode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Component
public class RecursiveConditionEvaluator implements ConditionEvaluator {

    @Override
    public boolean evaluate(ConditionNode node, Map<String, Object> payload) {
        if (node == null) {
            return true;
        }
        if (node.isLeaf()) {
            return evaluateLeaf(node, payload);
        }
        return evaluateComposite(node, payload);
    }

    private boolean evaluateComposite(ConditionNode node, Map<String, Object> payload) {
        List<ConditionNode> children = node.children();
        return switch (node.operator()) {
            case AND -> children == null || children.isEmpty() || children.stream().allMatch(c -> evaluate(c, payload));
            case OR -> children != null && !children.isEmpty() && children.stream().anyMatch(c -> evaluate(c, payload));
            case NOT -> children != null && children.size() == 1 && !evaluate(children.get(0), payload);
            default -> false;
        };
    }

    private boolean evaluateLeaf(ConditionNode leaf, Map<String, Object> payload) {
        Object actualValue = extractFieldValue(payload, leaf.field());
        Operator op = leaf.op();
        Object expectedValue = leaf.value();

        return applyOperator(actualValue, op, expectedValue);
    }

    Object extractFieldValue(Map<String, Object> payload, String fieldPath) {
        if (payload == null || fieldPath == null) {
            return null;
        }
        String path = fieldPath.startsWith("payload.") ? fieldPath.substring(8) : fieldPath;
        String[] parts = path.split("\\.");
        Object current = payload;
        for (String part : parts) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(part);
        }
        return current;
    }

    @SuppressWarnings("unchecked")
    private boolean applyOperator(Object actual, Operator op, Object expected) {
        return switch (op) {
            case EQ -> isEqual(actual, expected);
            case NEQ -> !isEqual(actual, expected);
            case GT -> compare(actual, expected) > 0;
            case GTE -> compare(actual, expected) >= 0;
            case LT -> compare(actual, expected) < 0;
            case LTE -> compare(actual, expected) <= 0;
            case IN -> expected instanceof Collection<?> col && col.stream().anyMatch(v -> isEqual(actual, v));
            case NOT_IN -> !(expected instanceof Collection<?> col) || col.stream().noneMatch(v -> isEqual(actual, v));
            case CONTAINS -> actual != null && actual.toString().contains(expected == null ? "" : expected.toString());
            case IS_NULL -> actual == null;
            case IS_NOT_NULL -> actual != null;
        };
    }

    private boolean isEqual(Object actual, Object expected) {
        if (actual == null && expected == null) {
            return true;
        }
        if (actual == null || expected == null) {
            return false;
        }
        if (actual instanceof Number && expected instanceof Number) {
            return toBigDecimal((Number) actual).compareTo(toBigDecimal((Number) expected)) == 0;
        }
        return actual.equals(expected);
    }

    private int compare(Object actual, Object expected) {
        if (actual == null || expected == null) {
            return -2;
        }
        if (actual instanceof Number numActual && expected instanceof Number numExpected) {
            return toBigDecimal(numActual).compareTo(toBigDecimal(numExpected));
        }
        if (actual instanceof Comparable<?> compActual && expected instanceof Comparable<?>) {
            @SuppressWarnings("unchecked")
            Comparable<Object> ca = (Comparable<Object>) compActual;
            return ca.compareTo(expected);
        }
        return -2;
    }

    private BigDecimal toBigDecimal(Number number) {
        if (number instanceof BigDecimal bd) {
            return bd;
        }
        if (number instanceof Double || number instanceof Float) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        return BigDecimal.valueOf(number.longValue());
    }
}
