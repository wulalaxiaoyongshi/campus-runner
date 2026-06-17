package com.campus.runner.modules.withdraw.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员审核通过提现参数。
 *
 * 第一版业务含义：
 * 管理员点击审核通过，表示已经确认线下打款完成。
 */
@Data
public class WithdrawApproveDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须在8到64位之间")
    private String requestId;

    /**
     * 例如：已完成线下转账。
     */
    @Size(max = 255, message = "审核备注不能超过255位")
    private String remark;
}