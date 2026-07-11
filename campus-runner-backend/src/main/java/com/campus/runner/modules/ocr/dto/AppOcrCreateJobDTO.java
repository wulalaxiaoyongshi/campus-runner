package com.campus.runner.modules.ocr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 小程序创建 OCR 识别任务 DTO。
 *
 * 对应接口：
 * POST /app-api/v1/ocr/jobs
 */
@Data
public class AppOcrCreateJobDTO {

    /**
     * 幂等请求ID。
     *
     * 前端每次点击创建 OCR 任务时生成。
     * 同一次请求重试必须使用同一个 requestId。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过 64")
    private String requestId;

    /**
     * OCR 类型：
     * STUDENT_CARD / PICKUP_CODE / EXPRESS_WAYBILL / DELIVERY_PROOF / GENERAL_TEXT。
     */
    @NotBlank(message = "ocrType 不能为空")
    @Size(max = 32, message = "ocrType 长度不能超过 32")
    private String ocrType;

    /**
     * 业务类型：
     * RUNNER_APPLICATION / ORDER_PICKUP / ORDER_DELIVERY / COMPLAINT / OTHER。
     */
    @Size(max = 32, message = "businessType 长度不能超过 32")
    private String businessType;

    /**
     * 业务ID。
     *
     * 例如：
     * 跑腿员申请ID、订单ID、投诉ID。
     * 第一版可以允许为空。
     */
    @Positive(message = "businessId 必须大于 0")
    private Long businessId;

    /**
     * 文件ID，对应 file_resource.id。
     */
    @NotNull(message = "fileId 不能为空")
    @Positive(message = "fileId 必须大于 0")
    private Long fileId;
}