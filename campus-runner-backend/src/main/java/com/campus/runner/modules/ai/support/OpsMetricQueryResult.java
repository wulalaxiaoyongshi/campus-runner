package com.campus.runner.modules.ai.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsMetricQueryResult {

    private String metricCode;
    private String metricName;
    private String unit;
    private BigDecimal value;
    private LocalDateTime dataAsOf;
}
