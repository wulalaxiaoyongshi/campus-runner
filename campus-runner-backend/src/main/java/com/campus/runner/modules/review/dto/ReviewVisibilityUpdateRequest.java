package com.campus.runner.modules.review.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员修改评价可见性请求。
 *
 * 对应接口：
 * PATCH /admin-api/v1/reviews/{reviewId}/visibility
 */
@Data
public class ReviewVisibilityUpdateRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 可见性：
     * 1可见，2管理员隐藏。
     *
     * 管理端不建议设置为 3用户删除。
     */
    @NotNull(message = "评价可见性不能为空")
    private Integer visibility;

    @Size(max = 500, message = "操作原因长度不能超过500位")
    private String reason;
}