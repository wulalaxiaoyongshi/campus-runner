package com.campus.runner.modules.withdraw.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员审核拒绝提现参数。
 */
@Data
public class WithdrawRejectDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须在8到64位之间")
    private String requestId;

    @NotBlank(message = "拒绝原因不能为空")
    @Size(max = 255, message = "拒绝原因不能超过255位")
    private String rejectReason;
}