package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投诉证据 VO。
 *
 * 第一版主要展示 fileId。
 * 如果你的 file_resource 已有 fileUrl/fileName，后续 Service 里可以补充。
 */
@Data
@Builder
public class ComplaintEvidenceVO {

    private Long id;

    private Long complaintId;

    private Long fileId;

    private String fileUrl;

    private String fileName;

    private Integer evidenceType;

    private String evidenceTypeText;

    private Long uploaderId;

    private LocalDateTime createTime;
}