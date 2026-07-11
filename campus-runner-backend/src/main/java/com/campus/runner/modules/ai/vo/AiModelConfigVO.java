package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * P11 AI 模型配置 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiModelConfigVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String profileCode;

    private String profileName;

    private String provider;

    private String providerName;

    private String chatModel;

    private String embeddingModel;

    private BigDecimal temperature;

    private Integer maxTokens;

    private Integer timeoutSeconds;

    private Integer dailyQuota;

    private Integer monthlyQuota;

    private Integer enabled;

    private String enabledName;

    /**
     * 这里只返回密钥引用名，不返回真实密钥。
     */
    private String secretRef;

    private String remark;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}