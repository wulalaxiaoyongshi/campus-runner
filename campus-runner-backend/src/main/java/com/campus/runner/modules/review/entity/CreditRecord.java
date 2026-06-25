package com.campus.runner.modules.review.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 信用流水实体。
 *
 * 对应表：credit_record
 *
 * 设计原则：
 * 1. 信用流水不可随意覆盖。
 * 2. 每次信用变化都要留痕。
 * 3. credit_account 是结果，credit_record 是依据。
 */
@Data
@TableName("credit_record")
public class CreditRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 信用流水编号。
     */
    private String recordNo;

    /**
     * 信用主体用户 ID。
     */
    private Long userId;

    /**
     * 主体角色：0未知，1用户，2跑腿员。
     */
    private Integer subjectRole;

    /**
     * 触发规则编码。
     */
    private String ruleCode;

    /**
     * 变更类型：
     * 1评价加分，2评价扣分，3申诉修正，4管理员调整。
     */
    private Integer changeType;

    private Integer changeScore;

    private Integer beforeScore;

    private Integer afterScore;

    /**
     * 业务类型：
     * ORDER_REVIEW、REVIEW_APPEAL、ADMIN_ADJUST。
     */
    private String bizType;

    private Long bizId;

    private String bizNo;

    /**
     * 信用流水幂等键。
     */
    private String idempotentKey;

    private String requestId;

    private String reason;

    /**
     * 操作人类型：1用户，2跑腿员，3管理员，4系统。
     */
    private Integer operatorType;

    private Long operatorId;

    /**
     * JSON 扩展信息。
     *
     * 数据库字段是 json，这里先用 String 承接，避免额外 TypeHandler。
     */
    private String extraJson;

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