package com.campus.runner.modules.ai.operations.render;

import com.campus.runner.modules.ai.operations.model.OpsAiQueryPlan;
import com.campus.runner.modules.ai.vo.OpsAiDataSeriesVO;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 由后端生成安全图表协议，禁止模型直接生成可执行配置。
 */
@Component
public class OpsAiChartBuilder {

    public Map<String, Object> build(OpsAiQueryPlan plan,
                                     List<OpsAiDataSeriesVO> series) {
        String requested = plan == null ? "BAR" : plan.getChartType();
        String type = normalize(requested, series == null ? 0 : series.size());

        Map<String, Object> spec = new LinkedHashMap<>();
        spec.put("type", type.toLowerCase());
        spec.put("title", "运营指标分析");
        spec.put("xField", "metric");
        spec.put("yField", "value");
        spec.put("seriesField", "metricName");
        spec.put("dataSource", "series");
        spec.put("safe", true);
        return Map.copyOf(spec);
    }

    private String normalize(String value, int seriesSize) {
        if (value == null || value.isBlank() || "AUTO".equalsIgnoreCase(value)) {
            return seriesSize <= 1 ? "TABLE" : "BAR";
        }
        return switch (value.trim().toUpperCase()) {
            case "TABLE", "LINE", "BAR", "PIE", "NONE" -> value.trim().toUpperCase();
            default -> "BAR";
        };
    }
}
