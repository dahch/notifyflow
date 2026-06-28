package com.notifyflow.common.domain.condition;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.notifyflow.common.domain.Operator;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ConditionNode(
        @JsonProperty("operator") NodeType operator,
        @JsonProperty("conditions") List<ConditionNode> children,
        @JsonProperty("field") String field,
        @JsonProperty("op") Operator op,
        @JsonProperty("value") Object value
) {

    @JsonCreator
    public ConditionNode(
            @JsonProperty("operator") String operator,
            @JsonProperty("conditions") List<ConditionNode> children,
            @JsonProperty("field") String field,
            @JsonProperty("op") Operator op,
            @JsonProperty("value") Object value
    ) {
        this(operator != null ? NodeType.valueOf(operator.toUpperCase()) : null,
             children, field, op, value);
    }

    @JsonIgnore
    public boolean isLeaf() {
        return field != null;
    }

    @JsonIgnore
    public boolean isComposite() {
        return operator != null;
    }

    @JsonIgnore
    public boolean isLogical() {
        return operator == NodeType.AND || operator == NodeType.OR;
    }

    @JsonIgnore
    public boolean isNegation() {
        return operator == NodeType.NOT;
    }

    public static ConditionNode leaf(String field, Operator op, Object value) {
        return new ConditionNode((NodeType) null, null, field, op, value);
    }

    public static ConditionNode and(List<ConditionNode> children) {
        return new ConditionNode(NodeType.AND, children, null, null, null);
    }

    public static ConditionNode or(List<ConditionNode> children) {
        return new ConditionNode(NodeType.OR, children, null, null, null);
    }

    public static ConditionNode not(ConditionNode child) {
        return new ConditionNode(NodeType.NOT, List.of(child), null, null, null);
    }
}
