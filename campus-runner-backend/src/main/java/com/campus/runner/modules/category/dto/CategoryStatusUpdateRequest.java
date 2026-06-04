package com.campus.runner.modules.category.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 修改分类状态请求体。
 *
 * 对应接口：
 * PATCH /admin-api/v1/categories/{categoryId}/status
 */
@Data
public class CategoryStatusUpdateRequest {

    /**
     * 分类状态：0 禁用，1 启用。
     */
    @NotNull(message = "分类状态不能为空")
    @Min(value = 0, message = "分类状态只能是 0 或 1")
    @Max(value = 1, message = "分类状态只能是 0 或 1")
    private Integer categoryStatus;
}