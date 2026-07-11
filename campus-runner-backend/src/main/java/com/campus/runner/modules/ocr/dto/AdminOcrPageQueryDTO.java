package com.campus.runner.modules.ocr.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 后台 OCR 任务分页查询 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/ocr/jobs
 */
@Data
public class AdminOcrPageQueryDTO {

    /**
     * 页码。
     */
    @Min(value = 1, message = "pageNo 不能小于 1")
    private Long pageNo = 1L;

    /**
     * 每页条数。
     */
    @Min(value = 1, message = "pageSize 不能小于 1")
    @Max(value = 100, message = "pageSize 不能超过 100")
    private Long pageSize = 10L;

    /**
     * OCR任务编号。
     */
    private String jobNo;

    /**
     * OCR类型。
     */
    private String ocrType;

    /**
     * 任务状态。
     */
    private String jobStatus;

    /**
     * 业务类型。
     */
    private String businessType;

    /**
     * 业务ID。
     */
    private Long businessId;

    /**
     * 提交人ID。
     */
    private Long submitUserId;

    /**
     * 文件ID。
     */
    private Long fileId;

    /**
     * 创建开始时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 创建结束时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}