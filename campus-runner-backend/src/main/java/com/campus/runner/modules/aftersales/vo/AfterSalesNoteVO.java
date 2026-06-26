package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 售后备注 VO。
 */
@Data
@Builder
public class AfterSalesNoteVO {

    private Long id;

    private Long caseId;

    private String caseNo;

    private Long adminId;

    private String adminName;

    private Integer noteType;

    private String noteTypeText;

    private Integer visibility;

    private String visibilityText;

    private String content;

    private LocalDateTime createTime;
}