package com.campus.runner.modules.ocr.provider;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * OCR Provider 返回的识别结果。
 *
 * 说明：
 * 1. 不直接返回给前端。
 * 2. ServiceImpl 会把它落库到 ocr_job 和 ocr_field。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OcrRecognitionResult {

    /**
     * 是否调用成功。
     */
    private Boolean success;

    /**
     * 建议任务状态：
     * SUCCESS / FAILED / MANUAL_REVIEW。
     */
    private String suggestedJobStatus;

    /**
     * OCR 服务提供方，例如 mock、tencent、aliyun。
     */
    private String provider;

    /**
     * 第三方请求ID。
     *
     * Mock 版用本地生成值。
     */
    private String providerRequestId;

    /**
     * 识别质量分，0~1。
     */
    private BigDecimal qualityScore;

    /**
     * 质量问题 JSON。
     */
    private String qualityIssuesJson;

    /**
     * 风险标签 JSON。
     */
    private String riskLabelsJson;

    /**
     * 第三方原始响应 JSON。
     */
    private String providerRawResponse;

    /**
     * 错误码。
     */
    private String errorCode;

    /**
     * 错误信息。
     */
    private String errorMessage;

    /**
     * 字段识别结果。
     */
    private List<OcrFieldResult> fields;
}