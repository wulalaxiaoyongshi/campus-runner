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
 * 信用账户实体。
 *
 * 对应表：credit_account
 *
 * 作用：
 * 1. 保存每个用户当前信用分和信用等级。
 * 2. 只保存汇总结果。
 * 3. 每次分数变化必须先写 credit_record，再更新 credit_account。
 */
@Data
@TableName("credit_account")
public class CreditAccount implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private Long userId;

    /**
     * 当前信用分。
     */
    private Integer creditScore;

    /**
     * 信用等级：S/A/B/C/D。
     */
    private String levelCode;

    private Integer totalReviewCount;

    private Integer positiveCount;

    private Integer negativeCount;

    private Integer appealCount;

    private Integer appealSuccessCount;

    private Integer manualAdjustCount;

    /**
     * 账户状态：0冻结，1正常。
     */
    private Integer accountStatus;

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