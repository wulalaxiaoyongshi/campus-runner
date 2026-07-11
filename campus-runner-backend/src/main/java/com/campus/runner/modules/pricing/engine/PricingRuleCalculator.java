package com.campus.runner.modules.pricing.engine;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.pricing.entity.PricingRule;
import com.campus.runner.modules.pricing.enums.PriceComponentTypeEnum;
import com.campus.runner.modules.pricing.enums.PricingCalculationTypeEnum;
import com.campus.runner.modules.pricing.enums.PricingRuleTypeEnum;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 单条定价规则计算器。
 *
 * 作用：
 * 一条规则命中后，计算这条规则应该给订单加多少钱或减多少钱。
 */
@Component
public class PricingRuleCalculator {

    /**
     * 计算单条规则金额。
     *
     * @param rule         规则
     * @param context      定价上下文
     * @param currentTotal 当前已经累计出的金额
     * @param sortNo       明细排序号
     * @return 单条价格组成
     */
    public PricingComponentResult calculate(
            PricingRule rule,
            PricingContext context,
            BigDecimal currentTotal,
            Integer sortNo) {

        validateRule(rule);

        BigDecimal amount =
                calculateAmount(
                        rule,
                        context,
                        currentTotal
                );

        /*
         * 优惠规则的金额记为负数。
         */
        if (PricingRuleTypeEnum.DISCOUNT
                .getCode()
                .equals(rule.getRuleType())) {

            amount =
                    amount.negate();
        }

        amount =
                normalizeMoney(amount);

        return PricingComponentResult
                .builder()
                .ruleId(rule.getId())
                .ruleCode(rule.getRuleCode())
                .componentType(
                        mapComponentType(
                                rule.getRuleType()
                        )
                )
                .amount(amount)
                .description(
                        buildDescription(
                                rule,
                                amount
                        )
                )
                .sortNo(sortNo)
                .build();
    }

    private BigDecimal calculateAmount(
            PricingRule rule,
            PricingContext context,
            BigDecimal currentTotal) {

        Integer calculationType =
                rule.getCalculationType();

        BigDecimal calculationValue =
                rule.getCalculationValue();

        if (PricingCalculationTypeEnum.FIXED_AMOUNT
                .getCode()
                .equals(calculationType)) {

            return calculationValue;
        }

        if (PricingCalculationTypeEnum.PER_KM
                .getCode()
                .equals(calculationType)) {

            Integer distanceMeters =
                    context.getDistanceMeters();

            if (distanceMeters == null) {
                throw new BusinessException(
                        ErrorCodeEnum.PRICING_CALCULATION_FAILED,
                        "距离不能为空，无法计算距离费用"
                );
            }

            BigDecimal kilometers =
                    new BigDecimal(distanceMeters)
                            .divide(
                                    new BigDecimal("1000"),
                                    4,
                                    RoundingMode.HALF_UP
                            );

            return kilometers.multiply(
                    calculationValue
            );
        }

        if (PricingCalculationTypeEnum.PER_KG
                .getCode()
                .equals(calculationType)) {

            BigDecimal weightKg =
                    context.getWeightKg();

            if (weightKg == null) {
                throw new BusinessException(
                        ErrorCodeEnum.PRICING_CALCULATION_FAILED,
                        "重量不能为空，无法计算重量费用"
                );
            }

            return weightKg.multiply(
                    calculationValue
            );
        }

        if (PricingCalculationTypeEnum.PERCENTAGE
                .getCode()
                .equals(calculationType)) {

            if (currentTotal == null) {
                throw new BusinessException(
                        ErrorCodeEnum.PRICING_CALCULATION_FAILED,
                        "当前金额不能为空，无法按比例计价"
                );
            }

            return currentTotal.multiply(
                    calculationValue
            );
        }

        throw new BusinessException(
                ErrorCodeEnum.PRICING_RULE_INVALID,
                "不支持的定价计算方式"
        );
    }

    private void validateRule(PricingRule rule) {

        if (rule == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_NOT_FOUND
            );
        }

        if (!PricingRuleTypeEnum.isValid(
                rule.getRuleType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_INVALID,
                    "定价规则类型不合法"
            );
        }

        if (!PricingCalculationTypeEnum.isValid(
                rule.getCalculationType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_INVALID,
                    "定价计算方式不合法"
            );
        }

        if (rule.getCalculationValue() == null
                || rule.getCalculationValue()
                .compareTo(BigDecimal.ZERO) < 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_INVALID,
                    "定价规则计算值不合法"
            );
        }
    }

    private Integer mapComponentType(
            Integer ruleType) {

        if (PricingRuleTypeEnum.BASE_PRICE
                .getCode()
                .equals(ruleType)) {

            return PriceComponentTypeEnum.BASE_FEE
                    .getCode();
        }

        if (PricingRuleTypeEnum.DISTANCE_SURCHARGE
                .getCode()
                .equals(ruleType)) {

            return PriceComponentTypeEnum.DISTANCE_FEE
                    .getCode();
        }

        if (PricingRuleTypeEnum.TIME_SURCHARGE
                .getCode()
                .equals(ruleType)) {

            return PriceComponentTypeEnum.TIME_FEE
                    .getCode();
        }

        if (PricingRuleTypeEnum.WEIGHT_SURCHARGE
                .getCode()
                .equals(ruleType)) {

            return PriceComponentTypeEnum.WEIGHT_FEE
                    .getCode();
        }

        if (PricingRuleTypeEnum.CATEGORY_SURCHARGE
                .getCode()
                .equals(ruleType)) {

            return PriceComponentTypeEnum.CATEGORY_FEE
                    .getCode();
        }

        if (PricingRuleTypeEnum.DISCOUNT
                .getCode()
                .equals(ruleType)) {

            return PriceComponentTypeEnum.DISCOUNT
                    .getCode();
        }

        throw new BusinessException(
                ErrorCodeEnum.PRICING_RULE_INVALID,
                "无法识别定价规则类型"
        );
    }

    private String buildDescription(
            PricingRule rule,
            BigDecimal amount) {

        String ruleTypeName =
                PricingRuleTypeEnum.getDescByCode(
                        rule.getRuleType()
                );

        String calculationTypeName =
                PricingCalculationTypeEnum.getDescByCode(
                        rule.getCalculationType()
                );

        return rule.getRuleName()
                + "（"
                + ruleTypeName
                + "，"
                + calculationTypeName
                + "，金额 "
                + amount
                + " 元）";
    }

    private BigDecimal normalizeMoney(
            BigDecimal value) {

        if (value == null) {
            return BigDecimal.ZERO.setScale(
                    2,
                    RoundingMode.HALF_UP
            );
        }

        return value.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }
}