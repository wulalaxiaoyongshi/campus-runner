package com.campus.runner.modules.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员处理评价申诉请求。
 *
 * 对应接口：
 * POST /admin-api/v1/review-appeals/{appealId}/handle
 */
@Data
public class ReviewAppealHandleRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 处理后的申诉状态：
     * 2通过，3驳回。
     */
    @NotNull(message = "处理状态不能为空")
    private Integer appealStatus;

    /**
     * 处理决定：
     * 1维持评价，2隐藏评价，3修正信用，4隐藏并修正信用。
     */
    @NotNull(message = "处理决定不能为空")
    private Integer decision;

    /**
     * 信用修正分。
     *
     * 通过申诉后可以给被错误扣分的一方加回分数。
     */
    @Min(value = -100, message = "信用修正分不能小于-100")
    @Max(value = 100, message = "信用修正分不能大于100")
    private Integer creditCorrection = 0;

    @NotBlank(message = "处理结果不能为空")
    @Size(max = 1000, message = "处理结果长度不能超过1000位")
    private String handleResult;
}