package com.campus.runner.modules.withdraw.entity;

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
 * 提现记录实体。
 *
 * 对应数据库表：withdraw_record。
 *
 * 提现状态：
 * 0 待审核
 * 1 处理中
 * 2 提现成功
 * 3 审核拒绝
 * 4 已取消
 * 5 打款失败
 */
@Data
@TableName("withdraw_record")
public class WithdrawRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 提现记录主键。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 平台提现编号。
     */
    private String withdrawNo;

    /**
     * 用户提现幂等请求 ID。
     */
    private String requestId;

    /**
     * 提现用户 ID。
     */
    private Long userId;

    /**
     * 钱包账户 ID。
     */
    private Long walletId;

    /**
     * 用户申请提现金额。
     */
    private BigDecimal withdrawAmount;

    /**
     * 提现手续费。
     */
    private BigDecimal withdrawFee;

    /**
     * 实际到账金额。
     */
    private BigDecimal actualArrivalAmount;

    /**
     * 提现账户类型：
     * 1 线下人工
     * 2 微信零钱
     * 3 支付宝
     * 4 银行卡
     */
    private Integer withdrawAccountType;

    /**
     * 收款人姓名。
     */
    private String accountName;

    /**
     * 脱敏后的收款账号。
     */
    private String accountNoMasked;

    /**
     * AES-GCM 加密后的收款账号。
     *
     * 不能在普通查询接口中返回。
     */
    private String accountNoEncrypted;

    /**
     * 平台内部转账单号。
     */
    private String transferNo;

    /**
     * 第三方转账编号。
     */
    private String thirdTransferId;

    /**
     * 提现状态。
     */
    private Integer withdrawStatus;

    /**
     * 审核拒绝原因。
     */
    private String rejectReason;

    /**
     * 打款失败原因。
     */
    private String failReason;

    /**
     * 审核管理员 ID。
     */
    private Long auditUser;

    /**
     * 审核时间。
     */
    private LocalDateTime auditTime;

    /**
     * 提现完成时间。
     */
    private LocalDateTime completeTime;

    /**
     * 备注。
     */
    private String remark;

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
     * 提现记录原则上不建议删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}