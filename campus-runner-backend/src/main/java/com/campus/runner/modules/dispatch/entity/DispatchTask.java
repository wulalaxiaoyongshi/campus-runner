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
 * 智能派单任务实体。
 *
 * 对应表：dispatch_task。
 */
@Data
@TableName("dispatch_task")
public class DispatchTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 派单任务编号。
     */
    private String taskNo;

    /**
     * 幂等请求ID。
     */
    private String requestId;

    private Long orderId;

    private String orderNo;

    /**
     * 派单类型：AUTO、MANUAL、RETRY。
     */
    private String dispatchType;

    /**
     * 触发来源：ADMIN、SYSTEM、APP。
     */
    private String triggerSource;

    /**
     * 任务状态：0待执行，1执行中，2成功，3失败，4取消。
     */
    private Integer taskStatus;

    /**
     * 最终选中的跑腿员用户ID。
     */
    private Long selectedRunnerId;

    /**
     * 最终选中跑腿员姓名快照。
     */
    private String selectedRunnerName;

    /**
     * 最终选中跑腿员评分。
     */
    private BigDecimal selectedScore;

    /**
     * 候选人数。
     */
    private Integer candidateCount;

    /**
     * 失败原因。
     */
    private String failReason;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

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