package com.campus.runner.modules.idempotent.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 管理端幂等记录分页响应。
 *
 * 安全说明：
 * 1. 不返回 requestHash；
 * 2. 不返回 responseBody；
 * 3. 幂等键只返回脱敏后的值。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminIdempotentPageVO {

    private Long recordId;

    /**
     * 脱敏后的幂等键。
     */
    private String idempotentKey;

    private Integer bizType;

    private String bizTypeText;

    private Long bizId;

    private String bizNo;

    private Integer processStatus;

    private String processStatusText;

    /**
     * 是否属于超时处理中记录。
     */
    private Boolean timeoutProcessing;

    private LocalDateTime expireTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}