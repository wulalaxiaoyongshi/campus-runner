package com.campus.runner.modules.ocr.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * OCR 字段识别结果 VO。
 */
@Data
public class OcrFieldVO {

    private Long fieldId;

    private String fieldName;

    private String fieldLabel;

    private String rawValue;

    private String maskedValue;

    private String correctedValue;

    private BigDecimal confidence;

    private String fieldStatus;

    private String fieldStatusText;

    private Integer verified;

    private Integer sortNo;
}