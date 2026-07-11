package com.campus.runner.modules.eta.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台启动 ETA 回测任务请求。
 *
 * 对应接口：
 * POST /admin-api/v1/eta/backtests
 *
 * 企业级重点：
 * 1. 回测任务可能很耗时，不应该在 HTTP 请求里同步跑完。
 * 2. 第一版可以创建 PENDING 任务。
 * 3. 企业级版用 Outbox + MQ 异步执行。
 */
@Data
public class EtaBacktestStartDTO {

    /**
     * 请求 ID，用于幂等。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64")
    private String requestId;

    /**
     * 回测模型版本。
     */
    @NotBlank(message = "模型版本不能为空")
    @Size(max = 64, message = "模型版本长度不能超过64")
    private String modelVersion;

    /**
     * 回测开始时间。
     */
    @NotNull(message = "回测开始时间不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    /**
     * 回测结束时间。
     */
    @NotNull(message = "回测结束时间不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    /**
     * 样本数量上限。
     *
     * 防止一次回测扫太多历史订单。
     */
    @Min(value = 1, message = "样本数量必须大于0")
    @Max(value = 10000, message = "样本数量不能超过10000")
    private Long sampleLimit = 1000L;
}