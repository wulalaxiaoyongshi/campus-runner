package com.campus.runner.modules.ocr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 小程序重试失败 OCR 任务 DTO。
 *
 * 对应接口：
 * POST /app-api/v1/ocr/jobs/{jobId}/retry
 */
@Data
public class AppOcrRetryDTO {

    /**
     * 幂等请求ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过 64")
    private String requestId;
}