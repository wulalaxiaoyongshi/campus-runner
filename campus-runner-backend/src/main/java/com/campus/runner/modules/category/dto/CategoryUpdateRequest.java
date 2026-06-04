package com.campus.runner.modules.category.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * @author cjy
 * 修改分类请求体。
 * 对应接口：
 * PUT /admin-api/v1/categories/{categoryId}
 * 业务规则：
 * 1. 不允许修改 categoryCode。
 * 2. 不允许修改 schoolId/campusId。
 * 3. 只允许修改展示信息、金额、状态、排序、说明。
 */
@Data
public class CategoryUpdateRequest {

    /**
     * 分类名称。
     */
    @Size(max = 64, message = "分类名称长度不能超过 64 位")
    private String categoryName;

    /**
     * 分类图标 URL。
     */
    @Size(max = 512, message = "分类图标长度不能超过 512 位")
    private String categoryIcon;

    /**
     * 最低跑腿费。
     */
    @DecimalMin(value = "0.00", message = "最低跑腿费不能小于 0")
    private BigDecimal minFee;

    /**
     * 最高跑腿费。
     */
    @DecimalMin(value = "0.00", message = "最高跑腿费不能小于 0")
    private BigDecimal maxFee;

    /**
     * 分类状态：0 禁用，1 启用。
     */
    @Min(value = 0, message = "分类状态只能是 0 或 1")
    @Max(value = 1, message = "分类状态只能是 0 或 1")
    private Integer categoryStatus;

    /**
     * 排序号。
     */
    @Min(value = 0, message = "排序号不能小于 0")
    private Integer sortNo;

    /**
     * 分类说明。
     */
    @Size(max = 255, message = "分类说明长度不能超过 255 位")
    private String description;
}