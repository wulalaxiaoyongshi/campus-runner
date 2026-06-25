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
 * 信用规则实体。
 *
 * 对应表：credit_rule
 *
 * 作用：
 * 1. 定义不同业务场景下信用分怎么变。
 * 2. 评价加分、评价扣分、申诉修正、管理员调整都从这里找规则。
 * 3. 后续修改规则时用 version 做乐观锁。
 */
@Data
@TableName("credit_rule")
public class CreditRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 规则编码。
     *
     * 例如：
     * REVIEW_POSITIVE
     * REVIEW_NEUTRAL
     * REVIEW_NEGATIVE
     * REVIEW_APPEAL_CORRECTION
     * ADMIN_MANUAL_ADJUST
     */
    private String ruleCode;

    private String ruleName;

    /**
     * 场景：
     * ORDER_REVIEW、REVIEW_APPEAL、ADMIN_ADJUST。
     */
    private String scene;

    /**
     * 作用对象角色：
     * 0不限，1用户，2跑腿员。
     */
    private Integer subjectRole;

    /**
     * 最低评分。
     */
    private Integer minRating;

    /**
     * 最高评分。
     */
    private Integer maxRating;

    /**
     * 信用分变化值，可正可负。
     */
    private Integer changeScore;

    /**
     * 单日触发次数限制。
     */
    private Integer dailyLimit;

    /**
     * 规则状态：0禁用，1启用。
     */
    private Integer ruleStatus;

    private String remark;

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