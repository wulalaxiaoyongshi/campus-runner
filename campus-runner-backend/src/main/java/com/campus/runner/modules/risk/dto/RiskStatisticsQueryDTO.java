package com.campus.runner.modules.risk.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台查询风控统计 DTO。
 */
@Data
public class RiskStatisticsQueryDTO {

    private LocalDateTime beginTime;

    private LocalDateTime endTime;

    private Long userId;

    private Long runnerId;

    private String deviceFingerprint;
}