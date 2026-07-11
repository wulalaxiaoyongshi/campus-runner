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
 * P12 AI 知识文档版本实体。
 *
 * 对应表：ai_knowledge_version
 *
 * 说明：
 * 1. 每次新增或修改文档，都会生成一个版本。
 * 2. 不直接覆盖旧版本，方便回溯和回滚。
 * 3. 线上真正使用哪个版本，由 ai_knowledge_document.active_version_id 决定。
 */
@Data
@TableName("ai_knowledge_version")
public class AiKnowledgeVersion implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 知识文档ID。
     */
    private Long documentId;

    /**
     * 版本号，从 1 开始递增。
     */
    private Integer versionNo;

    /**
     * 版本状态：
     * 0草稿，1索引中，2已索引，3已发布，4索引失败。
     */
    private Integer versionStatus;

    /**
     * 标题快照。
     */
    private String titleSnapshot;

    /**
     * 文档正文内容。
     */
    private String contentText;

    /**
     * 正文 SHA-256 摘要。
     */
    private String contentHash;

    private Long sourceFileId;

    private Long sourceOcrJobId;

    private Integer chunkCount;

    private Integer tokenCount;

    /**
     * 最近索引任务ID。
     */
    private Long indexJobId;

    private LocalDateTime indexedTime;

    private LocalDateTime publishedTime;

    private String failReason;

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