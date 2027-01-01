package com.campus.runner.modules.ai.operations.render;

import com.campus.runner.modules.ai.support.OpsMetricQueryResult;
import com.campus.runner.modules.ai.vo.OpsAiDataPointVO;
import com.campus.runner.modules.ai.vo.OpsAiDataSeriesVO;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class OpsAiSeriesBuilder {

    public List<OpsAiDataSeriesVO> build(List<OpsMetricQueryResult> results) {
        if (results == null) {
            return List.of();
        }
        return results.stream()
                .map(this::toSeries)
                .toList();
    }

    private OpsAiDataSeriesVO toSeries(OpsMetricQueryResult result) {
        Map<String, Object> dimensions = new LinkedHashMap<>();
        dimensions.put("metricCode", result.getMetricCode());
        dimensions.put("unit", result.getUnit());

        return OpsAiDataSeriesVO.builder()
                .name(result.getMetricName())
                .dimensions(Map.copyOf(dimensions))
                .values(List.of(
                        OpsAiDataPointVO.builder()
                                .x(result.getMetricName())
                                .y(result.getValue())
                                .build()
                ))
                .build();
    }
}
