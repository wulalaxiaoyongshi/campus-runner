package com.campus.runner.modules.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 提交订单评价请求。
 *
 * 对应接口：
 * POST /app-api/v1/orders/{orderId}/reviews
 */
@Data
public class ReviewCreateRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 评分：1-5。
     */
    @Min(value = 1, message = "评分不能小于1")
    @Max(value = 5, message = "评分不能大于5")
    private Integer rating;

    /**
     * 评价内容。
     */
    @Size(max = 1000, message = "评价内容长度不能超过1000位")
    private String content;

    /**
     * 评价标签。
     */
    @Size(max = 10, message = "评价标签不能超过10个")
    private List<String> tags;

    /**
     * 是否匿名。
     */
    private Boolean anonymous;

    /**
     * 证据文件 ID 列表。
     */
    @Size(max = 9, message = "评价证据不能超过9个")
    private List<Long> evidenceFileIds;
}