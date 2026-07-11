package com.campus.runner.modules.pricing.engine;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDateTime;

/**
 * 定价上下文。
 *
 * 业务含义：
 * 一次计价需要用到的所有业务参数，都统一放在这个对象里。
 *
 * 例如：
 * 1. 分类 ID
 * 2. 取件地点 ID
 * 3. 送达地点 ID
 * 4. 距离
 * 5. 重量
 * 6. 期望送达时间
 * 7. 当前小时、星期几
 *
 * 为什么要有这个类：
 * 1. 规则引擎只依赖 PricingContext，不直接依赖 DTO。
 * 2. Admin 模拟计价和 App 创建报价可以复用同一个引擎。
 * 3. 后续 AI 下单、ETA、智能派单也能复用部分字段。
 */
@Data
@Builder
public class PricingContext {

    /**
     * 当前用户 ID。
     *
     * Admin 模拟计价时可以为空。
     */
    private Long userId;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 分类 ID。
     */
    private Long categoryId;

    /**
     * 取件地点 ID。
     */
    private Long pickupLocationId;

    /**
     * 送达地点 ID。
     */
    private Long deliveryLocationId;

    /**
     * 取送距离，单位米。
     */
    private Integer distanceMeters;

    /**
     * 重量，单位 kg。
     */
    private BigDecimal weightKg;

    /**
     * 期望送达时间。
     */
    private LocalDateTime expectDeliveryTime;

    /**
     * 从 expectDeliveryTime 中计算出的小时。
     *
     * 例如：
     * 22:30 -> 22
     */
    private Integer hour;

    /**
     * 星期几。
     *
     * 1 表示周一，7 表示周日。
     */
    private Integer weekday;

    /**
     * 补充时间字段。
     *
     * Service 组装上下文时调用。
     */
    public void fillTimeFields() {
        LocalDateTime time =
                this.expectDeliveryTime == null
                        ? LocalDateTime.now()
                        : this.expectDeliveryTime;

        this.hour = time.getHour();

        DayOfWeek dayOfWeek =
                time.getDayOfWeek();

        this.weekday =
                dayOfWeek.getValue();
    }
}