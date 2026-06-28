package com.notifyflow.processor.domain.routing;

import com.notifyflow.common.domain.Operator;
import com.notifyflow.common.domain.condition.ConditionNode;
import com.notifyflow.common.domain.condition.NodeType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RecursiveConditionEvaluator")
class RecursiveConditionEvaluatorTest {

    private final RecursiveConditionEvaluator evaluator = new RecursiveConditionEvaluator();

    private Map<String, Object> payload(String key, Object value) {
        return Map.of(key, value);
    }

    @Nested
    @DisplayName("Auto-match — null conditions")
    class NullConditions {

        @Test
        @DisplayName("null conditions tree → auto-match")
        void nullConditionsShouldAutoMatch() {
            assertThat(evaluator.evaluate(null, Map.of())).isTrue();
        }

        @Test
        @DisplayName("empty payload with null conditions → auto-match")
        void nullConditionsWithEmptyPayloadShouldMatch() {
            assertThat(evaluator.evaluate(null, Map.of("amount", 1500))).isTrue();
        }
    }

    @Nested
    @DisplayName("Leaf condition — equality operators")
    class LeafEquality {

        @Test
        @DisplayName("EQ — matching strings")
        void eqMatchingStrings() {
            ConditionNode node = ConditionNode.leaf("currency", Operator.EQ, "EUR");

            assertThat(evaluator.evaluate(node, payload("currency", "EUR"))).isTrue();
        }

        @Test
        @DisplayName("EQ — non-matching strings")
        void eqNonMatchingStrings() {
            ConditionNode node = ConditionNode.leaf("currency", Operator.EQ, "EUR");

            assertThat(evaluator.evaluate(node, payload("currency", "USD"))).isFalse();
        }

        @Test
        @DisplayName("EQ — matching integers")
        void eqMatchingIntegers() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.EQ, 1500);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isTrue();
        }

        @Test
        @DisplayName("EQ — integer vs double with same value")
        void eqIntegerVsDouble() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.EQ, 1500);

            assertThat(evaluator.evaluate(node, payload("amount", 1500.00))).isTrue();
        }

        @Test
        @DisplayName("NEQ — non-matching values")
        void neqNonMatching() {
            ConditionNode node = ConditionNode.leaf("status", Operator.NEQ, "active");

            assertThat(evaluator.evaluate(node, payload("status", "inactive"))).isTrue();
        }

        @Test
        @DisplayName("NEQ — matching values returns false")
        void neqMatchingReturnsFalse() {
            ConditionNode node = ConditionNode.leaf("status", Operator.NEQ, "active");

            assertThat(evaluator.evaluate(node, payload("status", "active"))).isFalse();
        }
    }

    @Nested
    @DisplayName("Leaf condition — numeric comparison")
    class LeafComparison {

        @Test
        @DisplayName("GT — greater value matches")
        void gtGreaterMatches() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.GT, 1000);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isTrue();
        }

        @Test
        @DisplayName("GT — equal value does not match")
        void gtEqualDoesNotMatch() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.GT, 1500);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isFalse();
        }

        @Test
        @DisplayName("GT — lesser value does not match")
        void gtLesserDoesNotMatch() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.GT, 2000);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isFalse();
        }

        @Test
        @DisplayName("GTE — greater value matches")
        void gteGreaterMatches() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.GTE, 1000);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isTrue();
        }

        @Test
        @DisplayName("GTE — equal value matches")
        void gteEqualMatches() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.GTE, 1500);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isTrue();
        }

        @Test
        @DisplayName("LT — lesser value matches")
        void ltLesserMatches() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.LT, 2000);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isTrue();
        }

        @Test
        @DisplayName("LT — equal value does not match")
        void ltEqualDoesNotMatch() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.LT, 1500);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isFalse();
        }

        @Test
        @DisplayName("LTE — lesser value matches")
        void lteLesserMatches() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.LTE, 2000);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isTrue();
        }

        @Test
        @DisplayName("LTE — equal value matches")
        void lteEqualMatches() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.LTE, 1500);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isTrue();
        }

        @Test
        @DisplayName("numeric comparison with doubles")
        void numericComparisonWithDoubles() {
            ConditionNode node = ConditionNode.leaf("price", Operator.GT, 19.99);

            assertThat(evaluator.evaluate(node, payload("price", 29.99))).isTrue();
        }

        @Test
        @DisplayName("numeric comparison across types (Integer vs Double)")
        void numericComparisonAcrossTypes() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.GT, 1000); // Integer

            assertThat(evaluator.evaluate(node, payload("amount", 1500.50))).isTrue(); // Double
        }
    }

    @Nested
    @DisplayName("Leaf condition — collection operators")
    class LeafCollection {

        @Test
        @DisplayName("IN — value present in list")
        void inValuePresent() {
            ConditionNode node = ConditionNode.leaf("currency", Operator.IN, List.of("EUR", "USD", "GBP"));

            assertThat(evaluator.evaluate(node, payload("currency", "EUR"))).isTrue();
        }

        @Test
        @DisplayName("IN — value not present in list")
        void inValueNotPresent() {
            ConditionNode node = ConditionNode.leaf("currency", Operator.IN, List.of("EUR", "USD", "GBP"));

            assertThat(evaluator.evaluate(node, payload("currency", "JPY"))).isFalse();
        }

        @Test
        @DisplayName("NOT_IN — value not present matches")
        void notInValueNotPresent() {
            ConditionNode node = ConditionNode.leaf("currency", Operator.NOT_IN, List.of("EUR", "USD"));

            assertThat(evaluator.evaluate(node, payload("currency", "JPY"))).isTrue();
        }

        @Test
        @DisplayName("NOT_IN — value present does not match")
        void notInValuePresent() {
            ConditionNode node = ConditionNode.leaf("currency", Operator.NOT_IN, List.of("EUR", "USD"));

            assertThat(evaluator.evaluate(node, payload("currency", "EUR"))).isFalse();
        }
    }

    @Nested
    @DisplayName("Leaf condition — string operators")
    class LeafString {

        @Test
        @DisplayName("CONTAINS — substring present")
        void containsSubstringPresent() {
            ConditionNode node = ConditionNode.leaf("ref", Operator.CONTAINS, "main");

            assertThat(evaluator.evaluate(node, payload("ref", "refs/heads/main"))).isTrue();
        }

        @Test
        @DisplayName("CONTAINS — substring not present")
        void containsSubstringNotPresent() {
            ConditionNode node = ConditionNode.leaf("ref", Operator.CONTAINS, "develop");

            assertThat(evaluator.evaluate(node, payload("ref", "refs/heads/main"))).isFalse();
        }

        @Test
        @DisplayName("CONTAINS — case-sensitive")
        void containsCaseSensitive() {
            ConditionNode node = ConditionNode.leaf("name", Operator.CONTAINS, "Acme");

            assertThat(evaluator.evaluate(node, payload("name", "acme"))).isFalse();
        }
    }

    @Nested
    @DisplayName("Leaf condition — null operators")
    class LeafNull {

        @Test
        @DisplayName("IS_NULL — field is null")
        void isNullFieldNull() {
            ConditionNode node = ConditionNode.leaf("optionalField", Operator.IS_NULL, null);

            assertThat(evaluator.evaluate(node, Map.of("amount", 100))).isTrue();
        }

        @Test
        @DisplayName("IS_NULL — field is explicitly null")
        void isNullFieldExplicitlyNull() {
            ConditionNode node = ConditionNode.leaf("optionalField", Operator.IS_NULL, null);

            Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("optionalField", null);
            assertThat(evaluator.evaluate(node, payload)).isTrue();
        }

        @Test
        @DisplayName("IS_NULL — field exists and is not null")
        void isNullFieldExists() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.IS_NULL, null);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isFalse();
        }

        @Test
        @DisplayName("IS_NOT_NULL — field exists")
        void isNotNullFieldExists() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.IS_NOT_NULL, null);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isTrue();
        }

        @Test
        @DisplayName("IS_NOT_NULL — field is null")
        void isNotNullFieldNull() {
            ConditionNode node = ConditionNode.leaf("missingField", Operator.IS_NOT_NULL, null);

            assertThat(evaluator.evaluate(node, Map.of())).isFalse();
        }
    }

    @Nested
    @DisplayName("Composite — AND")
    class CompositeAnd {

        @Test
        @DisplayName("AND — all children true")
        void andAllTrue() {
            ConditionNode node = ConditionNode.and(List.of(
                    ConditionNode.leaf("amount", Operator.GT, 1000),
                    ConditionNode.leaf("currency", Operator.EQ, "EUR")
            ));

            assertThat(evaluator.evaluate(node, Map.of("amount", 1500, "currency", "EUR"))).isTrue();
        }

        @Test
        @DisplayName("AND — one child false")
        void andOneFalse() {
            ConditionNode node = ConditionNode.and(List.of(
                    ConditionNode.leaf("amount", Operator.GT, 1000),
                    ConditionNode.leaf("currency", Operator.EQ, "EUR")
            ));

            assertThat(evaluator.evaluate(node, Map.of("amount", 1500, "currency", "USD"))).isFalse();
        }

        @Test
        @DisplayName("AND — all children false")
        void andAllFalse() {
            ConditionNode node = ConditionNode.and(List.of(
                    ConditionNode.leaf("amount", Operator.GT, 2000),
                    ConditionNode.leaf("currency", Operator.EQ, "EUR")
            ));

            assertThat(evaluator.evaluate(node, payload("amount", 500))).isFalse();
        }

        @Test
        @DisplayName("AND — empty children list matches")
        void andEmptyChildren() {
            ConditionNode node = ConditionNode.and(List.of());

            assertThat(evaluator.evaluate(node, Map.of())).isTrue();
        }
    }

    @Nested
    @DisplayName("Composite — OR")
    class CompositeOr {

        @Test
        @DisplayName("OR — any child true")
        void orAnyTrue() {
            ConditionNode node = ConditionNode.or(List.of(
                    ConditionNode.leaf("amount", Operator.GT, 2000),
                    ConditionNode.leaf("currency", Operator.EQ, "EUR")
            ));

            assertThat(evaluator.evaluate(node, Map.of("amount", 500, "currency", "EUR"))).isTrue();
        }

        @Test
        @DisplayName("OR — all children false")
        void orAllFalse() {
            ConditionNode node = ConditionNode.or(List.of(
                    ConditionNode.leaf("amount", Operator.GT, 2000),
                    ConditionNode.leaf("currency", Operator.EQ, "EUR")
            ));

            assertThat(evaluator.evaluate(node, Map.of("amount", 500, "currency", "USD"))).isFalse();
        }

        @Test
        @DisplayName("OR — empty children list does not match")
        void orEmptyChildren() {
            ConditionNode node = ConditionNode.or(List.of());

            assertThat(evaluator.evaluate(node, Map.of())).isFalse();
        }
    }

    @Nested
    @DisplayName("Composite — NOT")
    class CompositeNot {

        @Test
        @DisplayName("NOT — negates true to false")
        void notTrue() {
            ConditionNode node = ConditionNode.not(
                    ConditionNode.leaf("amount", Operator.GT, 1000)
            );

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isFalse();
        }

        @Test
        @DisplayName("NOT — negates false to true")
        void notFalse() {
            ConditionNode node = ConditionNode.not(
                    ConditionNode.leaf("amount", Operator.GT, 2000)
            );

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isTrue();
        }
    }

    @Nested
    @DisplayName("Nested trees")
    class NestedTrees {

        @Test
        @DisplayName("AND with nested OR")
        void andWithNestedOr() {
            ConditionNode node = ConditionNode.and(List.of(
                    ConditionNode.or(List.of(
                            ConditionNode.leaf("currency", Operator.EQ, "EUR"),
                            ConditionNode.leaf("currency", Operator.EQ, "GBP")
                    )),
                    ConditionNode.leaf("amount", Operator.GT, 1000)
            ));

            assertThat(evaluator.evaluate(node, Map.of("amount", 1500, "currency", "EUR"))).isTrue();
            assertThat(evaluator.evaluate(node, Map.of("amount", 1500, "currency", "GBP"))).isTrue();
            assertThat(evaluator.evaluate(node, Map.of("amount", 1500, "currency", "USD"))).isFalse();
            assertThat(evaluator.evaluate(node, Map.of("amount", 500, "currency", "EUR"))).isFalse();
        }

        @Test
        @DisplayName("deeply nested: spec example — payment.failed AND amount > 1000 AND currency EUR")
        void specExample() {
            ConditionNode node = ConditionNode.and(List.of(
                    ConditionNode.leaf("amount", Operator.GT, 1000),
                    ConditionNode.leaf("currency", Operator.EQ, "EUR")
            ));

            assertThat(evaluator.evaluate(node, Map.of("amount", 1500, "currency", "EUR"))).isTrue();
            assertThat(evaluator.evaluate(node, Map.of("amount", 80, "currency", "EUR"))).isFalse();
        }

        @Test
        @DisplayName("NOT wrapping AND")
        void notWrappingAnd() {
            ConditionNode node = ConditionNode.not(
                    ConditionNode.and(List.of(
                            ConditionNode.leaf("amount", Operator.GT, 1000),
                            ConditionNode.leaf("currency", Operator.EQ, "EUR")
                    ))
            );

            assertThat(evaluator.evaluate(node, Map.of("amount", 1500, "currency", "EUR"))).isFalse();
            assertThat(evaluator.evaluate(node, Map.of("amount", 500, "currency", "USD"))).isTrue();
        }

        @Test
        @DisplayName("three levels deep")
        void threeLevelsDeep() {
            ConditionNode node = ConditionNode.or(List.of(
                    ConditionNode.and(List.of(
                            ConditionNode.leaf("amount", Operator.GT, 1000),
                            ConditionNode.not(ConditionNode.leaf("currency", Operator.EQ, "EUR"))
                    )),
                    ConditionNode.leaf("priority", Operator.EQ, "high")
            ));

            assertThat(evaluator.evaluate(node, Map.of("amount", 1500, "currency", "USD"))).isTrue();
            assertThat(evaluator.evaluate(node, Map.of("amount", 500, "currency", "USD", "priority", "high"))).isTrue();
            assertThat(evaluator.evaluate(node, Map.of("amount", 1500, "currency", "EUR"))).isFalse();
            assertThat(evaluator.evaluate(node, Map.of("amount", 500, "currency", "USD"))).isFalse();
        }
    }

    @Nested
    @DisplayName("Nested field paths")
    class NestedFieldPaths {

        @Test
        @DisplayName("nested field — customer.id")
        void nestedFieldCustomerId() {
            ConditionNode node = ConditionNode.leaf("customer.id", Operator.EQ, "usr_001");

            Map<String, Object> payload = Map.of(
                    "customer", Map.of("id", "usr_001", "email", "user@acme.com")
            );

            assertThat(evaluator.evaluate(node, payload)).isTrue();
        }

        @Test
        @DisplayName("nested field — payload.amount (strips payload prefix)")
        void nestedFieldWithPayloadPrefix() {
            ConditionNode node = ConditionNode.leaf("payload.amount", Operator.GT, 1000);

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isTrue();
        }

        @Test
        @DisplayName("nested field — deep path not found")
        void deepPathNotFound() {
            ConditionNode node = ConditionNode.leaf("customer.address.city", Operator.EQ, "Madrid");

            assertThat(evaluator.evaluate(node, payload("amount", 1500))).isFalse();
        }
    }

    @Nested
    @DisplayName("Edge cases")
    class EdgeCases {

        @Test
        @DisplayName("payload field value is empty string")
        void emptyStringValue() {
            ConditionNode node = ConditionNode.leaf("name", Operator.EQ, "");

            assertThat(evaluator.evaluate(node, payload("name", ""))).isTrue();
        }

        @Test
        @DisplayName("CONTAINS with empty string always matches")
        void containsWithEmptyString() {
            ConditionNode node = ConditionNode.leaf("text", Operator.CONTAINS, "");

            assertThat(evaluator.evaluate(node, payload("text", "anything"))).isTrue();
        }

        @Test
        @DisplayName("numeric comparison with null payload field")
        void numericComparisonWithNullField() {
            ConditionNode node = ConditionNode.leaf("amount", Operator.GT, 1000);

            assertThat(evaluator.evaluate(node, Map.of())).isFalse();
        }

        @Test
        @DisplayName("IN with null payload field")
        void inWithNullField() {
            ConditionNode node = ConditionNode.leaf("currency", Operator.IN, List.of("EUR", "USD"));

            assertThat(evaluator.evaluate(node, Map.of())).isFalse();
        }
    }
}
