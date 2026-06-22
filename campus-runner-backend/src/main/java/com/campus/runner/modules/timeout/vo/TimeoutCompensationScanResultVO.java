package com.campus.runner.modules.timeout.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超时任务补偿扫描结果 VO。
 */
@Data
@Builder
public class TimeoutCompensationScanResultVO {

    /**
     * 扫描开始时间。
     */
    private LocalDateTime beginTime;

    /**
     * 扫描结束时间。
     */
    private LocalDateTime endTime;

    /**
     * 扫描到的任务数。
     */
    private Integer scannedCount;

    /**
     * 成功重新发布的任务数。
     */
    private Integer republishedCount;

    /**
     * 跳过数量。
     */
    private Integer skippedCount;

    /**
     * 失败数量。
     */
    private Integer failedCount;

    /**
     * 处理的任务 ID。
     */
    private List<Long> taskIds;

    /**
     * 结果说明。
     */
    private String message;
}