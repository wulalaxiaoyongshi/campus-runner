package com.campus.runner.modules.log.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 管理员操作日志分页响应。
 *
 * 安全说明：
 * 1. 不返回 requestParam；
 * 2. 不返回 responseResult；
 * 3. IP 进行部分脱敏；
 * 4. 错误信息限制长度。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAuditLogPageVO {

    /**
     * 日志 ID。
     */
    private Long logId;

    private Long schoolId;

    private Long campusId;

    private Long adminId;

    private String adminUsername;

    private String moduleName;

    private String operationType;

    private Long bizId;

    private String bizNo;

    private String requestMethod;

    private String requestUri;

    /**
     * 脱敏后的请求 IP。
     */
    private String requestIpMasked;

    private Integer successFlag;

    private String successFlagText;

    /**
     * 经过换行清理和长度限制的错误信息。
     */
    private String errorMessage;

    private String traceId;

    private LocalDateTime operationTime;
}