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
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 派单候选跑腿员实体。
 *
 * 对应表：dispatch_task_candidate。
 */
@Data
@TableName("dispatch_task_candidate")
public class DispatchTaskCandidate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 派单任务ID。
     *
     * 后台单独计算候选人时可以为空。
     */
    private Long taskId;

    private String taskNo;

    private Long orderId;

    private String orderNo;

    /**
     * 跑腿员用户ID。
     */
    private Long runnerId;

    private String runnerName;

    private String runnerPhone;

    /**
     * 跑腿员到取件点距离，单位米。
     */
    private BigDecimal distanceMeters;

    private BigDecimal distanceScore;

    private BigDecimal ratingScore;

    private BigDecimal creditScore;

    private BigDecimal activityScore;

    /**
     * 综合得分。
     */
    private BigDecimal totalScore;

    /**
     * 评分明细JSON。
     *
     * MySQL 是 json 字段，Java 这里用 String 接收。
     */
    private String scoreDetailJson;

    /**
     * 候选状态：0候选，1已选中，2已跳过。
     */
    private Integer candidateStatus;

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