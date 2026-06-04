package com.campus.runner.modules.category.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 后台分类查询 DTO。
 * 对应接口：
 * GET /admin-api/v1/categories
 * 说明：
 * 1. 接口截图是列表接口，不分页。
 * 2. 这里保留可选筛选条件，前端不传也可以正常查询。
 * @author cjy
 */
@Data
public class CategoryQueryDTO {

    /**
     * 学校 ID。
     * 超级管理员可传。
     * 普通管理员会被服务端强制限制为自己的 schoolId。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     * 超级管理员可传。
     * 普通管理员会被服务端强制限制为自己的 campusId。
     */
    private Long campusId;

    /**
     * 分类名称，模糊查询。
     */
    private String categoryName;

    /**
     * 分类状态：0 禁用，1 启用。
     */
    @Min(value = 0, message = "分类状态只能是 0 或 1")
    @Max(value = 1, message = "分类状态只能是 0 或 1")
    private Integer categoryStatus;
}