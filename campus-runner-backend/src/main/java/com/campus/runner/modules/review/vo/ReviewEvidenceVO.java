package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评价证据 VO。
 */
@Data
@Builder
public class ReviewEvidenceVO {

    private Long id;

    private Long reviewId;

    private Long fileId;

    private Long uploaderId;

    private Integer evidenceType;

    private String evidenceTypeText;

    private Integer sortNo;

    /**
     * 后续如果 file_resource 已接入，可以补 fileUrl/fileName。
     */
    private String fileUrl;

    private String fileName;

    private LocalDateTime createTime;
}