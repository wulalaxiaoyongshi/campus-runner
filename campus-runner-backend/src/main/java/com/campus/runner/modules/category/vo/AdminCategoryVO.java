package com.campus.runner.modules.category.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台分类 VO。
 *
 * 对应接口：
 * GET /admin-api/v1/categories
 */
@Data
public class AdminCategoryVO {

    /**
     * 分类 ID。
     */
    private Long categoryId;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 分类编码。
     */
    private String categoryCode;

    /**
     * 分类名称。
     */
    private String categoryName;

    /**
     * 分类图标。
     */
    private String categoryIcon;

    /**
     * 最低跑腿费。
     */
    private BigDecimal minFee;

    /**
     * 最高跑腿费。
     */
    private BigDecimal maxFee;

    /**
     * 分类状态：0 禁用，1 启用。
     */
    private Integer categoryStatus;

    /**
     * 排序号。
     */
    private Integer sortNo;

    /**
     * 分类说明。
     */
    private String description;

    /**
     * 创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    private LocalDateTime updateTime;
}