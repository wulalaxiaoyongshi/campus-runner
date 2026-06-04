package com.campus.runner.modules.category.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 新增分类请求体。
 *
 * 对应接口：
 * POST /admin-api/v1/categories
 */
@Data
public class CategoryCreateRequest {

    /**
     * 学校 ID。
     *
     * 超级管理员可以传。
     * 普通管理员即使传了，也会被服务端覆盖为自己的 schoolId。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     *
     * 超级管理员可以传。
     * 普通管理员即使传了，也会被服务端覆盖为自己的 campusId。
     */
    private Long campusId;

    /**
     * 分类编码。
     */
    @NotBlank(message = "分类编码不能为空")
    @Size(max = 64, message = "分类编码长度不能超过 64 位")
    @Pattern(regexp = "^[A-Z0-9_]+$", message = "分类编码只能包含大写字母、数字和下划线")
    private String categoryCode;

    /**
     * 分类名称。
     */
    @NotBlank(message = "分类名称不能为空")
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
    @NotNull(message = "最低跑腿费不能为空")
    @DecimalMin(value = "0.00", message = "最低跑腿费不能小于 0")
    private BigDecimal minFee;

    /**
     * 最高跑腿费。
     */
    @NotNull(message = "最高跑腿费不能为空")
    @DecimalMin(value = "0.00", message = "最高跑腿费不能小于 0")
    private BigDecimal maxFee;

    /**
     * 分类状态：0 禁用，1 启用。
     */
    @NotNull(message = "分类状态不能为空")
    @Min(value = 0, message = "分类状态只能是 0 或 1")
    @Max(value = 1, message = "分类状态只能是 0 或 1")
    private Integer categoryStatus;

    /**
     * 排序号。
     */
    @NotNull(message = "排序号不能为空")
    @Min(value = 0, message = "排序号不能小于 0")
    private Integer sortNo;

    /**
     * 分类说明。
     */
    @Size(max = 255, message = "分类说明长度不能超过 255 位")
    private String description;
}