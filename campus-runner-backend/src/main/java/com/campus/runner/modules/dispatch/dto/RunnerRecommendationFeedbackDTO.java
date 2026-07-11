package com.campus.runner.modules.dispatch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 跑腿员推荐行为反馈请求。
 *
 * 对应接口：
 * POST /app-api/v1/runner/order-recommendations/{recommendationId}/feedback
 */
@Data
public class RunnerRecommendationFeedbackDTO {

    /**
     * 幂等请求 ID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64")
    private String requestId;

    /**
     * 反馈类型：
     * VIEW、CLICK、IGNORE、ACCEPT、DISLIKE。
     */
    @NotBlank(message = "feedbackType不能为空")
    @Size(max = 32, message = "feedbackType长度不能超过32")
    private String feedbackType;

    /**
     * 反馈备注。
     */
    @Size(max = 255, message = "feedbackRemark长度不能超过255")
    private String feedbackRemark;
}