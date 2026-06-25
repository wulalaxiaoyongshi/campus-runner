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
 * 评价申诉实体。
 *
 * 对应表：review_appeal
 *
 * activeKey 说明：
 * 1. 申诉未结束时：REVIEW:{reviewId}
 * 2. 申诉结束后：APPEAL:{appealNo}
 *
 * 这样能保证同一评价同一时间只能有一个处理中申诉。
 */
@Data
@TableName("review_appeal")
public class ReviewAppeal implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String appealNo;

    private String activeKey;

    private Long reviewId;

    private Long orderId;

    private String orderNo;

    private Long appellantId;

    /**
     * 申诉人角色：1用户，2跑腿员。
     */
    private Integer appellantRole;

    /**
     * 申诉原因类型：
     * 1内容不实，2恶意差评，3证据不足，4其他。
     */
    private Integer reasonType;

    private String reason;

    /**
     * 申诉状态：0待处理，1处理中，2通过，3驳回，4取消。
     */
    private Integer appealStatus;

    /**
     * 处理决定：
     * 1维持评价，2隐藏评价，3修正信用，4隐藏并修正信用。
     */
    private Integer decision;

    private String handleResult;

    /**
     * 信用修正分，可正可负。
     */
    private Integer creditCorrection;

    private Long handlerAdminId;

    private LocalDateTime handleTime;

    private Integer version;

    private String requestId;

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