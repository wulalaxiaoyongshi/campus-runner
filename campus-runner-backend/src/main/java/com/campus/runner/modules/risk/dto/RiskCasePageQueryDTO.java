package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台分页查询风控案件 DTO。
 */
@Data
public class RiskCasePageQueryDTO {

    @Min(value = 1, message = "pageNo最小为1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize最小为1")
    @Max(value = 100, message = "pageSize最大为100")
    private Long pageSize = 10L;

    private String caseNo;

    private String sourceEventNo;

    /**
     * 风险主体类型：1用户，2跑腿员，3设备，4订单。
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
     * 案件优先级：1低，2中，3高，4紧急。
     */
    private Integer casePriority;

    /**
     * 案件状态：0待分派，1待处理，2处理中，3已处理，4已驳回，5已关闭。
     */
    private Integer caseStatus;

    private Long assignedAdminId;

    private LocalDateTime beginTime;

    private LocalDateTime endTime;
}