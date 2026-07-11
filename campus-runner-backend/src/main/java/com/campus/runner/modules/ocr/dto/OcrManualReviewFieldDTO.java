package com.campus.runner.modules.ocr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * OCR 人工复核字段 DTO。
 */
@Data
public class OcrManualReviewFieldDTO {

    /**
     * 字段名。
     */
    @NotBlank(message = "fieldName 不能为空")
    @Size(max = 64, message = "fieldName 长度不能超过 64")
    private String fieldName;

    /**
     * 人工修正后的值。
     */
    @Size(max = 1000, message = "correctedValue 长度不能超过 1000")
    private String correctedValue;
}