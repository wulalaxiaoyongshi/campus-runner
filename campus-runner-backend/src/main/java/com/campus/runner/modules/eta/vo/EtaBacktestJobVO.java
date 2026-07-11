package com.campus.runner.modules.eta.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ETA 回测任务返回对象。
 */
@Data
public class EtaBacktestJobVO {

    private Long id;

    private String jobNo;

    private String requestId;

    private Long schoolId;

    private Long campusId;

    private String modelVersion;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /**
     * 任务状态：0待执行，1执行中，2成功，3失败。
     */
    private Integer jobStatus;

    private String jobStatusName;

    private Long sampleCount;

    private BigDecimal maeMinutes;

    private BigDecimal rmseMinutes;

    private BigDecimal within10MinutesRate;

    private BigDecimal p50ErrorMinutes;

    private BigDecimal p90ErrorMinutes;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private String failReason;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}