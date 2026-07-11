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
import java.time.LocalDateTime;

/**
 * P11 AI Prompt 模板实体。
 *
 * 对应表：ai_prompt_template
 */
@Data
@TableName("ai_prompt_template")
public class AiPromptTemplate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 模板编码。
     */
    private String templateCode;

    /**
     * 使用场景：
     * CUSTOMER_SERVICE、RAG_QA、COMPLAINT_ANALYSIS、ORDER_DRAFT、OPS_ASSISTANT。
     */
    private String scene;

    private String templateName;

    /**
     * 系统提示词。
     */
    private String systemPrompt;

    /**
     * 模板版本号。
     */
    private Integer versionNo;

    /**
     * 模板状态：0草稿，1已发布，2已下线。
     */
    private Integer promptStatus;

    /**
     * 模板内容 SHA-256 摘要。
     */
    private String contentHash;

    private String remark;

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