package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 跑腿员最新位置 VO。
 */
@Data
@Builder
public class RunnerLocationVO {

    private Long orderId;

    private String orderNo;

    private Long runnerId;

    private String runnerName;

    private BigDecimal longitude;

    private BigDecimal latitude;

    private BigDecimal accuracy;

    private BigDecimal speed;

    private BigDecimal direction;

    private BigDecimal altitude;

    private LocalDateTime reportTime;

    private Long trackId;

    private String sourceType;

    private Boolean abnormal;

    private String abnormalReason;
}