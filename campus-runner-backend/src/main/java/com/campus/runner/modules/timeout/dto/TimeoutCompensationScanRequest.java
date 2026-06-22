package com.campus.runner.modules.timeout.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 超时任务补偿扫描请求。
 *
 * 对应接口：
 * POST /admin-api/v1/order-timeout-tasks/compensation-scan
 */
@Data
public class TimeoutCompensationScanRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 扫描开始时间。
     *
     * 为空时，后端默认扫描当前时间向前一段窗口。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 扫描结束时间。
     *
     * 为空时，后端默认当前时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    /**
     * 单次扫描上限。
     */
    @Min(value = 1, message = "扫描数量不能小于1")
    @Max(value = 500, message = "扫描数量不能超过500")
    private Integer limit = 100;

    /**
     * 备注。
     */
    @Size(max = 500, message = "备注长度不能超过500位")
    private String remark;
}