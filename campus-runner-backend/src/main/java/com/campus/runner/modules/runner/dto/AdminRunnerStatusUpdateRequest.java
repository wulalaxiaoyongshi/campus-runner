package com.campus.runner.modules.runner.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 冻结或解冻跑腿员请求体。
 */
@Data
public class AdminRunnerStatusUpdateRequest {

    /**
     * 2 解冻为已认证，4 冻结。
     */
    @NotNull(message = "跑腿员状态不能为空")
    private Integer runnerStatus;

    @Size(max = 255, message = "备注长度不能超过255位")
    private String remark;
}