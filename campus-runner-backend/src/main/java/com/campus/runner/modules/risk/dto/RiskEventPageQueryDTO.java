package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台分页查询风险事件 DTO。
 */
@Data
public class RiskEventPageQueryDTO {

    @Min(value = 1, message = "pageNo最小为1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize最小为1")
    @Max(value = 100, message = "pageSize最大为100")
    private Long pageSize = 10L;

    private String eventNo;

    private String eventType;

    /**
     * 主体类型：1用户，2跑腿员，3设备，4订单。
     */
    private Integer subjectType;

    private Long userId;

    private Long runnerId;

    private Long orderId;

    private String orderNo;

    private String deviceFingerprint;

    /**
     * 风险等级：1低，2中，3高，4严重。
     */
    private Integer riskLevel;

    /**
     * 事件状态：0待处理，1已处理，2已忽略，3已生成案件。
     */
    private Integer eventStatus;

    private String ruleCode;

    private LocalDateTime beginTime;

    private LocalDateTime endTime;
}