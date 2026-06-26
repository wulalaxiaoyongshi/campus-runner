package com.campus.runner.modules.aftersales.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 创建统一售后案件命令。
 *
 * 注意：
 * 1. 这是内部命令对象，不是前端请求 DTO。
 * 2. 投诉、退款、取消申请、评价申诉同步售后案件时，都构造这个对象。
 * 3. sourceType + sourceId 是幂等来源，同一个来源只能创建一个 after_sales_case。
 */
@Data
public class AfterSalesCaseCreateCommand {

    private Long schoolId;

    private Long campusId;

    /**
     * 案件类型：
     * 1投诉，2订单取消，3退款，4评价申诉，5其他。
     */
    private Integer caseType;

    /**
     * 来源类型：
     * COMPLAINT、ORDER_CANCEL、REFUND、REVIEW_APPEAL、OTHER。
     */
    private String sourceType;

    private Long sourceId;

    private String sourceNo;

    private Long orderId;

    private String orderNo;

    private Long applicantId;

    /**
     * 申请人角色：
     * 1用户，2跑腿员，3管理员，4系统。
     */
    private Integer applicantRole;

    private Long respondentId;

    private Integer respondentRole;

    private String title;

    private String description;

    /**
     * 初始案件状态。
     *
     * 不传默认：SUBMITTED。
     */
    private Integer caseStatus;

    /**
     * 优先级。
     *
     * 不传默认：NORMAL。
     */
    private Integer priority;

    private Long assigneeAdminId;

    private LocalDateTime slaDeadline;

    /**
     * 操作人类型。
     */
    private Integer operatorType;

    private Long operatorId;

    private String operatorNameSnapshot;

    /**
     * 创建时间线时是否用户可见。
     */
    private Boolean visibleToUser;

    /**
     * 创建事件快照。
     */
    private Object snapshot;
}