package com.campus.runner.modules.aftersales.dto;

import lombok.Data;

/**
 * 创建售后时间线命令。
 *
 * 时间线是售后进度查询的核心：
 * 1. App 端展示 visibleToUser = true 的时间线。
 * 2. Admin 端展示全部时间线。
 */
@Data
public class AfterSalesTimelineCreateCommand {

    private Long caseId;

    private String eventType;

    private String eventTitle;

    private String eventContent;

    private Integer fromStatus;

    private Integer toStatus;

    private Integer operatorType;

    private Long operatorId;

    private String operatorNameSnapshot;

    private Boolean visibleToUser;

    private Object snapshot;
}