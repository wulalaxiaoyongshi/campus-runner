package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台处理风控案件 DTO。
 */
@Data
public class RiskCaseHandleDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 处理动作：
     * IGNORE 忽略
     * WARN 警告
     * LIMIT 限制
     * BLACKLIST 加入风险名单
     * UNLIMIT 解除限制
     * CLOSE 关闭案件
     */
    @NotBlank(message = "处理动作不能为空")
    @Size(max = 64, message = "处理动作长度不能超过64位")
    private String handleAction;

    @NotBlank(message = "处理结果不能为空")
    @Size(max = 1000, message = "处理结果长度不能超过1000位")
    private String handleResult;

    /**
     * 是否同步加入风险名单。
     *
     * 一般 handleAction = BLACKLIST 时为 true。
     */
    private Boolean addBlacklistFlag;

    /**
     * 加入风险名单等级：1提醒，2限制，3封禁。
     */
    private Integer blacklistLevel;

    /**
     * 风险名单过期时间。
     */
    private LocalDateTime blacklistExpireTime;

    /**
     * 乐观锁版本号。
     */
    @NotNull(message = "version不能为空")
    private Integer version;
}