package com.campus.runner.modules.ai.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsAiQueryResultVO {

    private Long queryId;
    private Long sessionId;
    private String question;
    private String answer;
    private List<String> metricsUsed;
    private Map<String, Object> filtersApplied;

    /**
     * 前端安全图表协议，禁止包含可执行 JavaScript。
     */
    private Map<String, Object> chartSpec;

    private List<OpsAiDataSeriesVO> series;
    private LocalDateTime dataAsOf;
    private BigDecimal confidence;
    private List<String> limitations;

    /**
     * 第一批保留 Map 形式以兼容旧 Service；
     * 第三批查询编排完成后会切换为强类型 AiToolCallVO。
     */
    private List<Map<String, Object>> toolCalls;

    private LocalDateTime createTime;

    /**
     * 以下字段仅用于兼容旧 Service，不属于当前 OpenAPI 响应。
     */
    @JsonIgnore
    private List<OpsAiDataSeriesVO> dataSeries;

    @JsonIgnore
    private String status;

    @JsonIgnore
    private String statusName;
}
