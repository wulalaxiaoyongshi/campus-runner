package com.campus.runner.modules.eta.mq.message;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ETA 回测启动消息。
 *
 * 发送时机：
 * 后台管理员调用：
 * POST /admin-api/v1/eta/backtests
 *
 * 为什么用 MQ：
 * 回测任务可能很耗时，不能让 HTTP 请求一直等。
 */
@Data
public class EtaBacktestStartMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 回测任务 ID。
     */
    private Long jobId;

    /**
     * 回测任务编号。
     */
    private String jobNo;

    /**
     * 请求 ID。
     */
    private String requestId;

    /**
     * 操作管理员 ID。
     */
    private Long adminId;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 模型版本。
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
     * 样本数量上限。
     */
    private Long sampleLimit;
}