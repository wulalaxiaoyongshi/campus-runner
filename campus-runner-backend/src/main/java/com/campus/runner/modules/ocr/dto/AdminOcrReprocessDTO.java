package com.campus.runner.modules.ocr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台重新执行 OCR 任务 DTO。
 *
 * 对应接口：
 * POST /admin-api/v1/ocr/jobs/{jobId}/reprocess
 */
@Data
public class AdminOcrReprocessDTO {

    /**
     * 幂等请求ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过 64")
    private String requestId;

    /**
     * 重新执行原因。
     */
    @Size(max = 500, message = "reason 长度不能超过 500")
    private String reason;
}