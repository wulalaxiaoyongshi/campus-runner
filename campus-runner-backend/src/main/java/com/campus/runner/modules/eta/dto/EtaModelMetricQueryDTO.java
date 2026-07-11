package com.campus.runner.modules.eta.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台查询 ETA 模型指标请求参数。
 *
 * 对应接口：
 * GET /admin-api/v1/eta/model-metrics
 */
@Data
public class EtaModelMetricQueryDTO {

    /**
     * 模型版本。
     *
     * 不传时默认查询当前配置里的 activeModelVersion。
     */
    @Size(max = 64, message = "模型版本长度不能超过64")
    private String modelVersion;

    /**
     * 指标统计开始时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 指标统计结束时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    /**
     * 返回条数。
     */
    @Min(value = 1, message = "limit必须大于等于1")
    @Max(value = 100, message = "limit不能超过100")
    private Long limit = 20L;
}