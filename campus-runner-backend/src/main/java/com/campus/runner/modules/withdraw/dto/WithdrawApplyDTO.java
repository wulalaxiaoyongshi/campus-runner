package com.campus.runner.modules.withdraw.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 小程序提交提现申请参数。
 */
@Data
public class WithdrawApplyDTO {

    /**
     * 本次提现操作的幂等请求 ID。
     *
     * 新提现生成新的 requestId；
     * 同一次网络失败重试复用原 requestId。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须在8到64位之间")
    private String requestId;

    /**
     * 申请提现金额。
     */
    @NotNull(message = "提现金额不能为空")
    @DecimalMin(value = "0.01", message = "提现金额必须大于0")
    @Digits(integer = 16, fraction = 2, message = "提现金额最多保留两位小数")
    private BigDecimal withdrawAmount;

    /**
     * 收款账户类型。
     */
    @NotNull(message = "提现账户类型不能为空")
    private Integer withdrawAccountType;

    /**
     * 收款人姓名。
     *
     * 非线下人工提现时必填。
     */
    @Size(max = 64, message = "收款人姓名不能超过64位")
    private String accountName;

    /**
     * 收款账号明文。
     *
     * 只在请求内使用：
     * 1. 生成脱敏值；
     * 2. AES-GCM 加密后保存；
     * 3. 禁止写入普通日志。
     */
    @Size(max = 128, message = "收款账号不能超过128位")
    private String accountNo;
}