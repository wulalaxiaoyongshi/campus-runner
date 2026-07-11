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
 * P12 AI 知识文档主表实体。
 *
 * 对应表：ai_knowledge_document
 *
 * 说明：
 * 1. 文档主表保存文档当前状态、当前版本指针、最新版本指针。
 * 2. 文档正文不放这里，正文放 ai_knowledge_version。
 * 3. activeVersionId 指向线上生效版本。
 * 4. latestVersionId 指向最近编辑版本。
 */
@Data
@TableName("ai_knowledge_document")
public class AiKnowledgeDocument implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 知识文档编号。
     */
    private String documentNo;

    /**
     * 文档标题。
     */
    private String title;

    /**
     * 分类，例如：
     * CUSTOMER_SERVICE
     * REFUND_RULE
     * COMPLAINT_RULE
     * RUNNER_RULE
     */
    private String category;

    /**
     * 来源类型：
     * MANUAL / FILE / OCR。
     */
    private String sourceType;

    /**
     * 来源文件ID。
     */
    private Long sourceFileId;

    /**
     * 来源 OCR 任务ID。
     */
    private Long sourceOcrJobId;

    /**
     * 内容类型：
     * PLAIN_TEXT / MARKDOWN / TXT / PDF / WORD / OCR_TEXT。
     */
    private String contentType;

    /**
     * 文档状态：
     * 0草稿，1索引中，2已发布，3已下线，4索引失败。
     */
    private Integer documentStatus;

    /**
     * 当前线上生效版本ID。
     */
    private Long activeVersionId;

    /**
     * 最新版本ID。
     */
    private Long latestVersionId;

    private LocalDateTime publishedTime;

    private LocalDateTime offlineTime;

    /**
     * 当前版本切片数量。
     */
    private Integer chunkCount;

    /**
     * 当前版本 token 估算数量。
     */
    private Integer tokenCount;

    /**
     * 最近一次索引任务ID。
     */
    private Long lastIndexJobId;

    /**
     * 适用范围 JSON。
     */
    private String scopeJson;

    /**
     * 标签 JSON。
     */
    private String tagsJson;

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