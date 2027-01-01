package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricDefinitionVO {

    private String metricCode;
    private String metricName;
    private String description;
    private String unit;
    private List<String> supportedDimensions;
    private List<String> supportedFilters;
    private String dataFreshness;
    private String requiredPermission;
}
