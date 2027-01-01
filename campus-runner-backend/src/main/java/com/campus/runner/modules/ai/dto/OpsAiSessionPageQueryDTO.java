package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class OpsAiSessionPageQueryDTO {

    @Min(value = 1, message = "pageNo不能小于1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize不能小于1")
    @Max(value = 100, message = "pageSize不能大于100")
    private Long pageSize = 10L;

    /**
     * 第一批兼容旧 Service；OpenAPI 当前未公开会话状态筛选。
     */
    public String getStatus() {
        return null;
    }
}
