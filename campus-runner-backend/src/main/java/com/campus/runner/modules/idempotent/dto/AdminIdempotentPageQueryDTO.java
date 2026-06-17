package com.campus.runner.modules.idempotent.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 后台幂等记录分页查询参数。
 */
@Data
public class AdminIdempotentPageQueryDTO {

    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "每页数量不能小于1")
    @Max(value = 100, message = "每页数量不能超过100")
    private Long pageSize = 10L;

    /**
     * 幂等业务类型。
     */
    private Integer bizType;

    /**
     * 业务 ID。
     */
    private Long bizId;

    /**
     * 业务编号。
     */
    @Size(max = 64, message = "业务编号不能超过64位")
    private String bizNo;

    /**
     * 幂等键。
     */
    @Size(max = 128, message = "幂等键不能超过128位")
    private String idempotentKey;

    /**
     * 处理状态：
     * 0 处理中
     * 1 成功
     * 2 失败
     */
    private Integer processStatus;

    /**
     * 是否只查询超时的处理中记录。
     *
     * true：
     * processStatus 必须为空或等于 0。
     */
    private Boolean onlyTimeoutProcessing;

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