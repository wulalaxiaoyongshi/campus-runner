package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P11 AI 工具白名单 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiToolDefinitionVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String toolName;

    private String toolDesc;

    private String inputSchemaJson;

    private Integer riskLevel;

    private String riskLevelName;

    private Integer enabled;

    private String enabledName;

    private Integer timeoutSeconds;

    private Integer rateLimitPerMinute;

    private String remark;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}