package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 管理员处理投诉请求。
 */
@Data
public class AdminComplaintHandleDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(
            min = 8,
            max = 64,
            message = "requestId长度必须在8至64位之间"
    )
    private String requestId;

    @NotBlank(message = "处理动作不能为空")
    @Pattern(
            regexp = "^(REFUND|SETTLE|REJECT|CLOSE)$",
            message = "处理动作只能是REFUND、SETTLE、REJECT或CLOSE"
    )
    private String handleAction;

    /**
     * REFUND 时使用。
     *
     * 当前数据库和订单资金模型主要按全额退款设计，
     * 下一批 ServiceImpl 会禁止不完整的部分退款，
     * 避免主表整体退款状态与部分退款金额冲突。
     */
    @DecimalMin(
            value = "0.00",
            message = "退款金额不能小于0"
    )
    @Digits(
            integer = 16,
            fraction = 2,
            message = "退款金额最多保留两位小数"
    )
    private BigDecimal refundAmount;

    @NotBlank(message = "处理结果不能为空")
    @Size(
            max = 1000,
            message = "处理结果不能超过1000位"
    )
    private String handleResult;
}