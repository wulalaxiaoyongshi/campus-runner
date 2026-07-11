package com.campus.runner.modules.ocr.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * OCR 任务 VO。
 *
 * App 和 Admin 可以复用。
 * Service 层根据调用端设置 filePreviewUrl。
 */
@Data
public class OcrJobVO {

    private Long jobId;

    private String jobNo;

    private String requestId;

    private String ocrType;

    private String ocrTypeText;

    private String businessType;

    private String businessTypeText;

    private Long businessId;

    private Long fileId;

    private String filePreviewUrl;

    private Integer duplicateFileDetected;

    private Long submitUserId;

    private Integer submitUserType;

    private String jobStatus;

    private String jobStatusText;

    private BigDecimal qualityScore;

    private String qualityIssuesJson;

    private String riskLabelsJson;

    private String provider;

    private Integer retryCount;

    private Integer maxRetryCount;

    private LocalDateTime nextRetryTime;

    private String errorCode;

    private String errorMessage;

    private LocalDateTime startTime;

    private LocalDateTime finishTime;

    private Long reviewAdminId;

    private LocalDateTime reviewTime;

    private String reviewRemark;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private List<OcrFieldVO> fields;
}