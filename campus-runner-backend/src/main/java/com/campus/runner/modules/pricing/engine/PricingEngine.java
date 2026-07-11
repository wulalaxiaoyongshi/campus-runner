package com.campus.runner.modules.pricing.engine;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.pricing.entity.PricingRule;
import com.campus.runner.modules.pricing.enums.PriceComponentTypeEnum;
import com.campus.runner.modules.pricing.enums.PricingRuleStatusEnum;
import com.campus.runner.modules.pricing.enums.PricingRuleTypeEnum;
import com.campus.runner.modules.pricing.support.PricingNoGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 智能定价规则引擎。
 *
 * 作用：
 * 把一批定价规则 + 当前订单场景，计算成最终报价。
 *
 * 核心流程：
 * 1. 过滤启用规则。
 * 2. 按 priority 排序。
 * 3. 逐条判断 conditionJson 是否命中。
 * 4. 命中后计算金额。
 * 5. 累加金额。
 * 6. 应用 minAmount / maxAmount 限制。
 * 7. 返回总金额和明细。
 *
 * 企业级重点：
 * 1. 金额必须使用 BigDecimal。
 * 2. 前端传来的金额不可信。
 * 3. 每次报价必须保存价格组成明细。
 * 4. 后台改规则不能影响历史报价。
 */
@Component
@RequiredArgsConstructor
public class PricingEngine {

    private final PricingRuleConditionEvaluator conditionEvaluator;
    private final PricingRuleCalculator ruleCalculator;

    /**
     * 执行计价。
     *
     * @param rules    当前校区可用规则
     * @param context  定价上下文
     * @param currency 币种，例如 CNY
     * @return 计价结果
     */
    public PricingCalculateResult calculate(
            List<PricingRule> rules,
            PricingContext context,
            String currency) {

        if (context == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_CALCULATION_FAILED,
                    "定价上下文不能为空"
            );
        }

        context.fillTimeFields();

        List<PricingRule> availableRules =
                filterAvailableRules(rules);

        if (CollectionUtils.isEmpty(availableRules)) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_NOT_FOUND,
                    "当前校区没有可用定价规则"
            );
        }

        BigDecimal totalAmount =
                zeroMoney();

        BigDecimal baseAmount =
                zeroMoney();

        List<PricingComponentResult> components =
                new ArrayList<>();

        int sortNo = 1;

        for (PricingRule rule : availableRules) {

            boolean matched =
                    conditionEvaluator.matches(
                            rule,
                            context
                    );

            if (!matched) {
                continue;
            }

            PricingComponentResult component =
                    ruleCalculator.calculate(
                            rule,
                            context,
                            totalAmount,
                            sortNo++
                    );

            /*
             * 金额为 0 的规则可以不展示，避免前端看到一堆无意义明细。
             */
            if (isZero(component.getAmount())) {
                continue;
            }

            components.add(component);

            totalAmount =
                    totalAmount
                            .add(component.getAmount())
                            .setScale(
                                    2,
                                    RoundingMode.HALF_UP
                            );

            if (PricingRuleTypeEnum.BASE_PRICE
                    .getCode()
                    .equals(rule.getRuleType())) {

                baseAmount =
                        baseAmount
                                .add(component.getAmount())
                                .setScale(
                                        2,
                                        RoundingMode.HALF_UP
                                );
            }

            /*
             * 应用当前规则上的最低价和最高价限制。
             *
             * 例子：
             * 当前累计 2 元，但规则要求 minAmount = 3 元，
             * 那就补 1 元最低价补足明细。
             */
            AmountLimitResult limitResult =
                    applyAmountLimit(
                            rule,
                            totalAmount,
                            sortNo
                    );

            if (limitResult.adjusted()) {
                components.add(
                        limitResult.component()
                );

                totalAmount =
                        limitResult.newTotalAmount();

                sortNo++;
            }
        }

        /*
         * 防御性处理：
         * 优惠规则过大时，最终价格不能小于 0。
         */
        if (totalAmount.compareTo(
                BigDecimal.ZERO) < 0) {

            components.add(
                    PricingComponentResult
                            .builder()
                            .ruleId(null)
                            .ruleCode(null)
                            .componentType(
                                    PriceComponentTypeEnum
                                            .MIN_AMOUNT_ADJUST
                                            .getCode()
                            )
                            .amount(
                                    totalAmount
                                            .abs()
                                            .setScale(
                                                    2,
                                                    RoundingMode.HALF_UP
                                            )
                            )
                            .description("价格不能小于 0 元，系统自动补足")
                            .sortNo(sortNo)
                            .build()
            );

            totalAmount =
                    zeroMoney();
        }

        return PricingCalculateResult
                .builder()
                .baseAmount(baseAmount)
                .totalAmount(
                        normalizeMoney(totalAmount)
                )
                .currency(currency)
                .ruleVersion(
                        PricingNoGenerator.pricingVersion()
                )
                .distanceMeters(
                        context.getDistanceMeters()
                )
                .weightKg(
                        normalizeWeight(
                                context.getWeightKg()
                        )
                )
                .components(components)
                .build();
    }

    private List<PricingRule> filterAvailableRules(
            List<PricingRule> rules) {

        if (CollectionUtils.isEmpty(rules)) {
            return List.of();
        }

        LocalDateTime now =
                LocalDateTime.now();

        return rules.stream()
                .filter(rule -> PricingRuleStatusEnum
                        .ENABLED
                        .getCode()
                        .equals(rule.getEnabled()))
                .filter(rule -> rule.getEffectiveStartTime() == null
                        || !rule.getEffectiveStartTime()
                        .isAfter(now))
                .filter(rule -> rule.getEffectiveEndTime() == null
                        || !rule.getEffectiveEndTime()
                        .isBefore(now))
                .sorted(
                        Comparator
                                .comparing(
                                        PricingRule::getPriority,
                                        Comparator.nullsLast(
                                                Integer::compareTo
                                        )
                                )
                                .thenComparing(
                                        PricingRule::getId,
                                        Comparator.nullsLast(
                                                Long::compareTo
                                        )
                                )
                )
                .toList();
    }

    private AmountLimitResult applyAmountLimit(
            PricingRule rule,
            BigDecimal currentTotal,
            Integer sortNo) {

        BigDecimal total =
                normalizeMoney(currentTotal);

        if (rule.getMinAmount() != null
                && total.compareTo(
                rule.getMinAmount()) < 0) {

            BigDecimal adjustAmount =
                    rule.getMinAmount()
                            .subtract(total)
                            .setScale(
                                    2,
                                    RoundingMode.HALF_UP
                            );

            PricingComponentResult component =
                    PricingComponentResult
                            .builder()
                            .ruleId(rule.getId())
                            .ruleCode(rule.getRuleCode())
                            .componentType(
                                    PriceComponentTypeEnum
                                            .MIN_AMOUNT_ADJUST
                                            .getCode()
                            )
                            .amount(adjustAmount)
                            .description(
                                    "最低价补足到 "
                                            + rule.getMinAmount()
                                            + " 元"
                            )
                            .sortNo(sortNo)
                            .build();

            return new AmountLimitResult(
                    true,
                    normalizeMoney(rule.getMinAmount()),
                    component
            );
        }

        if (rule.getMaxAmount() != null
                && total.compareTo(
                rule.getMaxAmount()) > 0) {

            BigDecimal adjustAmount =
                    rule.getMaxAmount()
                            .subtract(total)
                            .setScale(
                                    2,
                                    RoundingMode.HALF_UP
                            );

            PricingComponentResult component =
                    PricingComponentResult
                            .builder()
                            .ruleId(rule.getId())
                            .ruleCode(rule.getRuleCode())
                            .componentType(
                                    PriceComponentTypeEnum
                                            .MAX_AMOUNT_ADJUST
                                            .getCode()
                            )
                            .amount(adjustAmount)
                            .description(
                                    "最高价限制到 "
                                            + rule.getMaxAmount()
                                            + " 元"
                            )
                            .sortNo(sortNo)
                            .build();

            return new AmountLimitResult(
                    true,
                    normalizeMoney(rule.getMaxAmount()),
                    component
            );
        }

        return new AmountLimitResult(
                false,
                total,
                null
        );
    }

    private boolean isZero(BigDecimal value) {
        return value == null
                || value.compareTo(
                BigDecimal.ZERO) == 0;
    }

    private BigDecimal zeroMoney() {
        return BigDecimal.ZERO.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    private BigDecimal normalizeMoney(
            BigDecimal value) {

        if (value == null) {
            return zeroMoney();
        }

        return value.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    private BigDecimal normalizeWeight(
            BigDecimal value) {

        if (value == null) {
            return null;
        }

        return value.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    /**
     * 金额上下限调整结果。
     *
     * Java record 是 Java 16+ 的语法，你项目是 JDK 21，可以使用。
     */
    private record AmountLimitResult(
            boolean adjusted,
            BigDecimal newTotalAmount,
            PricingComponentResult component
    ) {
    }
}