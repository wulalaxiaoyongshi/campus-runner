package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员处理订单取消申请参数。
 */
@Data
public class AdminCancelRequestHandleDTO {

    /**
     * 请求幂等 ID。
     *
     * 同一次操作失败重试时必须使用相同的 requestId。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(
            min = 8,
            max = 64,
            message = "requestId长度必须在8至64位之间"
    )
    private String requestId;

    /**
     * 处理动作：
     * AGREE  同意
     * REJECT 驳回
     *
     * (?i) 表示忽略大小写。
     */
    @NotBlank(message = "处理动作不能为空")
    @Pattern(
            regexp = "(?i)^(AGREE|REJECT)$",
            message = "处理动作只能是AGREE或REJECT"
    )
    private String handleAction;

    /**
     * 管理员处理说明。
     */
    @NotBlank(message = "处理结果不能为空")
    @Size(
            max = 1000,
            message = "处理结果不能超过1000位"
    )
    private String handleResult;
}