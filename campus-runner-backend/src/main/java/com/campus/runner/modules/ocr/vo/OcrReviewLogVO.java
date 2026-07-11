package com.campus.runner.modules.ocr.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * OCR 人工复核日志 VO。
 */
@Data
public class OcrReviewLogVO {

    private Long reviewLogId;

    private Long jobId;

    private Long reviewAdminId;

    private String decision;

    private String decisionText;

    private String beforeStatus;

    private String afterStatus;

    private String correctedFieldsJson;

    private String remark;

    private Integer jobVersion;

    private LocalDateTime createTime;
}