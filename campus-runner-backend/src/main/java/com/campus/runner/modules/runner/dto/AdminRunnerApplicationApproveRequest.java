package com.campus.runner.modules.runner.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 审核通过请求体。
 */
@Data
public class AdminRunnerApplicationApproveRequest {

    @Size(max = 255, message = "备注长度不能超过255位")
    private String remark;
}