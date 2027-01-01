package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OpsAiQueryHistoryPageQueryDTO {

    @Min(value = 1, message = "pageNo不能小于1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize不能小于1")
    @Max(value = 100, message = "pageSize不能大于100")
    private Long pageSize = 10L;

    @Positive(message = "sessionId必须大于0")
    private Long sessionId;

    @Pattern(
            regexp = "^(PROCESSING|SUCCESS|FAILED|BLOCKED)$",
            message = "status不合法"
    )
    private String status;

    /**
     * 第一批兼容旧 Service；当前 OpenAPI 未公开这些扩展筛选。
     */
    public String getKeyword() {
        return null;
    }

    public LocalDateTime getBeginTime() {
        return null;
    }

    public LocalDateTime getEndTime() {
        return null;
    }
}
