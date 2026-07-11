package com.campus.runner.modules.pricing.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 智能定价配置。
 *
 * 对应 application.yml：
 * campus-runner.pricing.*
 *
 * 技术点：
 * 1. @ConfigurationProperties 可以把 yml 配置映射成 Java 对象。
 * 2. 比如报价有效期 10 分钟，不建议写死在 Service 里。
 * 3. 后续上线后，只改配置就能调整报价有效期。
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.pricing")
public class PricingProperties {

    /**
     * 报价有效期，单位分钟。
     */
    private Long quoteExpireMinutes = 10L;

    /**
     * 币种。
     */
    private String currency = "CNY";

    /**
     * 最大分页大小。
     */
    private Long maxPageSize = 100L;

    /**
     * 默认重量，单位 kg。
     */
    private BigDecimal defaultWeightKg = new BigDecimal("1.00");
}