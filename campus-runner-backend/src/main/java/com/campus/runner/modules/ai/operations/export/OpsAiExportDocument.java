package com.campus.runner.modules.ai.operations.export;

import com.campus.runner.modules.ai.vo.OpsAiDataSeriesVO;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record OpsAiExportDocument(
        Long queryId,
        String queryNo,
        String question,
        String answer,
        String status,
        List<String> metricsUsed,
        Map<String, Object> filtersApplied,
        List<OpsAiDataSeriesVO> series,
        BigDecimal confidence,
        List<String> limitations,
        LocalDateTime dataAsOf,
        LocalDateTime createTime
) {
}
