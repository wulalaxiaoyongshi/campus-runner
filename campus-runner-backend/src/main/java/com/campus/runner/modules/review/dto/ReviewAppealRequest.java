package com.campus.runner.modules.review.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 发起评价申诉请求。
 *
 * 对应接口：
 * POST /app-api/v1/reviews/{reviewId}/appeals
 */
@Data
public class ReviewAppealRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 申诉原因类型：
     * 1内容不实，2恶意差评，3证据不足，4其他。
     */
    @NotNull(message = "申诉原因类型不能为空")
    private Integer reasonType;

    @NotBlank(message = "申诉原因不能为空")
    @Size(max = 1000, message = "申诉原因长度不能超过1000位")
    private String reason;

    /**
     * 申诉证据文件 ID。
     *
     * 第一版先保留字段，后续可扩展 review_appeal_evidence 表。
     */
    @Size(max = 9, message = "申诉证据不能超过9个")
    private List<Long> evidenceFileIds;
}