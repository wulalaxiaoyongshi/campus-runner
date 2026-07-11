package com.campus.runner.modules.pricing.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报价组成明细实体。
 *
 * 对应数据库表：price_quote_component。
 *
 * 示例：
 * 总价 7 元可能由这些明细组成：
 * 1. 基础费：3 元
 * 2. 距离费：2 元
 * 3. 夜间加价：2 元
 *
 * 前端展示报价时，可以告诉用户为什么是这个价格。
 */
@Data
@TableName("price_quote_component")
public class PriceQuoteComponent implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 报价 ID。
     */
    private Long quoteId;

    /**
     * 组成类型：
     * 1基础费，2距离费，3时间费，4重量费，5分类费，6优惠，7最低价补足，8最高价限制。
     */
    private Integer componentType;

    /**
     * 命中的规则 ID。
     */
    private Long ruleId;

    /**
     * 命中的规则编码。
     */
    private String ruleCode;

    /**
     * 金额。
     *
     * 注意：
     * 优惠可以为负数。
     */
    private BigDecimal amount;

    /**
     * 展示说明。
     */
    private String description;

    /**
     * 排序号。
     */
    private Integer sortNo;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}