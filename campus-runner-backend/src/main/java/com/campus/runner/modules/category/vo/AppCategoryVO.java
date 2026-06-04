package com.campus.runner.modules.category.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 小程序分类 VO。
 * 对应接口：
 * GET /app-api/v1/categories
 */
@Data
public class AppCategoryVO {

    /**
     * 分类 ID。
     */
    private Long categoryId;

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
     * 排序号。
     */
    private Integer sortNo;

    /**
     * 分类说明。
     */
    private String description;
}