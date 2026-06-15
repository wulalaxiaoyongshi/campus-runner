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
 * 订单资金记录。
 *
 * 对应数据库表：order_fund_record。
 */
@Data
@TableName("order_fund_record")
public class OrderFundRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private Long orderId;

    private String orderNo;

    private Long userId;

    /**
     * 接单前为空，跑腿员接单后更新。
     */
    private Long runnerId;

    /**
     * 订单支付金额。
     */
    private BigDecimal orderAmount;

    /**
     * 当前冻结金额。
     *
     * 支付时通常等于订单金额。
     */
    private BigDecimal frozenAmount;

    /**
     * 跑腿员收入金额快照。
     */
    private BigDecimal runnerIncomeAmount;

    /**
     * 平台佣金金额快照。
     */
    private BigDecimal platformCommissionAmount;

    /**
     * 平台佣金比例快照。
     */
    private BigDecimal commissionRateSnapshot;

    /**
     * 资金状态：
     * 1 已冻结
     * 2 已结算
     * 3 已退款
     * 4 已关闭
     */
    private Integer fundStatus;

    private LocalDateTime freezeTime;

    private LocalDateTime settleTime;

    private LocalDateTime refundTime;

    private LocalDateTime closeTime;

    /**
     * 资金记录乐观锁版本。
     */
    private Integer version;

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