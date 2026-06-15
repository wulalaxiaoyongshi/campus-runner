package com.campus.runner.modules.order.entity;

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
 * 平台抽成收入记录实体。
 *
 * 对应数据库表：platform_income_record。
 */
@Data
@TableName("platform_income_record")
public class PlatformIncomeRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 平台收入流水号。
     */
    private String incomeNo;

    /**
     * 订单 ID。
     */
    private Long orderId;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 下单用户 ID。
     */
    private Long userId;

    /**
     * 跑腿员用户 ID。
     */
    private Long runnerId;

    /**
     * 订单金额。
     */
    private BigDecimal orderAmount;

    /**
     * 抽成比例。
     */
    private BigDecimal commissionRate;

    /**
     * 平台抽成收入金额。
     */
    private BigDecimal incomeAmount;

    /**
     * 收入状态：1已入账，2已冲正。
     */
    private Integer incomeStatus;

    /**
     * 收入入账时间。
     */
    private LocalDateTime incomeTime;

    /**
     * 备注。
     */
    private String remark;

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