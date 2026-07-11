package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台分页查询风险名单 DTO。
 */
@Data
public class RiskBlacklistPageQueryDTO {

    @Min(value = 1, message = "pageNo最小为1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize最小为1")
    @Max(value = 100, message = "pageSize最大为100")
    private Long pageSize = 10L;

    /**
     * 主体类型：1用户，2跑腿员，3设备，4手机号。
     */
    private Integer subjectType;

    private String subjectValue;

    private Long userId;

    private Long runnerId;

    private String deviceFingerprint;

    private String phone;

    /**
     * 名单等级：1提醒，2限制，3封禁。
     */
    private Integer blacklistLevel;

    /**
     * 状态：1生效中，2已过期，3已移除。
     */
    private Integer blacklistStatus;

    private LocalDateTime beginTime;

    private LocalDateTime endTime;
}