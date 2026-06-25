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
 * 订单评价实体。
 *
 * 对应表：order_review
 *
 * 核心约束：
 * UNIQUE(order_id, reviewer_role, deleted)
 *
 * 含义：
 * 同一个订单，用户只能评价一次；
 * 同一个订单，跑腿员也只能评价一次。
 */
@Data
@TableName("order_review")
public class OrderReview implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String reviewNo;

    private Long orderId;

    private String orderNo;

    private Long reviewerId;

    /**
     * 评价人角色：1用户，2跑腿员。
     */
    private Integer reviewerRole;

    private Long revieweeId;

    /**
     * 被评价人角色：1用户，2跑腿员。
     */
    private Integer revieweeRole;

    /**
     * 评分：1-5。
     */
    private Integer rating;

    private String content;

    /**
     * 评价标签 JSON 数组。
     */
    private String tagsJson;

    /**
     * 是否匿名：0否，1是。
     */
    private Integer anonymousFlag;

    /**
     * 可见性：1可见，2管理员隐藏，3用户删除。
     */
    private Integer visibility;

    /**
     * 评价状态：1正常，2申诉处理中，3申诉已处理。
     */
    private Integer reviewStatus;

    /**
     * 本次评价产生的信用分影响。
     */
    private Integer creditImpact;

    private LocalDateTime editableUntil;

    private LocalDateTime appealDeadline;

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