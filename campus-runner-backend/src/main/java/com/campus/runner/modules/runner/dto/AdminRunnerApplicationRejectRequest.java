package com.campus.runner.modules.runner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 审核拒绝请求体。
 */
@Data
public class AdminRunnerApplicationRejectRequest {

    @NotBlank(message = "拒绝原因不能为空")
    @Size(max = 255, message = "拒绝原因长度不能超过255位")
    private String rejectReason;
}