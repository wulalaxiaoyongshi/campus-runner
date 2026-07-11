package com.campus.runner.modules.ocr.provider;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * OCR 字段识别结果。
 *
 * 说明：
 * 1. Provider 识别出来的是字段结果。
 * 2. ServiceImpl 后面会把它转换成 ocr_field 表记录。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OcrFieldResult {

    /**
     * 字段名，例如 studentName、studentNo、pickupCode。
     */
    private String fieldName;

    /**
     * 字段中文名，例如 姓名、学号、取件码。
     */
    private String fieldLabel;

    /**
     * OCR 原始识别值。
     */
    private String rawValue;

    /**
     * 脱敏后的展示值。
     */
    private String maskedValue;

    /**
     * 字段置信度，0~1。
     */
    private BigDecimal confidence;

    /**
     * 识别框坐标 JSON。
     *
     * Mock 版可以为空。
     * 真实 OCR 服务可保存坐标。
     */
    private String boundingBoxJson;

    /**
     * 字段状态：
     * EXTRACTED / MISSING / AMBIGUOUS / INVALID / CONFIRMED。
     */
    private String fieldStatus;

    /**
     * 候选识别结果 JSON。
     */
    private String candidatesJson;

    /**
     * 是否已确认：0否，1是。
     */
    private Integer verified;

    /**
     * 排序号。
     */
    private Integer sortNo;
}