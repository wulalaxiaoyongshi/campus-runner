package com.campus.runner.modules.ai.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.ai.dto.AiKnowledgeChunkPageQueryDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentCreateDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentDeleteDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentOfflineDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentPageQueryDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentPublishDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentReindexDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeDocumentUpdateDTO;
import com.campus.runner.modules.ai.dto.AiKnowledgeRetrievalTestDTO;
import com.campus.runner.modules.ai.vo.AiIndexJobVO;
import com.campus.runner.modules.ai.vo.AiKnowledgeChunkVO;
import com.campus.runner.modules.ai.vo.AiKnowledgeDocumentDetailVO;
import com.campus.runner.modules.ai.vo.AiKnowledgeDocumentVO;
import com.campus.runner.modules.ai.vo.AiKnowledgeOperationVO;
import com.campus.runner.modules.ai.vo.AiKnowledgeRetrievalTestVO;

/**
 * P12 后台 AI 知识库 Service。
 *
 * 覆盖 AdminAiKnowledge 10 个接口：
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
public interface AdminAiKnowledgeService {

    /**
     * 分页查询知识文档。
     */
    PageResult<AiKnowledgeDocumentVO> pageDocuments(
            AiKnowledgeDocumentPageQueryDTO queryDTO
    );

    /**
     * 新增知识文档草稿。
     */
    AiKnowledgeDocumentDetailVO createDocumentDraft(
            AiKnowledgeDocumentCreateDTO createDTO
    );

    /**
     * 查询知识文档详情。
     */
    AiKnowledgeDocumentDetailVO getDocumentDetail(
            Long documentId
    );

    /**
     * 修改知识文档并生成新版本。
     */
    AiKnowledgeDocumentDetailVO updateDocumentAndCreateVersion(
            Long documentId,
            AiKnowledgeDocumentUpdateDTO updateDTO
    );

    /**
     * 删除未发布知识文档。
     */
    AiKnowledgeOperationVO deleteUnpublishedDocument(
            Long documentId,
            AiKnowledgeDocumentDeleteDTO deleteDTO
    );

    /**
     * 分页查询知识切片。
     */
    PageResult<AiKnowledgeChunkVO> pageChunks(
            Long documentId,
            AiKnowledgeChunkPageQueryDTO queryDTO
    );

    /**
     * 发布知识文档。
     *
     * 返回索引任务。
     */
    AiIndexJobVO publishDocument(
            Long documentId,
            AiKnowledgeDocumentPublishDTO publishDTO
    );

    /**
     * 下线知识文档。
     */
    AiKnowledgeOperationVO offlineDocument(
            Long documentId,
            AiKnowledgeDocumentOfflineDTO offlineDTO
    );

    /**
     * 重新切片并建立向量索引。
     *
     * 返回索引任务。
     */
    AiIndexJobVO reindexDocument(
            Long documentId,
            AiKnowledgeDocumentReindexDTO reindexDTO
    );

    /**
     * 测试知识库召回效果。
     */
    AiKnowledgeRetrievalTestVO retrievalTest(
            AiKnowledgeRetrievalTestDTO testDTO
    );
}