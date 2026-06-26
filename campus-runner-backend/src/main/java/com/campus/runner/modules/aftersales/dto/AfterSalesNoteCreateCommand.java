package com.campus.runner.modules.aftersales.dto;

import lombok.Data;

/**
 * 创建售后备注命令。
 *
 * 备注一般来自后台：
 * 1. 管理员处理说明。
 * 2. 内部沟通。
 * 3. 风险提示。
 */
@Data
public class AfterSalesNoteCreateCommand {

    private Long caseId;

    private Long adminId;

    /**
     * 备注类型：
     * 1普通备注，2处理结论，3风险提示。
     */
    private Integer noteType;

    /**
     * 可见性：
     * 0仅后台，1用户可见。
     */
    private Integer visibility;

    private String content;

    /**
     * 是否同步写一条时间线。
     */
    private Boolean createTimeline;

    private Object snapshot;
}