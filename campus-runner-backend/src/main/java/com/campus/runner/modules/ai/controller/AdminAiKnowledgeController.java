package com.campus.runner.modules.ai.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.ai.dto.AiKnowledgeChunkPageQueryDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentCreateDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentDeleteDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentOfflineDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentPageQueryDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentPublishDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentReindexDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentUpdateDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeRetrievalTestDTO;
import com.campus.runner.modules.ai.service.AdminAiKnowledgeService;
import com.campus.runner.modules.ai.vo.AiIndexJobVO;
import com.campus.runner.modules.ai.vo.AiKnowledgeChunkVO;
import com.campus.runner.modules.ai.vo.AiKnowledgeDocumentDetailVO;
import com.campus.runner.modules.ai.vo.AiKnowledgeDocumentVO;
import com.campus.runner.modules.ai.vo.AiKnowledgeOperationVO;
import com.campus.runner.modules.ai.vo.AiKnowledgeRetrievalTestVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


/**
 * P12 后台 AI 知识库 Controller。
 *
 * 对应 AdminAiKnowledge 10 个接口：
 *
 * 1. 分页查询知识文档
 * GET /admin-api/v1/ai/knowledge-documents
 *
 * 2. 新增知识文档草稿
 * POST /admin-api/v1/ai/knowledge-documents
 *
 * 3. 查询知识文档详情
 * GET /admin-api/v1/ai/knowledge-documents/{documentId}
 *
 * 4. 修改知识文档并生成新版本
 * PUT /admin-api/v1/ai/knowledge-documents/{documentId}
 *
 * 5. 删除未发布知识文档
 * DELETE /admin-api/v1/ai/knowledge-documents/{documentId}
 *
 * 6. 分页查询知识切片
 * GET /admin-api/v1/ai/knowledge-documents/{documentId}/chunks
 *
 * 7. 下线知识文档
 * POST /admin-api/v1/ai/knowledge-documents/{documentId}/offline
 *
 * 8. 发布知识文档
 * POST /admin-api/v1/ai/knowledge-documents/{documentId}/publish
 *
 * 9. 重新切片并建立向量索引
 * POST /admin-api/v1/ai/knowledge-documents/{documentId}/reindex
 *
 * 10. 测试知识库召回效果
 * POST /admin-api/v1/ai/knowledge/retrieval-test
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/ai")
public class AdminAiKnowledgeController {

    private final AdminAiKnowledgeService adminAiKnowledgeService;

    /**
     * 1. 分页查询知识文档。
     *
     * GET /admin-api/v1/ai/knowledge-documents
     *
     * 常用查询参数：
     * pageNo
     * pageSize
     * documentNo
     * title
     * category
     * sourceType
     * contentType
     * documentStatus
     * sourceFileId
     * sourceOcrJobId
     * beginTime
     * endTime
     */
    @GetMapping("/knowledge-documents")
    public Result<PageResult<AiKnowledgeDocumentVO>> pageDocuments(
            @Valid @ModelAttribute AiKnowledgeDocumentPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_KNOWLEDGE_DOCUMENT_QUERY
        );

        return Result.success(
                adminAiKnowledgeService.pageDocuments(
                        queryDTO
                )
        );
    }

    /**
     * 2. 新增知识文档草稿。
     *
     * POST /admin-api/v1/ai/knowledge-documents
     *
     * 支持三种来源：
     * 1. MANUAL：手动输入 contentText。
     * 2. FILE：从 file_resource 读取文本文件。
     * 3. OCR：从 ocr_job / ocr_field 拼接文本。
     *
     * 写接口要求：
     * 1. requestId 必填。
     * 2. 后端使用幂等。
     */
    @PostMapping("/knowledge-documents")
    public Result<AiKnowledgeDocumentDetailVO> createDocumentDraft(
            @Valid @RequestBody AiKnowledgeDocumentCreateDTO createDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_KNOWLEDGE_DOCUMENT_CREATE
        );

        return Result.success(
                adminAiKnowledgeService.createDocumentDraft(
                        createDTO
                )
        );
    }

    /**
     * 3. 查询知识文档详情。
     *
     * GET /admin-api/v1/ai/knowledge-documents/{documentId}
     */
    @GetMapping("/knowledge-documents/{documentId}")
    public Result<AiKnowledgeDocumentDetailVO> getDocumentDetail(
            @PathVariable Long documentId) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_KNOWLEDGE_DOCUMENT_QUERY
        );

        return Result.success(
                adminAiKnowledgeService.getDocumentDetail(
                        documentId
                )
        );
    }

    /**
     * 4. 修改知识文档并生成新版本。
     *
     * PUT /admin-api/v1/ai/knowledge-documents/{documentId}
     *
     * 注意：
     * 1. 修改不是覆盖旧版本。
     * 2. 后端会新增 ai_knowledge_version。
     * 3. latestVersionId 指向新版本。
     * 4. activeVersionId 仍指向旧线上版本。
     *
     * 写接口要求：
     * 1. requestId 必填。
     * 2. version 必填。
     * 3. 后端使用幂等 + 乐观锁。
     */
    @PutMapping("/knowledge-documents/{documentId}")
    public Result<AiKnowledgeDocumentDetailVO> updateDocumentAndCreateVersion(
            @PathVariable Long documentId,
            @Valid @RequestBody AiKnowledgeDocumentUpdateDTO updateDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_KNOWLEDGE_DOCUMENT_UPDATE
        );

        return Result.success(
                adminAiKnowledgeService.updateDocumentAndCreateVersion(
                        documentId,
                        updateDTO
                )
        );
    }

    /**
     * 5. 删除未发布知识文档。
     *
     * DELETE /admin-api/v1/ai/knowledge-documents/{documentId}
     *
     * 注意：
     * 1. 只允许删除草稿或索引失败且从未发布过的文档。
     * 2. 已发布过的文档不能删除，只能下线。
     *
     * 写接口要求：
     * 1. requestId 必填。
     * 2. version 必填。
     * 3. 后端使用幂等 + 乐观锁。
     */
    @DeleteMapping("/knowledge-documents/{documentId}")
    public Result<AiKnowledgeOperationVO> deleteUnpublishedDocument(
            @PathVariable Long documentId,
            @Valid @RequestBody AiKnowledgeDocumentDeleteDTO deleteDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_KNOWLEDGE_DOCUMENT_DELETE
        );

        return Result.success(
                adminAiKnowledgeService.deleteUnpublishedDocument(
                        documentId,
                        deleteDTO
                )
        );
    }

    /**
     * 6. 分页查询知识切片。
     *
     * GET /admin-api/v1/ai/knowledge-documents/{documentId}/chunks
     *
     * 常用查询参数：
     * pageNo
     * pageSize
     * versionId
     * chunkNo
     * vectorStatus
     * keyword
     */
    @GetMapping("/knowledge-documents/{documentId}/chunks")
    public Result<PageResult<AiKnowledgeChunkVO>> pageChunks(
            @PathVariable Long documentId,
            @Valid @ModelAttribute AiKnowledgeChunkPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_KNOWLEDGE_CHUNK_QUERY
        );

        return Result.success(
                adminAiKnowledgeService.pageChunks(
                        documentId,
                        queryDTO
                )
        );
    }

    /**
     * 7. 下线知识文档。
     *
     * POST /admin-api/v1/ai/knowledge-documents/{documentId}/offline
     *
     * 下线后：
     * 1. documentStatus = OFFLINE。
     * 2. activeVersionId 暂时保留，方便追溯。
     * 3. 召回测试和正式 RAG 会过滤非 PUBLISHED 文档。
     *
     * 写接口要求：
     * 1. requestId 必填。
     * 2. version 必填。
     * 3. 后端使用幂等 + 乐观锁。
     */
    @PostMapping("/knowledge-documents/{documentId}/offline")
    public Result<AiKnowledgeOperationVO> offlineDocument(
            @PathVariable Long documentId,
            @Valid @RequestBody AiKnowledgeDocumentOfflineDTO offlineDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_KNOWLEDGE_DOCUMENT_OFFLINE
        );

        return Result.success(
                adminAiKnowledgeService.offlineDocument(
                        documentId,
                        offlineDTO
                )
        );
    }

    /**
     * 8. 发布知识文档。
     *
     * POST /admin-api/v1/ai/knowledge-documents/{documentId}/publish
     *
     * 发布流程：
     * 1. 创建 ai_index_job。
     * 2. 创建 outbox_event。
     * 3. Outbox 发布 RocketMQ。
     * 4. KnowledgeIndexConsumer 异步切片、Embedding、写 Qdrant。
     * 5. 成功后 activeVersionId 切到目标版本。
     *
     * 写接口要求：
     * 1. requestId 必填。
     * 2. version 必填。
     * 3. 后端使用幂等 + 乐观锁。
     */
    @PostMapping("/knowledge-documents/{documentId}/publish")
    public Result<AiIndexJobVO> publishDocument(
            @PathVariable Long documentId,
            @Valid @RequestBody AiKnowledgeDocumentPublishDTO publishDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_KNOWLEDGE_DOCUMENT_PUBLISH
        );

        return Result.success(
                adminAiKnowledgeService.publishDocument(
                        documentId,
                        publishDTO
                )
        );
    }

    /**
     * 9. 重新切片并建立向量索引。
     *
     * POST /admin-api/v1/ai/knowledge-documents/{documentId}/reindex
     *
     * 使用场景：
     * 1. 切片策略改了。
     * 2. Embedding 模型改了。
     * 3. Qdrant 数据丢了。
     * 4. 索引失败后重新执行。
     *
     * 写接口要求：
     * 1. requestId 必填。
     * 2. version 必填。
     * 3. 后端使用幂等 + 乐观锁。
     */
    @PostMapping("/knowledge-documents/{documentId}/reindex")
    public Result<AiIndexJobVO> reindexDocument(
            @PathVariable Long documentId,
            @Valid @RequestBody AiKnowledgeDocumentReindexDTO reindexDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_KNOWLEDGE_DOCUMENT_REINDEX
        );

        return Result.success(
                adminAiKnowledgeService.reindexDocument(
                        documentId,
                        reindexDTO
                )
        );
    }

    /**
     * 10. 测试知识库召回效果。
     *
     * POST /admin-api/v1/ai/knowledge/retrieval-test
     *
     * 测试流程：
     * 1. 用 Ollama bge-m3 生成查询向量。
     * 2. 去 Qdrant 检索相似 chunk。
     * 3. 回查 MySQL chunk/document。
     * 4. 过滤未发布文档。
     * 5. 写 ai_retrieval_log。
     * 6. 返回召回结果。
     */
    @PostMapping("/knowledge/retrieval-test")
    public Result<AiKnowledgeRetrievalTestVO> retrievalTest(
            @Valid @RequestBody AiKnowledgeRetrievalTestDTO testDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_KNOWLEDGE_RETRIEVAL_TEST
        );

        return Result.success(
                adminAiKnowledgeService.retrievalTest(
                        testDTO
                )
        );
    }
}