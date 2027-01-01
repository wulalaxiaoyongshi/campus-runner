package com.campus.runner.modules.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Map;

@Data
public class OpsAiQueryRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须为8到64位")
    private String requestId;

    @NotBlank(message = "question不能为空")
    @Size(min = 2, max = 2000, message = "question长度必须为2到2000位")
    private String question;

    @Valid
    private OpsAiTimeRangeDTO timeRange;

    @Positive(message = "schoolId必须大于0")
    private Long schoolId;

    @Positive(message = "campusId必须大于0")
    private Long campusId;

    @Pattern(
            regexp = "^(AUTO|TABLE|LINE|BAR|PIE|NONE)$",
            message = "preferredChartType不合法"
    )
    private String preferredChartType = "AUTO";

    /**
     * 第一批兼容旧 Service。企业版接口以显式字段为准，
     * 不再接收任意 filters Map。
     */
    public Map<String, Object> getFilters() {
        return Map.of();
    }
}
