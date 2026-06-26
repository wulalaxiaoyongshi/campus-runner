package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 售后时间线 VO。
 */
@Data
@Builder
public class AfterSalesTimelineVO {

    private Long id;

    private Long caseId;

    private String caseNo;

    private String eventType;

    private String eventTitle;

    private String eventContent;

    private Integer fromStatus;

    private String fromStatusText;

    private Integer toStatus;

    private String toStatusText;

    private Integer operatorType;

    private String operatorTypeText;

    private Long operatorId;

    private String operatorNameSnapshot;

    private Integer visibleToUser;

    private Boolean userVisible;

    private String snapshotJson;

    private LocalDateTime createTime;
}