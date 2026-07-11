package com.campus.runner.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * P11 AI 模型配置实体。
 *
 * 对应表：ai_model_config
 *
 * 注意：
 * secretRef 只保存密钥引用名，不保存真实 API Key。
 */
@Data
@TableName("ai_model_config")
public class AiModelConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 模型配置编码：
     * customer_service
     * rag_qa
     * complaint_analysis
     * order_draft
     * ops_assistant
     */
    private String profileCode;

    private String profileName;

    /**
     * 模型供应商：
     * OPENAI、DEEPSEEK、QWEN、DOUBAO、LOCAL。
     */
    private String provider;

    /**
     * 聊天模型名称。
     */
    private String chatModel;

    /**
     * Embedding 模型名称。
     */
    private String embeddingModel;

    /**
     * 温度参数。
     */
    private BigDecimal temperature;

    /**
     * 最大输出 token。
     */
    private Integer maxTokens;

    /**
     * 超时时间，单位秒。
     */
    private Integer timeoutSeconds;

    /**
     * 每日额度。
     */
    private Integer dailyQuota;

    /**
     * 每月额度。
     */
    private Integer monthlyQuota;

    /**
     * 是否启用：0否，1是。
     */
    private Integer enabled;

    /**
     * 密钥引用名，不是真实密钥。
     */
    private String secretRef;

    private String remark;

    /**
     * 乐观锁版本号。
     */
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}