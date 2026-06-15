package com.campus.runner.modules.wallet.entity;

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
 * 钱包流水实体。
 *
 * 对应数据库表：wallet_flow。
 */
@Data
@TableName("wallet_flow")
public class WalletFlow implements Serializable {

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
     * 钱包流水号。
     */
    private String flowNo;

    /**
     * 钱包账户 ID。
     */
    private Long walletId;

    /**
     * 用户 ID。
     */
    private Long userId;

    /**
     * 关联订单 ID。
     */
    private Long relatedOrderId;

    /**
     * 关联订单编号。
     */
    private String relatedOrderNo;

    /**
     * 关联提现记录 ID。
     */
    private Long relatedWithdrawId;

    /**
     * 业务单号。
     */
    private String bizNo;

    /**
     * 幂等键。
     */
    private String idempotentKey;

    /**
     * 流水类型。
     */
    private Integer flowType;

    /**
     * 资金方向。
     */
    private Integer direction;

    /**
     * 变动金额。
     */
    private BigDecimal amount;

    /**
     * 变动前可提现余额。
     */
    private BigDecimal availableBefore;

    /**
     * 变动后可提现余额。
     */
    private BigDecimal availableAfter;

    /**
     * 变动前冻结金额。
     */
    private BigDecimal frozenBefore;

    /**
     * 变动后冻结金额。
     */
    private BigDecimal frozenAfter;

    /**
     * 流水状态：0失败，1成功。
     */
    private Integer flowStatus;

    /**
     * 流水备注。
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