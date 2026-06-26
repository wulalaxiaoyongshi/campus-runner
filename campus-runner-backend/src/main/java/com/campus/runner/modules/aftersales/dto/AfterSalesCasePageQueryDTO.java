package com.campus.runner.modules.aftersales.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 售后案件分页查询 DTO。
 *
 * App 端查询自己的售后案件；
 * Admin 端查询全部或本校区售后案件。
 */
@Data
public class AfterSalesCasePageQueryDTO {

    private Long pageNo = 1L;

    private Long pageSize = 10L;

    private String caseNo;

    private Integer caseType;

    private String sourceType;

    private Long sourceId;

    private String sourceNo;

    private Long orderId;

    private String orderNo;

    private Long applicantId;

    private Integer applicantRole;

    private Long respondentId;

    private Integer respondentRole;

    private Integer caseStatus;

    private Integer priority;

    private Long assigneeAdminId;

    /**
     * 后台查询“只看我处理的”时使用。
     */
    private Boolean onlyMine;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastEventBeginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastEventEndTime;
}