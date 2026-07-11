package com.campus.runner.modules.pricing.engine;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.pricing.entity.PricingRule;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/**
 * 定价规则条件解释器。
 *
 * 作用：
 * 判断一条 pricing_rule 是否命中当前订单场景。
 *
 * 支持两种规则：
 *
 * 1. 单条件：
 * {
 *   "field": "distanceMeters",
 *   "op": "GT",
 *   "value": 1000
 * }
 *
 * 2. 多条件：
 * {
 *   "logic": "AND",
 *   "conditions": [
 *     {"field": "categoryId", "op": "EQ", "value": 1},
 *     {"field": "distanceMeters", "op": "GT", "value": 1000}
 *   ]
 * }
 *
 * 支持的 op：
 * EQ、NE、GT、GE、LT、LE、IN、BETWEEN
 *
 * 企业级重点：
 * 1. 这里只解释后端允许的字段。
 * 2. 不执行 SQL。
 * 3. 不执行 JavaScript。
 * 4. 不执行 SpEL。
 */
@Component
@RequiredArgsConstructor
public class PricingRuleConditionEvaluator {

    private final ObjectMapper objectMapper;

    /**
     * 允许出现在 conditionJson 里的字段。
     */
    private static final Set<String> ALLOWED_FIELDS =
            new HashSet<>(
                    Set.of(
                            "schoolId",
                            "campusId",
                            "categoryId",
                            "pickupLocationId",
                            "deliveryLocationId",
                            "distanceMeters",
                            "weightKg",
                            "hour",
                            "weekday"
                    )
            );

    /**
     * 判断规则是否命中。
     */
    public boolean matches(
            PricingRule rule,
            PricingContext context) {

        if (rule == null) {
            return false;
        }

        /*
         * conditionJson 为空，表示无条件命中。
         * 例如：默认基础价规则。
         */
        if (!StringUtils.hasText(
                rule.getConditionJson())) {

            return true;
        }

        try {
            JsonNode root =
                    objectMapper.readTree(
                            rule.getConditionJson()
                    );

            return evaluateNode(
                    root,
                    context
            );

        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONDITION_INVALID,
                    "定价规则条件 JSON 格式不合法"
            );
        }
    }

    private boolean evaluateNode(
            JsonNode node,
            PricingContext context) {

        if (node == null || node.isNull()) {
            return true;
        }

        /*
         * 多条件节点：
         * {
         *   "logic": "AND",
         *   "conditions": [...]
         * }
         */
        if (node.has("logic")) {
            return evaluateLogicNode(
                    node,
                    context
            );
        }

        /*
         * 单条件节点：
         * {
         *   "field": "distanceMeters",
         *   "op": "GT",
         *   "value": 1000
         * }
         */
        return evaluateLeafNode(
                node,
                context
        );
    }

    private boolean evaluateLogicNode(
            JsonNode node,
            PricingContext context) {

        String logic =
                node.path("logic")
                        .asText();

        JsonNode conditions =
                node.path("conditions");

        if (!conditions.isArray()
                || conditions.isEmpty()) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONDITION_INVALID,
                    "组合条件必须包含 conditions 数组"
            );
        }

        if ("AND".equalsIgnoreCase(logic)) {
            for (JsonNode child : conditions) {
                if (!evaluateNode(child, context)) {
                    return false;
                }
            }
            return true;
        }

        if ("OR".equalsIgnoreCase(logic)) {
            for (JsonNode child : conditions) {
                if (evaluateNode(child, context)) {
                    return true;
                }
            }
            return false;
        }

        throw new BusinessException(
                ErrorCodeEnum.PRICING_RULE_CONDITION_INVALID,
                "不支持的组合逻辑：" + logic
        );
    }

    private boolean evaluateLeafNode(
            JsonNode node,
            PricingContext context) {

        String field =
                node.path("field")
                        .asText();

        String op =
                node.path("op")
                        .asText();

        JsonNode value =
                node.get("value");

        if (!StringUtils.hasText(field)
                || !StringUtils.hasText(op)
                || value == null) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONDITION_INVALID,
                    "单条件必须包含 field、op、value"
            );
        }

        if (!ALLOWED_FIELDS.contains(field)) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONDITION_INVALID,
                    "定价规则字段不允许：" + field
            );
        }

        Object actualValue =
                getContextFieldValue(
                        field,
                        context
                );

        if (actualValue == null) {
            return false;
        }

        return compare(
                field,
                actualValue,
                op,
                value
        );
    }

    private Object getContextFieldValue(
            String field,
            PricingContext context) {

        return switch (field) {
            case "schoolId" -> context.getSchoolId();
            case "campusId" -> context.getCampusId();
            case "categoryId" -> context.getCategoryId();
            case "pickupLocationId" -> context.getPickupLocationId();
            case "deliveryLocationId" -> context.getDeliveryLocationId();
            case "distanceMeters" -> context.getDistanceMeters();
            case "weightKg" -> context.getWeightKg();
            case "hour" -> context.getHour();
            case "weekday" -> context.getWeekday();
            default -> null;
        };
    }

    private boolean compare(
            String field,
            Object actualValue,
            String op,
            JsonNode expectedValue) {

        return switch (op.toUpperCase()) {
            case "EQ" -> compareEquals(
                    actualValue,
                    expectedValue
            );
            case "NE" -> !compareEquals(
                    actualValue,
                    expectedValue
            );
            case "GT" -> compareNumber(
                    actualValue,
                    expectedValue
            ) > 0;
            case "GE" -> compareNumber(
                    actualValue,
                    expectedValue
            ) >= 0;
            case "LT" -> compareNumber(
                    actualValue,
                    expectedValue
            ) < 0;
            case "LE" -> compareNumber(
                    actualValue,
                    expectedValue
            ) <= 0;
            case "IN" -> compareIn(
                    actualValue,
                    expectedValue
            );
            case "BETWEEN" -> compareBetween(
                    field,
                    actualValue,
                    expectedValue
            );
            default -> throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONDITION_INVALID,
                    "不支持的条件操作符：" + op
            );
        };
    }

    private boolean compareEquals(
            Object actualValue,
            JsonNode expectedValue) {

        if (isNumberLike(actualValue)
                && expectedValue.isNumber()) {

            return toBigDecimal(actualValue)
                    .compareTo(
                            expectedValue.decimalValue()
                    ) == 0;
        }

        return String.valueOf(actualValue)
                .equals(
                        expectedValue.asText()
                );
    }

    private int compareNumber(
            Object actualValue,
            JsonNode expectedValue) {

        if (!expectedValue.isNumber()) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONDITION_INVALID,
                    "数值比较的 value 必须是数字"
            );
        }

        return toBigDecimal(actualValue)
                .compareTo(
                        expectedValue.decimalValue()
                );
    }

    private boolean compareIn(
            Object actualValue,
            JsonNode expectedValue) {

        if (!expectedValue.isArray()) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONDITION_INVALID,
                    "IN 条件的 value 必须是数组"
            );
        }

        for (JsonNode item : expectedValue) {
            if (compareEquals(actualValue, item)) {
                return true;
            }
        }

        return false;
    }

    private boolean compareBetween(
            String field,
            Object actualValue,
            JsonNode expectedValue) {

        if (!expectedValue.isArray()
                || expectedValue.size() != 2
                || !expectedValue.get(0).isNumber()
                || !expectedValue.get(1).isNumber()) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONDITION_INVALID,
                    "BETWEEN 条件的 value 必须是两个数字组成的数组"
            );
        }

        BigDecimal actual =
                toBigDecimal(actualValue);

        BigDecimal start =
                expectedValue.get(0)
                        .decimalValue();

        BigDecimal end =
                expectedValue.get(1)
                        .decimalValue();

        /*
         * 小时范围特殊处理：
         * 例如夜间 22 点到 6 点：
         * {"field":"hour","op":"BETWEEN","value":[22,6]}
         *
         * 这个范围跨天，不能简单判断 hour >= 22 && hour <= 6。
         * 应该判断 hour >= 22 || hour <= 6。
         */
        if ("hour".equals(field)
                && start.compareTo(end) > 0) {

            return actual.compareTo(start) >= 0
                    || actual.compareTo(end) <= 0;
        }

        return actual.compareTo(start) >= 0
                && actual.compareTo(end) <= 0;
    }

    private boolean isNumberLike(Object value) {
        return value instanceof Number
                || value instanceof BigDecimal;
    }

    private BigDecimal toBigDecimal(Object value) {

        if (value instanceof BigDecimal bigDecimal) {
            return bigDecimal;
        }

        if (value instanceof Number number) {
            return new BigDecimal(
                    number.toString()
            );
        }

        try {
            return new BigDecimal(
                    String.valueOf(value)
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONDITION_INVALID,
                    "条件字段不是数字，无法比较"
            );
        }
    }
}