package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 跑腿员轨迹点 VO。
 */
@Data
@Builder
public class RunnerLocationTrackVO {

    private Long id;

    private Long orderId;

    private String orderNo;

    private Long runnerId;

    private String requestId;

    private Long clientSeq;

    private BigDecimal longitude;

    private BigDecimal latitude;

    private BigDecimal accuracy;

    private BigDecimal speed;

    private BigDecimal direction;

    private BigDecimal altitude;

    private LocalDateTime reportTime;

    private LocalDateTime receiveTime;

    private Integer abnormalFlag;

    private Boolean abnormal;

    private String abnormalReason;

    private String sourceType;
}