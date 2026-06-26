package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * App 端订单取消申请 VO。
 *
 * 说明：
 * 1. 真实表字段叫 cancelNo。
 * 2. requestNo 保留是为了兼容前端通用字段。
 */
@Data
@Builder
public class CancelRequestPageVO {

    private Long id;

    private String cancelNo;

    private String requestNo;

    private Long orderId;

    private String orderNo;

    private Long applicantId;

    private Integer applicantRole;

    private String applicantRoleText;

    private Integer requestStatus;

    private String requestStatusText;

    private Integer cancelReasonType;

    private String cancelReasonTypeText;

    private String cancelReason;

    private String handleResult;

    private Long handlerAdminId;

    private String handlerAdminName;

    private LocalDateTime handleTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Long afterSalesCaseId;

    private String afterSalesCaseNo;

    private Integer afterSalesCaseStatus;

    private String afterSalesCaseStatusText;

    private List<AfterSalesTimelineVO> timelines;
}