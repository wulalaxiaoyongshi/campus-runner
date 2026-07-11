package com.campus.runner.modules.ocr.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 后台人工复核 OCR 结果 DTO。
 *
 * 对应接口：
 * POST /admin-api/v1/ocr/jobs/{jobId}/manual-review
 */
@Data
public class AdminOcrManualReviewDTO {

    /**
     * 幂等请求ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过 64")
    private String requestId;

    /**
     * 复核决定：APPROVE / REJECT。
     */
    @NotBlank(message = "decision 不能为空")
    @Size(max = 32, message = "decision 长度不能超过 32")
    private String decision;

    /**
     * 人工修正字段。
     */
    @Valid
    private List<OcrManualReviewFieldDTO> correctedFields;

    /**
     * 复核备注。
     */
    @NotBlank(message = "remark 不能为空")
    @Size(max = 1000, message = "remark 长度不能超过 1000")
    private String remark;
}