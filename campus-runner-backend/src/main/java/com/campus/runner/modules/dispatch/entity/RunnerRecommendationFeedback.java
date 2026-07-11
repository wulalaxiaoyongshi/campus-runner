package com.campus.runner.modules.dispatch.entity;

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
 * 跑腿员推荐反馈实体。
 *
 * 对应表：runner_recommendation_feedback。
 */
@Data
@TableName("runner_recommendation_feedback")
public class RunnerRecommendationFeedback implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 反馈编号。
     */
    private String feedbackNo;

    /**
     * 幂等请求ID。
     */
    private String requestId;

    private Long recommendationId;

    private String recommendationNo;

    /**
     * 跑腿员用户ID。
     */
    private Long runnerId;

    private Long orderId;

    private String orderNo;

    /**
     * 反馈类型：VIEW、CLICK、IGNORE、ACCEPT、DISLIKE。
     */
    private String feedbackType;

    private String feedbackRemark;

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