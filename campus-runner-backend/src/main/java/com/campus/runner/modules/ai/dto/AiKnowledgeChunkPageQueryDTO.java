package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * P12 分页查询知识切片 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/ai/knowledge-documents/{documentId}/chunks
 */
@Data
public class AiKnowledgeChunkPageQueryDTO {

    @Min(value = 1, message = "pageNo最小为1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize最小为1")
    @Max(value = 100, message = "pageSize最大为100")
    private Long pageSize = 10L;

    /**
     * 指定版本ID。
     *
     * 不传时默认查文档 latestVersionId 对应切片。
     */
    private Long versionId;

    /**
     * 切片序号。
     */
    private Integer chunkNo;

    /**
     * 向量状态：
     * 0待索引，1已索引，2索引失败。
     */
    private Integer vectorStatus;

    /**
     * 内容模糊查询。
     */
    private String keyword;
}