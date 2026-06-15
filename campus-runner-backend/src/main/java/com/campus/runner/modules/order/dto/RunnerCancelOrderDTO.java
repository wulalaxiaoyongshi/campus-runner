package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RunnerCancelOrderDTO {

    /**
     * 数据库取消申请表没有 requestId，
     * 但请求幂等由 idempotent_record 负责。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(
            min = 8,
            max = 64,
            message = "requestId长度必须在8至64位之间"
    )
    private String requestId;

    @Min(value = 0, message = "取消原因类型不合法")
    @Max(value = 5, message = "取消原因类型不合法")
    private Integer cancelReasonType;

    @NotBlank(message = "取消原因不能为空")
    @Size(max = 500, message = "取消原因不能超过500位")
    private String cancelReason;
}