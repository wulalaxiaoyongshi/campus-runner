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
 * P12 AI 知识切片实体。
 *
 * 对应表：ai_knowledge_chunk
 *
 * 说明：
 * 1. RAG 检索的最小单位是 chunk，不是整篇 document。
 * 2. chunk_content 会做 Embedding。
 * 3. vector_point_id 对应 Qdrant 里的向量点 ID。
 */
@Data
@TableName("ai_knowledge_chunk")
public class AiKnowledgeChunk implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private Long documentId;

    private Long versionId;

    /**
     * 切片序号，从 1 开始。
     */
    private Integer chunkNo;

    /**
     * 切片内容 SHA-256。
     */
    private String chunkHash;

    /**
     * 切片内容。
     */
    private String chunkContent;

    /**
     * token 粗略估算数量。
     */
    private Integer tokenCount;

    /**
     * 切片元数据 JSON。
     */
    private String metadataJson;

    private String embeddingModel;

    private String vectorCollection;

    /**
     * 向量数据库 Point ID。
     */
    private String vectorPointId;

    /**
     * 向量状态：
     * 0待索引，1已索引，2索引失败。
     */
    private Integer vectorStatus;

    private LocalDateTime indexedTime;

    private String errorMessage;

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