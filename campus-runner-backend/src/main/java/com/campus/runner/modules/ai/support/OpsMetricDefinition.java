package com.campus.runner.modules.ai.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsMetricDefinition {

    private Long id;
    private String metricCode;
    private String metricName;
    private String description;
    private String unit;
    private String executorCode;
    private List<String> supportedDimensions;
    private List<String> supportedFilters;
    private String dataFreshness;
    private String requiredPermission;
    private Integer maxRangeDays;
    private Integer resultScale;
    private Integer enabled;
    private Integer version;
}
