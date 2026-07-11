package com.campus.runner.modules.eta.entity;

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
 * ETA 回测任务实体。
 *
 * 对应表：eta_backtest_job。
 *
 * 业务含义：
 * 后台管理员启动回测任务后，系统会拿历史已完成订单，
 * 用当前 ETA 算法重新预测一次，然后和真实完成时间对比，
 * 得出 MAE、RMSE、10分钟内准确率等指标。
 */
@Data
@TableName("eta_backtest_job")
public class EtaBacktestJob implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 回测任务编号。
     */
    private String jobNo;

    /**
     * 请求 ID，用于幂等。
     */
    private String requestId;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 回测模型版本。
     */
    private String modelVersion;

    /**
     * 回测开始时间。
     */
    private LocalDateTime startTime;

    /**
     * 回测结束时间。
     */
    private LocalDateTime endTime;

    /**
     * 任务状态：
     * 0待执行，1执行中，2成功，3失败。
     */
    private Integer jobStatus;

    /**
     * 样本数量。
     */
    private Long sampleCount;

    /**
     * 平均绝对误差分钟数。
     */
    private BigDecimal maeMinutes;

    /**
     * 均方根误差分钟数。
     */
    private BigDecimal rmseMinutes;

    /**
     * 10分钟内准确率。
     */
    @TableField("within_10_minutes_rate")
    private BigDecimal within10MinutesRate;

    /**
     * P50 误差分钟数。
     */
    private BigDecimal p50ErrorMinutes;

    /**
     * P90 误差分钟数。
     */
    private BigDecimal p90ErrorMinutes;

    /**
     * 任务开始执行时间。
     */
    private LocalDateTime startedAt;

    /**
     * 任务结束时间。
     */
    private LocalDateTime finishedAt;

    /**
     * 失败原因。
     */
    private String failReason;

    /**
     * 乐观锁版本号。
     */
    private Integer version;

    /**
     * 创建时间。
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 创建人 ID。
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    /**
     * 更新人 ID。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}