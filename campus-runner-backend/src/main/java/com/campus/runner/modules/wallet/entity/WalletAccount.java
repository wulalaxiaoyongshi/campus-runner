package com.campus.runner.modules.wallet.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 钱包账户实体。
 *
 * 对应数据库表：wallet_account
 */
@Data
@TableName("wallet_account")
public class WalletAccount {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 钱包账户编号。
     */
    private String accountNo;

    private Long userId;

    /**
     * 可提现余额。
     */
    private BigDecimal availableBalance;

    /**
     * 冻结金额。
     */
    private BigDecimal frozenBalance;

    /**
     * 累计收入。
     */
    private BigDecimal totalIncome;

    /**
     * 累计提现金额。
     */
    private BigDecimal totalWithdraw;

    /**
     * 钱包状态：0禁用，1正常，2冻结。
     */
    private Integer accountStatus;

    /**
     * 乐观锁版本号。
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

    /**
     * 钱包账户原则上不建议删除。
     */
    @TableLogic
    private Long deleted;
}