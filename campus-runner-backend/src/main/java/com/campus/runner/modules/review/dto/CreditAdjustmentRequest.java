package com.campus.runner.modules.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员人工调整信用分请求。
 *
 * 对应接口：
 * POST /admin-api/v1/credit/adjustments
 */
@Data
public class CreditAdjustmentRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /**
     * 主体角色：
     * 1用户，2跑腿员。
     */
    @NotNull(message = "主体角色不能为空")
    private Integer subjectRole;

    /**
     * 调整分数，可正可负。
     */
    @NotNull(message = "调整分数不能为空")
    @Min(value = -100, message = "调整分数不能小于-100")
    @Max(value = 100, message = "调整分数不能大于100")
    private Integer changeScore;

    @NotBlank(message = "调整原因不能为空")
    @Size(max = 500, message = "调整原因长度不能超过500位")
    private String reason;
}