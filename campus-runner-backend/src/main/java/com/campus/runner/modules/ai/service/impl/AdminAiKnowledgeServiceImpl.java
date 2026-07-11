package com.campus.runner.modules.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.dto.*;
import com.campus.runner.modules.ai.entity.*;
import com.campus.runner.modules.ai.enums.*;
import com.campus.runner.modules.ai.mapper.*;
import com.campus.runner.modules.ai.mq.AiKnowledgeIndexMessage;
import com.campus.runner.modules.ai.rag.chunk.AiKnowledgeTextChunker;
import com.campus.runner.modules.ai.rag.embedding.EmbeddingProvider;
import com.campus.runner.modules.ai.rag.vector.VectorSearchRequest;
import com.campus.runner.modules.ai.rag.vector.VectorSearchResult;
import com.campus.runner.modules.ai.rag.vector.VectorStoreClient;
import com.campus.runner.modules.ai.service.AdminAiKnowledgeService;
import com.campus.runner.modules.ai.support.AiKnowledgeNoGenerator;
import com.campus.runner.modules.ai.vo.*;
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.ocr.entity.OcrField;
import com.campus.runner.modules.ocr.entity.OcrJob;
import com.campus.runner.modules.ocr.mapper.OcrFieldMapper;
import com.campus.runner.modules.ocr.mapper.OcrJobMapper;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
/**
 * P12 后台 AI 知识库 Service 实现。
 *
 * 本批先实现：
 * 1. 分页查询知识文档；
 * 2. 新增知识文档草稿；
 * 3. 查询知识文档详情；
 * 4. 修改知识文档并生成新版本；
 * 5. 删除未发布知识文档。

 * 1. 分页查询知识切片；
 * 2. 发布知识文档；
 * 3. 下线知识文档；
 * 4. 重新切片并建立向量索引；
 * 5. 测试知识库召回效果。
 */
@Service
@RequiredArgsConstructor
public class AdminAiKnowledgeServiceImpl implements AdminAiKnowledgeService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer FILE_STATUS_NORMAL = 1;

    private static final Integer FILE_STORAGE_LOCAL = 1;

    private static final String OCR_JOB_STATUS_SUCCESS = "SUCCESS";

    private static final String OCR_JOB_STATUS_MANUAL_REVIEW = "MANUAL_REVIEW";

    private static final String CREATE_KEY_PREFIX =
            "AI:KNOWLEDGE:DOCUMENT:CREATE:";

    private static final String UPDATE_KEY_PREFIX =
            "AI:KNOWLEDGE:DOCUMENT:UPDATE:";

    private static final String DELETE_KEY_PREFIX =
            "AI:KNOWLEDGE:DOCUMENT:DELETE:";

    private static final String PUBLISH_KEY_PREFIX =
            "AI:KNOWLEDGE:DOCUMENT:PUBLISH:";

    private static final String OFFLINE_KEY_PREFIX =
            "AI:KNOWLEDGE:DOCUMENT:OFFLINE:";

    private static final String REINDEX_KEY_PREFIX =
            "AI:KNOWLEDGE:DOCUMENT:REINDEX:";

    private static final String RETRIEVAL_TEST_KEY_PREFIX =
            "AI:KNOWLEDGE:RETRIEVAL:TEST:";

    private static final String OUTBOX_EVENT_TYPE_KNOWLEDGE_INDEX =
            "AI_KNOWLEDGE_INDEX_CREATED";

    private static final String OUTBOX_AGGREGATE_TYPE_INDEX_JOB =
            "AI_INDEX_JOB";

    private final AiKnowledgeDocumentMapper aiKnowledgeDocumentMapper;

    private final AiKnowledgeVersionMapper aiKnowledgeVersionMapper;

    private final AiKnowledgeChunkMapper aiKnowledgeChunkMapper;

    private final AiIndexJobMapper aiIndexJobMapper;

    private final AiRetrievalLogMapper aiRetrievalLogMapper;

    private final FileResourceMapper fileResourceMapper;

    private final OcrJobMapper ocrJobMapper;

    private final OcrFieldMapper ocrFieldMapper;

    private final AdminUserMapper adminUserMapper;

    private final IdempotentService idempotentService;

    private final AiKnowledgeTextChunker textChunker;

    private final OutboxEventCreateService outboxEventCreateService;

    private final EmbeddingProvider embeddingProvider;

    private final VectorStoreClient vectorStoreClient;

    private final AiProperties aiProperties;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 分页查询知识文档
    // =========================================================

    @Override
    public PageResult<AiKnowledgeDocumentVO> pageDocuments(
            AiKnowledgeDocumentPageQueryDTO queryDTO) {

        getCurrentEnabledAdmin();

        normalizePageQuery(queryDTO);
        validatePageQuery(queryDTO);

        LambdaQueryWrapper<AiKnowledgeDocument> wrapper =
                new LambdaQueryWrapper<>();

        if (StringUtils.hasText(queryDTO.getDocumentNo())) {
            wrapper.eq(
                    AiKnowledgeDocument::getDocumentNo,
                    queryDTO.getDocumentNo()
            );
        }

        if (StringUtils.hasText(queryDTO.getTitle())) {
            wrapper.like(
                    AiKnowledgeDocument::getTitle,
                    queryDTO.getTitle()
            );
        }

        if (StringUtils.hasText(queryDTO.getCategory())) {
            wrapper.eq(
                    AiKnowledgeDocument::getCategory,
                    queryDTO.getCategory()
            );
        }

        if (StringUtils.hasText(queryDTO.getSourceType())) {
            wrapper.eq(
                    AiKnowledgeDocument::getSourceType,
                    queryDTO.getSourceType()
            );
        }

        if (StringUtils.hasText(queryDTO.getContentType())) {
            wrapper.eq(
                    AiKnowledgeDocument::getContentType,
                    queryDTO.getContentType()
            );
        }

        if (queryDTO.getDocumentStatus() != null) {
            wrapper.eq(
                    AiKnowledgeDocument::getDocumentStatus,
                    queryDTO.getDocumentStatus()
            );
        }

        if (queryDTO.getSourceFileId() != null) {
            wrapper.eq(
                    AiKnowledgeDocument::getSourceFileId,
                    queryDTO.getSourceFileId()
            );
        }

        if (queryDTO.getSourceOcrJobId() != null) {
            wrapper.eq(
                    AiKnowledgeDocument::getSourceOcrJobId,
                    queryDTO.getSourceOcrJobId()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    AiKnowledgeDocument::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    AiKnowledgeDocument::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                AiKnowledgeDocument::getCreateTime
        );
        wrapper.orderByDesc(
                AiKnowledgeDocument::getId
        );

        Page<AiKnowledgeDocument> page =
                aiKnowledgeDocumentMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AiKnowledgeDocumentVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toDocumentVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 2. 新增知识文档草稿
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiKnowledgeDocumentDetailVO createDocumentDraft(
            AiKnowledgeDocumentCreateDTO createDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        normalizeCreateDTO(createDTO);
        validateCreateDTO(createDTO);

        String idempotentKey =
                CREATE_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + createDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "AI_KNOWLEDGE_DOCUMENT_CREATE",
                                "title",
                                createDTO.getTitle(),
                                "category",
                                createDTO.getCategory(),
                                "sourceType",
                                createDTO.getSourceType(),
                                "sourceFileId",
                                defaultString(createDTO.getSourceFileId()),
                                "sourceOcrJobId",
                                defaultString(createDTO.getSourceOcrJobId()),
                                "contentType",
                                createDTO.getContentType(),
                                "contentText",
                                defaultString(createDTO.getContentText()),
                                "scopeJson",
                                defaultString(createDTO.getScopeJson()),
                                "tagsJson",
                                defaultString(createDTO.getTagsJson()),
                                "remark",
                                defaultString(createDTO.getRemark())
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AI_KNOWLEDGE_DOCUMENT_CREATE
                        .getCode(),
                0L,
                createDTO.getTitle(),
                requestHash,
                null,
                currentAdmin.getId(),
                AiKnowledgeDocumentDetailVO.class,
                () -> doCreateDocumentDraft(
                        createDTO,
                        currentAdmin
                )
        );
    }

    private AiKnowledgeDocumentDetailVO doCreateDocumentDraft(
            AiKnowledgeDocumentCreateDTO createDTO,
            AdminUser currentAdmin) {

        String contentText =
                resolveContentText(
                        createDTO.getSourceType(),
                        createDTO.getSourceFileId(),
                        createDTO.getSourceOcrJobId(),
                        createDTO.getContentText()
                );

        validateContentLength(
                contentText
        );

        LocalDateTime now =
                LocalDateTime.now();

        int tokenCount =
                textChunker.estimateTokenCount(
                        contentText
                );

        AiKnowledgeDocument document =
                new AiKnowledgeDocument();

        document.setSchoolId(
                currentAdmin.getSchoolId() == null
                        ? 1L
                        : currentAdmin.getSchoolId()
        );
        document.setCampusId(
                currentAdmin.getCampusId() == null
                        ? 1L
                        : currentAdmin.getCampusId()
        );
        document.setDocumentNo(
                AiKnowledgeNoGenerator.documentNo()
        );
        document.setTitle(
                createDTO.getTitle()
        );
        document.setCategory(
                createDTO.getCategory()
        );
        document.setSourceType(
                createDTO.getSourceType()
        );
        document.setSourceFileId(
                createDTO.getSourceFileId()
        );
        document.setSourceOcrJobId(
                createDTO.getSourceOcrJobId()
        );
        document.setContentType(
                createDTO.getContentType()
        );
        document.setDocumentStatus(
                AiKnowledgeDocumentStatusEnum
                        .DRAFT
                        .getCode()
        );
        document.setActiveVersionId(null);
        document.setLatestVersionId(null);
        document.setPublishedTime(null);
        document.setOfflineTime(null);
        document.setChunkCount(0);
        document.setTokenCount(
                tokenCount
        );
        document.setLastIndexJobId(null);
        document.setScopeJson(
                createDTO.getScopeJson()
        );
        document.setTagsJson(
                createDTO.getTagsJson()
        );
        document.setRemark(
                createDTO.getRemark()
        );
        document.setVersion(0);
        document.setCreateTime(now);
        document.setUpdateTime(now);
        document.setCreateUser(
                currentAdmin.getId()
        );
        document.setUpdateUser(
                currentAdmin.getId()
        );
        document.setDeleted(NOT_DELETED);

        int documentRows =
                aiKnowledgeDocumentMapper.insert(
                        document
                );

        if (documentRows != 1
                || document.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识文档保存失败"
            );
        }

        AiKnowledgeVersion version =
                new AiKnowledgeVersion();

        version.setSchoolId(
                document.getSchoolId()
        );
        version.setCampusId(
                document.getCampusId()
        );
        version.setDocumentId(
                document.getId()
        );
        version.setVersionNo(1);
        version.setVersionStatus(
                AiKnowledgeVersionStatusEnum
                        .DRAFT
                        .getCode()
        );
        version.setTitleSnapshot(
                createDTO.getTitle()
        );
        version.setContentText(
                contentText
        );
        version.setContentHash(
                sha256Hex(
                        contentText
                )
        );
        version.setSourceFileId(
                createDTO.getSourceFileId()
        );
        version.setSourceOcrJobId(
                createDTO.getSourceOcrJobId()
        );
        version.setChunkCount(0);
        version.setTokenCount(
                tokenCount
        );
        version.setIndexJobId(null);
        version.setIndexedTime(null);
        version.setPublishedTime(null);
        version.setFailReason(null);
        version.setCreateTime(now);
        version.setUpdateTime(now);
        version.setCreateUser(
                currentAdmin.getId()
        );
        version.setUpdateUser(
                currentAdmin.getId()
        );
        version.setDeleted(NOT_DELETED);

        int versionRows =
                aiKnowledgeVersionMapper.insert(
                        version
                );

        if (versionRows != 1
                || version.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_VERSION_CREATE_FAILED
            );
        }

        LambdaUpdateWrapper<AiKnowledgeDocument> updateWrapper =
                new LambdaUpdateWrapper<>();

        updateWrapper.eq(
                AiKnowledgeDocument::getId,
                document.getId()
        );
        updateWrapper.eq(
                AiKnowledgeDocument::getDeleted,
                NOT_DELETED
        );
        updateWrapper.set(
                AiKnowledgeDocument::getLatestVersionId,
                version.getId()
        );
        updateWrapper.set(
                AiKnowledgeDocument::getUpdateUser,
                currentAdmin.getId()
        );
        updateWrapper.set(
                AiKnowledgeDocument::getUpdateTime,
                now
        );

        int updateRows =
                aiKnowledgeDocumentMapper.update(
                        null,
                        updateWrapper
                );

        if (updateRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        return buildDocumentDetail(
                document.getId()
        );
    }

    // =========================================================
    // 3. 查询知识文档详情
    // =========================================================

    @Override
    public AiKnowledgeDocumentDetailVO getDocumentDetail(
            Long documentId) {

        getCurrentEnabledAdmin();

        if (documentId == null || documentId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识文档ID不合法"
            );
        }

        return buildDocumentDetail(
                documentId
        );
    }

    // =========================================================
    // 4. 修改知识文档并生成新版本
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiKnowledgeDocumentDetailVO updateDocumentAndCreateVersion(
            Long documentId,
            AiKnowledgeDocumentUpdateDTO updateDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        normalizeUpdateDTO(updateDTO);
        validateUpdateDTO(
                documentId,
                updateDTO
        );

        AiKnowledgeDocument existing =
                aiKnowledgeDocumentMapper.selectById(
                        documentId
                );

        if (existing == null
                || isDeleted(existing.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_NOT_FOUND
            );
        }

        String idempotentKey =
                UPDATE_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + documentId
                        + ":"
                        + updateDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "AI_KNOWLEDGE_DOCUMENT_UPDATE",
                                "documentId",
                                documentId,
                                "title",
                                updateDTO.getTitle(),
                                "category",
                                updateDTO.getCategory(),
                                "sourceType",
                                updateDTO.getSourceType(),
                                "sourceFileId",
                                defaultString(updateDTO.getSourceFileId()),
                                "sourceOcrJobId",
                                defaultString(updateDTO.getSourceOcrJobId()),
                                "contentType",
                                updateDTO.getContentType(),
                                "contentText",
                                defaultString(updateDTO.getContentText()),
                                "scopeJson",
                                defaultString(updateDTO.getScopeJson()),
                                "tagsJson",
                                defaultString(updateDTO.getTagsJson()),
                                "remark",
                                defaultString(updateDTO.getRemark()),
                                "version",
                                updateDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AI_KNOWLEDGE_DOCUMENT_UPDATE
                        .getCode(),
                documentId,
                existing.getDocumentNo(),
                requestHash,
                null,
                currentAdmin.getId(),
                AiKnowledgeDocumentDetailVO.class,
                () -> doUpdateDocumentAndCreateVersion(
                        documentId,
                        updateDTO,
                        currentAdmin
                )
        );
    }

    private AiKnowledgeDocumentDetailVO doUpdateDocumentAndCreateVersion(
            Long documentId,
            AiKnowledgeDocumentUpdateDTO updateDTO,
            AdminUser currentAdmin) {

        AiKnowledgeDocument locked =
                aiKnowledgeDocumentMapper.selectByIdForUpdate(
                        documentId
                );

        if (locked == null
                || isDeleted(locked.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_NOT_FOUND
            );
        }

        if (!updateDTO.getVersion()
                .equals(locked.getVersion())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        if (!AiKnowledgeDocumentStatusEnum.canUpdate(
                locked.getDocumentStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_STATUS_NOT_ALLOWED,
                    "当前知识文档状态不允许修改"
            );
        }

        String contentText =
                resolveContentText(
                        updateDTO.getSourceType(),
                        updateDTO.getSourceFileId(),
                        updateDTO.getSourceOcrJobId(),
                        updateDTO.getContentText()
                );

        validateContentLength(
                contentText
        );

        LocalDateTime now =
                LocalDateTime.now();

        Integer maxVersionNo =
                aiKnowledgeVersionMapper.selectMaxVersionNo(
                        documentId
                );

        int nextVersionNo =
                maxVersionNo == null
                        ? 1
                        : maxVersionNo + 1;

        int tokenCount =
                textChunker.estimateTokenCount(
                        contentText
                );

        AiKnowledgeVersion newVersion =
                new AiKnowledgeVersion();

        newVersion.setSchoolId(
                locked.getSchoolId()
        );
        newVersion.setCampusId(
                locked.getCampusId()
        );
        newVersion.setDocumentId(
                locked.getId()
        );
        newVersion.setVersionNo(
                nextVersionNo
        );
        newVersion.setVersionStatus(
                AiKnowledgeVersionStatusEnum
                        .DRAFT
                        .getCode()
        );
        newVersion.setTitleSnapshot(
                updateDTO.getTitle()
        );
        newVersion.setContentText(
                contentText
        );
        newVersion.setContentHash(
                sha256Hex(
                        contentText
                )
        );
        newVersion.setSourceFileId(
                updateDTO.getSourceFileId()
        );
        newVersion.setSourceOcrJobId(
                updateDTO.getSourceOcrJobId()
        );
        newVersion.setChunkCount(0);
        newVersion.setTokenCount(
                tokenCount
        );
        newVersion.setIndexJobId(null);
        newVersion.setIndexedTime(null);
        newVersion.setPublishedTime(null);
        newVersion.setFailReason(null);
        newVersion.setCreateTime(now);
        newVersion.setUpdateTime(now);
        newVersion.setCreateUser(
                currentAdmin.getId()
        );
        newVersion.setUpdateUser(
                currentAdmin.getId()
        );
        newVersion.setDeleted(NOT_DELETED);

        int versionRows =
                aiKnowledgeVersionMapper.insert(
                        newVersion
                );

        if (versionRows != 1
                || newVersion.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_VERSION_CREATE_FAILED
            );
        }

        Integer nextDocumentStatus =
                resolveStatusAfterUpdate(
                        locked.getDocumentStatus()
                );

        LambdaUpdateWrapper<AiKnowledgeDocument> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                AiKnowledgeDocument::getId,
                locked.getId()
        );
        wrapper.eq(
                AiKnowledgeDocument::getDeleted,
                NOT_DELETED
        );
        wrapper.eq(
                AiKnowledgeDocument::getVersion,
                updateDTO.getVersion()
        );
        wrapper.set(
                AiKnowledgeDocument::getTitle,
                updateDTO.getTitle()
        );
        wrapper.set(
                AiKnowledgeDocument::getCategory,
                updateDTO.getCategory()
        );
        wrapper.set(
                AiKnowledgeDocument::getSourceType,
                updateDTO.getSourceType()
        );
        wrapper.set(
                AiKnowledgeDocument::getSourceFileId,
                updateDTO.getSourceFileId()
        );
        wrapper.set(
                AiKnowledgeDocument::getSourceOcrJobId,
                updateDTO.getSourceOcrJobId()
        );
        wrapper.set(
                AiKnowledgeDocument::getContentType,
                updateDTO.getContentType()
        );
        wrapper.set(
                AiKnowledgeDocument::getDocumentStatus,
                nextDocumentStatus
        );
        wrapper.set(
                AiKnowledgeDocument::getLatestVersionId,
                newVersion.getId()
        );
        wrapper.set(
                AiKnowledgeDocument::getChunkCount,
                0
        );
        wrapper.set(
                AiKnowledgeDocument::getTokenCount,
                tokenCount
        );
        wrapper.set(
                AiKnowledgeDocument::getScopeJson,
                updateDTO.getScopeJson()
        );
        wrapper.set(
                AiKnowledgeDocument::getTagsJson,
                updateDTO.getTagsJson()
        );
        wrapper.set(
                AiKnowledgeDocument::getRemark,
                updateDTO.getRemark()
        );
        wrapper.set(
                AiKnowledgeDocument::getUpdateUser,
                currentAdmin.getId()
        );
        wrapper.set(
                AiKnowledgeDocument::getUpdateTime,
                now
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                aiKnowledgeDocumentMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        return buildDocumentDetail(
                locked.getId()
        );
    }

    /**
     * 已发布文档被修改时，仍保持已发布状态。
     * 因为 activeVersionId 还指向旧线上版本。
     *
     * 其他状态修改后进入草稿状态，等待发布或重新索引。
     */
    private Integer resolveStatusAfterUpdate(Integer oldStatus) {

        if (AiKnowledgeDocumentStatusEnum
                .PUBLISHED
                .getCode()
                .equals(oldStatus)) {
            return AiKnowledgeDocumentStatusEnum
                    .PUBLISHED
                    .getCode();
        }

        return AiKnowledgeDocumentStatusEnum
                .DRAFT
                .getCode();
    }

    // =========================================================
    // 5. 删除未发布知识文档
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiKnowledgeOperationVO deleteUnpublishedDocument(
            Long documentId,
            AiKnowledgeDocumentDeleteDTO deleteDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        normalizeDeleteDTO(deleteDTO);
        validateDeleteDTO(
                documentId,
                deleteDTO
        );

        AiKnowledgeDocument existing =
                aiKnowledgeDocumentMapper.selectById(
                        documentId
                );

        if (existing == null
                || isDeleted(existing.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_NOT_FOUND
            );
        }

        String idempotentKey =
                DELETE_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + documentId
                        + ":"
                        + deleteDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "AI_KNOWLEDGE_DOCUMENT_DELETE",
                                "documentId",
                                documentId,
                                "deleteReason",
                                defaultString(deleteDTO.getDeleteReason()),
                                "version",
                                deleteDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AI_KNOWLEDGE_DOCUMENT_DELETE
                        .getCode(),
                documentId,
                existing.getDocumentNo(),
                requestHash,
                null,
                currentAdmin.getId(),
                AiKnowledgeOperationVO.class,
                () -> doDeleteUnpublishedDocument(
                        documentId,
                        deleteDTO,
                        currentAdmin
                )
        );
    }

    private AiKnowledgeOperationVO doDeleteUnpublishedDocument(
            Long documentId,
            AiKnowledgeDocumentDeleteDTO deleteDTO,
            AdminUser currentAdmin) {

        AiKnowledgeDocument locked =
                aiKnowledgeDocumentMapper.selectByIdForUpdate(
                        documentId
                );

        if (locked == null
                || isDeleted(locked.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_NOT_FOUND
            );
        }

        if (!deleteDTO.getVersion()
                .equals(locked.getVersion())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        if (!AiKnowledgeDocumentStatusEnum.canDelete(
                locked.getDocumentStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_DELETE_NOT_ALLOWED
            );
        }

        if (locked.getActiveVersionId() != null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_DELETE_NOT_ALLOWED,
                    "已发布过的知识文档不能删除，请使用下线操作"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        long deletedValue =
                System.currentTimeMillis();

        LambdaUpdateWrapper<AiKnowledgeDocument> documentWrapper =
                new LambdaUpdateWrapper<>();

        documentWrapper.eq(
                AiKnowledgeDocument::getId,
                locked.getId()
        );
        documentWrapper.eq(
                AiKnowledgeDocument::getDeleted,
                NOT_DELETED
        );
        documentWrapper.eq(
                AiKnowledgeDocument::getVersion,
                deleteDTO.getVersion()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getDeleted,
                deletedValue
        );
        documentWrapper.set(
                AiKnowledgeDocument::getUpdateUser,
                currentAdmin.getId()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getUpdateTime,
                now
        );

        int documentRows =
                aiKnowledgeDocumentMapper.update(
                        null,
                        documentWrapper
                );

        if (documentRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        LambdaUpdateWrapper<AiKnowledgeVersion> versionWrapper =
                new LambdaUpdateWrapper<>();

        versionWrapper.eq(
                AiKnowledgeVersion::getDocumentId,
                locked.getId()
        );
        versionWrapper.eq(
                AiKnowledgeVersion::getDeleted,
                NOT_DELETED
        );
        versionWrapper.set(
                AiKnowledgeVersion::getDeleted,
                deletedValue
        );
        versionWrapper.set(
                AiKnowledgeVersion::getUpdateUser,
                currentAdmin.getId()
        );
        versionWrapper.set(
                AiKnowledgeVersion::getUpdateTime,
                now
        );

        aiKnowledgeVersionMapper.update(
                null,
                versionWrapper
        );

        LambdaUpdateWrapper<AiKnowledgeChunk> chunkWrapper =
                new LambdaUpdateWrapper<>();

        chunkWrapper.eq(
                AiKnowledgeChunk::getDocumentId,
                locked.getId()
        );
        chunkWrapper.eq(
                AiKnowledgeChunk::getDeleted,
                NOT_DELETED
        );
        chunkWrapper.set(
                AiKnowledgeChunk::getDeleted,
                deletedValue
        );
        chunkWrapper.set(
                AiKnowledgeChunk::getUpdateUser,
                currentAdmin.getId()
        );
        chunkWrapper.set(
                AiKnowledgeChunk::getUpdateTime,
                now
        );

        aiKnowledgeChunkMapper.update(
                null,
                chunkWrapper
        );

        LambdaUpdateWrapper<AiIndexJob> jobWrapper =
                new LambdaUpdateWrapper<>();

        jobWrapper.eq(
                AiIndexJob::getDocumentId,
                locked.getId()
        );
        jobWrapper.eq(
                AiIndexJob::getDeleted,
                NOT_DELETED
        );
        jobWrapper.set(
                AiIndexJob::getDeleted,
                deletedValue
        );
        jobWrapper.set(
                AiIndexJob::getUpdateUser,
                currentAdmin.getId()
        );
        jobWrapper.set(
                AiIndexJob::getUpdateTime,
                now
        );

        aiIndexJobMapper.update(
                null,
                jobWrapper
        );

        return AiKnowledgeOperationVO
                .builder()
                .documentId(
                        locked.getId()
                )
                .documentNo(
                        locked.getDocumentNo()
                )
                .versionId(
                        locked.getLatestVersionId()
                )
                .indexJobId(null)
                .indexJobNo(null)
                .status(
                        locked.getDocumentStatus()
                )
                .statusName(
                        AiKnowledgeDocumentStatusEnum.getDesc(
                                locked.getDocumentStatus()
                        )
                )
                .operatorId(
                        currentAdmin.getId()
                )
                .operationTime(now)
                .operationDesc("知识文档已删除")
                .build();
    }

    // =========================================================
    // 下一批实现的方法，先保留占位，保证当前类能编译
    // =========================================================

    @Override
    public PageResult<AiKnowledgeChunkVO> pageChunks(
            Long documentId,
            AiKnowledgeChunkPageQueryDTO queryDTO) {

        getCurrentEnabledAdmin();

        normalizeChunkQuery(queryDTO);
        validateChunkQuery(
                documentId,
                queryDTO
        );

        AiKnowledgeDocument document =
                getKnowledgeDocumentOrThrow(
                        documentId
                );

        Long versionId =
                queryDTO.getVersionId();

        if (versionId == null) {
            versionId =
                    document.getLatestVersionId();
        }

        if (versionId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_VERSION_NOT_FOUND,
                    "当前知识文档暂无版本"
            );
        }

        AiKnowledgeVersion version =
                aiKnowledgeVersionMapper.selectById(
                        versionId
                );

        if (version == null
                || isDeleted(version.getDeleted())
                || !documentId.equals(version.getDocumentId())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_VERSION_NOT_FOUND
            );
        }

        LambdaQueryWrapper<AiKnowledgeChunk> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                AiKnowledgeChunk::getDocumentId,
                documentId
        );
        wrapper.eq(
                AiKnowledgeChunk::getVersionId,
                versionId
        );

        if (queryDTO.getChunkNo() != null) {
            wrapper.eq(
                    AiKnowledgeChunk::getChunkNo,
                    queryDTO.getChunkNo()
            );
        }

        if (queryDTO.getVectorStatus() != null) {
            wrapper.eq(
                    AiKnowledgeChunk::getVectorStatus,
                    queryDTO.getVectorStatus()
            );
        }

        if (StringUtils.hasText(queryDTO.getKeyword())) {
            wrapper.like(
                    AiKnowledgeChunk::getChunkContent,
                    queryDTO.getKeyword()
            );
        }

        wrapper.orderByAsc(
                AiKnowledgeChunk::getChunkNo
        );
        wrapper.orderByAsc(
                AiKnowledgeChunk::getId
        );

        Page<AiKnowledgeChunk> page =
                aiKnowledgeChunkMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AiKnowledgeChunkVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toChunkVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiIndexJobVO publishDocument(
            Long documentId,
            AiKnowledgeDocumentPublishDTO publishDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        normalizePublishDTO(
                publishDTO
        );
        validatePublishDTO(
                documentId,
                publishDTO
        );

        AiKnowledgeDocument existing =
                getKnowledgeDocumentOrThrow(
                        documentId
                );

        String idempotentKey =
                PUBLISH_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + documentId
                        + ":"
                        + publishDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "AI_KNOWLEDGE_DOCUMENT_PUBLISH",
                                "documentId",
                                documentId,
                                "versionId",
                                defaultString(publishDTO.getVersionId()),
                                "forceReindex",
                                defaultString(publishDTO.getForceReindex()),
                                "publishRemark",
                                defaultString(publishDTO.getPublishRemark()),
                                "version",
                                publishDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AI_KNOWLEDGE_DOCUMENT_PUBLISH
                        .getCode(),
                documentId,
                existing.getDocumentNo(),
                requestHash,
                null,
                currentAdmin.getId(),
                AiIndexJobVO.class,
                () -> doPublishDocument(
                        documentId,
                        publishDTO,
                        currentAdmin
                )
        );
    }

    private AiIndexJobVO doPublishDocument(
            Long documentId,
            AiKnowledgeDocumentPublishDTO publishDTO,
            AdminUser currentAdmin) {

        AiKnowledgeDocument locked =
                aiKnowledgeDocumentMapper.selectByIdForUpdate(
                        documentId
                );

        if (locked == null
                || isDeleted(locked.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_NOT_FOUND
            );
        }

        if (!publishDTO.getVersion()
                .equals(locked.getVersion())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        if (!AiKnowledgeDocumentStatusEnum.canPublish(
                locked.getDocumentStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_PUBLISH_NOT_ALLOWED
            );
        }

        Long targetVersionId =
                publishDTO.getVersionId() == null
                        ? locked.getLatestVersionId()
                        : publishDTO.getVersionId();

        AiKnowledgeVersion targetVersion =
                getVersionOrThrow(
                        locked.getId(),
                        targetVersionId
                );

        AiIndexJob job =
                createIndexJobAndOutbox(
                        locked,
                        targetVersion,
                        AiIndexJobTypeEnum.PUBLISH.getCode(),
                        publishDTO.getRequestId(),
                        currentAdmin
                );

        Integer nextDocumentStatus =
                resolveStatusAfterIndexSubmit(
                        locked,
                        AiIndexJobTypeEnum.PUBLISH.getCode()
                );

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<AiKnowledgeDocument> documentWrapper =
                new LambdaUpdateWrapper<>();

        documentWrapper.eq(
                AiKnowledgeDocument::getId,
                locked.getId()
        );
        documentWrapper.eq(
                AiKnowledgeDocument::getDeleted,
                NOT_DELETED
        );
        documentWrapper.eq(
                AiKnowledgeDocument::getVersion,
                publishDTO.getVersion()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getDocumentStatus,
                nextDocumentStatus
        );
        documentWrapper.set(
                AiKnowledgeDocument::getLastIndexJobId,
                job.getId()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getUpdateUser,
                currentAdmin.getId()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getUpdateTime,
                now
        );
        documentWrapper.setSql(
                "version = version + 1"
        );

        int documentRows =
                aiKnowledgeDocumentMapper.update(
                        null,
                        documentWrapper
                );

        if (documentRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        LambdaUpdateWrapper<AiKnowledgeVersion> versionWrapper =
                new LambdaUpdateWrapper<>();

        versionWrapper.eq(
                AiKnowledgeVersion::getId,
                targetVersion.getId()
        );
        versionWrapper.eq(
                AiKnowledgeVersion::getDeleted,
                NOT_DELETED
        );
        versionWrapper.set(
                AiKnowledgeVersion::getVersionStatus,
                AiKnowledgeVersionStatusEnum
                        .INDEXING
                        .getCode()
        );
        versionWrapper.set(
                AiKnowledgeVersion::getIndexJobId,
                job.getId()
        );
        versionWrapper.set(
                AiKnowledgeVersion::getFailReason,
                null
        );
        versionWrapper.set(
                AiKnowledgeVersion::getUpdateUser,
                currentAdmin.getId()
        );
        versionWrapper.set(
                AiKnowledgeVersion::getUpdateTime,
                now
        );

        aiKnowledgeVersionMapper.update(
                null,
                versionWrapper
        );

        return toIndexJobVO(
                aiIndexJobMapper.selectById(
                        job.getId()
                )
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiKnowledgeOperationVO offlineDocument(
            Long documentId,
            AiKnowledgeDocumentOfflineDTO offlineDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        normalizeOfflineDTO(
                offlineDTO
        );
        validateOfflineDTO(
                documentId,
                offlineDTO
        );

        AiKnowledgeDocument existing =
                getKnowledgeDocumentOrThrow(
                        documentId
                );

        String idempotentKey =
                OFFLINE_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + documentId
                        + ":"
                        + offlineDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "AI_KNOWLEDGE_DOCUMENT_OFFLINE",
                                "documentId",
                                documentId,
                                "offlineReason",
                                defaultString(offlineDTO.getOfflineReason()),
                                "version",
                                offlineDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AI_KNOWLEDGE_DOCUMENT_OFFLINE
                        .getCode(),
                documentId,
                existing.getDocumentNo(),
                requestHash,
                null,
                currentAdmin.getId(),
                AiKnowledgeOperationVO.class,
                () -> doOfflineDocument(
                        documentId,
                        offlineDTO,
                        currentAdmin
                )
        );
    }

    private AiKnowledgeOperationVO doOfflineDocument(
            Long documentId,
            AiKnowledgeDocumentOfflineDTO offlineDTO,
            AdminUser currentAdmin) {

        AiKnowledgeDocument locked =
                aiKnowledgeDocumentMapper.selectByIdForUpdate(
                        documentId
                );

        if (locked == null
                || isDeleted(locked.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_NOT_FOUND
            );
        }

        if (!offlineDTO.getVersion()
                .equals(locked.getVersion())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        if (!AiKnowledgeDocumentStatusEnum.canOffline(
                locked.getDocumentStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_OFFLINE_NOT_ALLOWED
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<AiKnowledgeDocument> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                AiKnowledgeDocument::getId,
                locked.getId()
        );
        wrapper.eq(
                AiKnowledgeDocument::getDeleted,
                NOT_DELETED
        );
        wrapper.eq(
                AiKnowledgeDocument::getVersion,
                offlineDTO.getVersion()
        );
        wrapper.set(
                AiKnowledgeDocument::getDocumentStatus,
                AiKnowledgeDocumentStatusEnum
                        .OFFLINE
                        .getCode()
        );
        wrapper.set(
                AiKnowledgeDocument::getOfflineTime,
                now
        );
        wrapper.set(
                AiKnowledgeDocument::getUpdateUser,
                currentAdmin.getId()
        );
        wrapper.set(
                AiKnowledgeDocument::getUpdateTime,
                now
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                aiKnowledgeDocumentMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        return AiKnowledgeOperationVO
                .builder()
                .documentId(
                        locked.getId()
                )
                .documentNo(
                        locked.getDocumentNo()
                )
                .versionId(
                        locked.getActiveVersionId()
                )
                .indexJobId(null)
                .indexJobNo(null)
                .status(
                        AiKnowledgeDocumentStatusEnum
                                .OFFLINE
                                .getCode()
                )
                .statusName(
                        AiKnowledgeDocumentStatusEnum
                                .OFFLINE
                                .getDesc()
                )
                .operatorId(
                        currentAdmin.getId()
                )
                .operationTime(now)
                .operationDesc("知识文档已下线")
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiIndexJobVO reindexDocument(
            Long documentId,
            AiKnowledgeDocumentReindexDTO reindexDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        normalizeReindexDTO(
                reindexDTO
        );
        validateReindexDTO(
                documentId,
                reindexDTO
        );

        AiKnowledgeDocument existing =
                getKnowledgeDocumentOrThrow(
                        documentId
                );

        String idempotentKey =
                REINDEX_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + documentId
                        + ":"
                        + reindexDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "AI_KNOWLEDGE_DOCUMENT_REINDEX",
                                "documentId",
                                documentId,
                                "versionId",
                                defaultString(reindexDTO.getVersionId()),
                                "cleanOldChunks",
                                defaultString(reindexDTO.getCleanOldChunks()),
                                "reindexReason",
                                defaultString(reindexDTO.getReindexReason()),
                                "version",
                                reindexDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AI_KNOWLEDGE_DOCUMENT_REINDEX
                        .getCode(),
                documentId,
                existing.getDocumentNo(),
                requestHash,
                null,
                currentAdmin.getId(),
                AiIndexJobVO.class,
                () -> doReindexDocument(
                        documentId,
                        reindexDTO,
                        currentAdmin
                )
        );
    }

    private AiIndexJobVO doReindexDocument(
            Long documentId,
            AiKnowledgeDocumentReindexDTO reindexDTO,
            AdminUser currentAdmin) {

        AiKnowledgeDocument locked =
                aiKnowledgeDocumentMapper.selectByIdForUpdate(
                        documentId
                );

        if (locked == null
                || isDeleted(locked.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_NOT_FOUND
            );
        }

        if (!reindexDTO.getVersion()
                .equals(locked.getVersion())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        if (!AiKnowledgeDocumentStatusEnum.canReindex(
                locked.getDocumentStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_STATUS_NOT_ALLOWED,
                    "当前知识文档状态不允许重新索引"
            );
        }

        Long targetVersionId =
                reindexDTO.getVersionId() == null
                        ? locked.getLatestVersionId()
                        : reindexDTO.getVersionId();

        AiKnowledgeVersion targetVersion =
                getVersionOrThrow(
                        locked.getId(),
                        targetVersionId
                );

        AiIndexJob job =
                createIndexJobAndOutbox(
                        locked,
                        targetVersion,
                        AiIndexJobTypeEnum.REINDEX.getCode(),
                        reindexDTO.getRequestId(),
                        currentAdmin
                );

        Integer nextDocumentStatus =
                resolveStatusAfterIndexSubmit(
                        locked,
                        AiIndexJobTypeEnum.REINDEX.getCode()
                );

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<AiKnowledgeDocument> documentWrapper =
                new LambdaUpdateWrapper<>();

        documentWrapper.eq(
                AiKnowledgeDocument::getId,
                locked.getId()
        );
        documentWrapper.eq(
                AiKnowledgeDocument::getDeleted,
                NOT_DELETED
        );
        documentWrapper.eq(
                AiKnowledgeDocument::getVersion,
                reindexDTO.getVersion()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getDocumentStatus,
                nextDocumentStatus
        );
        documentWrapper.set(
                AiKnowledgeDocument::getLastIndexJobId,
                job.getId()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getUpdateUser,
                currentAdmin.getId()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getUpdateTime,
                now
        );
        documentWrapper.setSql(
                "version = version + 1"
        );

        int documentRows =
                aiKnowledgeDocumentMapper.update(
                        null,
                        documentWrapper
                );

        if (documentRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED
            );
        }

        LambdaUpdateWrapper<AiKnowledgeVersion> versionWrapper =
                new LambdaUpdateWrapper<>();

        versionWrapper.eq(
                AiKnowledgeVersion::getId,
                targetVersion.getId()
        );
        versionWrapper.eq(
                AiKnowledgeVersion::getDeleted,
                NOT_DELETED
        );
        versionWrapper.set(
                AiKnowledgeVersion::getVersionStatus,
                AiKnowledgeVersionStatusEnum
                        .INDEXING
                        .getCode()
        );
        versionWrapper.set(
                AiKnowledgeVersion::getIndexJobId,
                job.getId()
        );
        versionWrapper.set(
                AiKnowledgeVersion::getFailReason,
                null
        );
        versionWrapper.set(
                AiKnowledgeVersion::getUpdateUser,
                currentAdmin.getId()
        );
        versionWrapper.set(
                AiKnowledgeVersion::getUpdateTime,
                now
        );

        aiKnowledgeVersionMapper.update(
                null,
                versionWrapper
        );

        return toIndexJobVO(
                aiIndexJobMapper.selectById(
                        job.getId()
                )
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiKnowledgeRetrievalTestVO retrievalTest(
            AiKnowledgeRetrievalTestDTO testDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        normalizeRetrievalTestDTO(
                testDTO
        );
        validateRetrievalTestDTO(
                testDTO
        );

        String idempotentKey =
                RETRIEVAL_TEST_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + testDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "AI_KNOWLEDGE_RETRIEVAL_TEST",
                                "scene",
                                defaultString(testDTO.getScene()),
                                "queryText",
                                testDTO.getQueryText(),
                                "topK",
                                testDTO.getTopK(),
                                "minScore",
                                defaultString(testDTO.getMinScore()),
                                "filtersJson",
                                defaultString(testDTO.getFiltersJson())
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AI_KNOWLEDGE_RETRIEVAL_TEST
                        .getCode(),
                0L,
                "AI_KNOWLEDGE_RETRIEVAL_TEST",
                requestHash,
                null,
                currentAdmin.getId(),
                AiKnowledgeRetrievalTestVO.class,
                () -> doRetrievalTest(
                        testDTO,
                        currentAdmin
                )
        );
    }

    private AiKnowledgeRetrievalTestVO doRetrievalTest(
            AiKnowledgeRetrievalTestDTO testDTO,
            AdminUser currentAdmin) {

        long startMillis =
                System.currentTimeMillis();

        String retrievalNo =
                AiKnowledgeNoGenerator.retrievalNo();

        String traceId =
                UUID.randomUUID()
                        .toString();

        try {
            List<Float> queryVector =
                    embeddingProvider.embed(
                            testDTO.getQueryText()
                    );

            List<VectorSearchResult> searchResults =
                    vectorStoreClient.search(
                            VectorSearchRequest
                                    .builder()
                                    .collection(
                                            resolveVectorCollection()
                                    )
                                    .queryVector(
                                            queryVector
                                    )
                                    .topK(
                                            testDTO.getTopK()
                                    )
                                    .minScore(
                                            testDTO.getMinScore()
                                    )
                                    .filterJson(
                                            testDTO.getFiltersJson()
                                    )
                                    .build()
                    );

            List<AiKnowledgeRetrievalTestVO.HitItem> hits =
                    buildRetrievalHits(
                            searchResults
                    );

            long durationMs =
                    System.currentTimeMillis()
                            - startMillis;

            String resultJson =
                    objectMapper.writeValueAsString(
                            hits
                    );

            AiRetrievalLog log =
                    new AiRetrievalLog();

            log.setSchoolId(
                    currentAdmin.getSchoolId() == null
                            ? 1L
                            : currentAdmin.getSchoolId()
            );
            log.setCampusId(
                    currentAdmin.getCampusId() == null
                            ? 1L
                            : currentAdmin.getCampusId()
            );
            log.setRetrievalNo(
                    retrievalNo
            );
            log.setRequestId(
                    testDTO.getRequestId()
            );
            log.setAdminId(
                    currentAdmin.getId()
            );
            log.setScene(
                    testDTO.getScene()
            );
            log.setQueryTextMasked(
                    maskQueryText(
                            testDTO.getQueryText()
                    )
            );
            log.setQueryHash(
                    sha256Hex(
                            testDTO.getQueryText()
                    )
            );
            log.setTopK(
                    testDTO.getTopK()
            );
            log.setMinScore(
                    testDTO.getMinScore()
            );
            log.setFiltersJson(
                    testDTO.getFiltersJson()
            );
            log.setHitCount(
                    hits.size()
            );
            log.setResultJson(
                    resultJson
            );
            log.setSuccess(1);
            log.setDurationMs(
                    durationMs
            );
            log.setErrorMessage(null);
            log.setTraceId(
                    traceId
            );
            log.setCreateTime(
                    LocalDateTime.now()
            );
            log.setUpdateTime(
                    LocalDateTime.now()
            );
            log.setCreateUser(
                    currentAdmin.getId()
            );
            log.setUpdateUser(
                    currentAdmin.getId()
            );
            log.setDeleted(NOT_DELETED);

            aiRetrievalLogMapper.insert(
                    log
            );

            return AiKnowledgeRetrievalTestVO
                    .builder()
                    .retrievalNo(
                            retrievalNo
                    )
                    .requestId(
                            testDTO.getRequestId()
                    )
                    .scene(
                            testDTO.getScene()
                    )
                    .queryTextMasked(
                            log.getQueryTextMasked()
                    )
                    .topK(
                            testDTO.getTopK()
                    )
                    .minScore(
                            testDTO.getMinScore()
                    )
                    .filtersJson(
                            testDTO.getFiltersJson()
                    )
                    .hitCount(
                            hits.size()
                    )
                    .durationMs(
                            durationMs
                    )
                    .traceId(
                            traceId
                    )
                    .hits(
                            hits
                    )
                    .createTime(
                            log.getCreateTime()
                    )
                    .build();

        } catch (BusinessException exception) {
            saveFailedRetrievalLogQuietly(
                    retrievalNo,
                    testDTO,
                    currentAdmin,
                    traceId,
                    System.currentTimeMillis() - startMillis,
                    exception.getMessage()
            );
            throw exception;
        } catch (Exception exception) {
            saveFailedRetrievalLogQuietly(
                    retrievalNo,
                    testDTO,
                    currentAdmin,
                    traceId,
                    System.currentTimeMillis() - startMillis,
                    exception.getMessage()
            );
            throw new BusinessException(
                    ErrorCodeEnum.AI_RETRIEVAL_FAILED,
                    "知识库召回测试失败：" + exception.getMessage()
            );
        }
    }
    // =========================================================
    // 索引任务与 Outbox
    // =========================================================

    private AiIndexJob createIndexJobAndOutbox(
            AiKnowledgeDocument document,
            AiKnowledgeVersion version,
            String jobType,
            String requestId,
            AdminUser currentAdmin) {

        LocalDateTime now =
                LocalDateTime.now();

        AiIndexJob job =
                new AiIndexJob();

        job.setSchoolId(
                document.getSchoolId()
        );
        job.setCampusId(
                document.getCampusId()
        );
        job.setJobNo(
                AiKnowledgeNoGenerator.indexJobNo()
        );
        job.setRequestId(
                requestId
        );
        job.setDocumentId(
                document.getId()
        );
        job.setVersionId(
                version.getId()
        );
        job.setJobType(
                jobType
        );
        job.setJobStatus(
                AiIndexJobStatusEnum
                        .PENDING
                        .getCode()
        );
        job.setEmbeddingModel(
                embeddingProvider.model()
        );
        job.setVectorCollection(
                resolveVectorCollection()
        );
        job.setChunkStrategyJson(
                buildChunkStrategyJson()
        );
        job.setTotalChunks(0);
        job.setSuccessChunks(0);
        job.setFailedChunks(0);
        job.setRetryCount(0);
        job.setMaxRetryCount(
                resolveIndexJobMaxRetryCount()
        );
        job.setNextRetryTime(null);
        job.setStartTime(null);
        job.setFinishTime(null);
        job.setErrorCode(null);
        job.setErrorMessage(null);
        job.setVersion(0);
        job.setCreateTime(now);
        job.setUpdateTime(now);
        job.setCreateUser(
                currentAdmin.getId()
        );
        job.setUpdateUser(
                currentAdmin.getId()
        );
        job.setDeleted(NOT_DELETED);

        int jobRows =
                aiIndexJobMapper.insert(
                        job
                );

        if (jobRows != 1
                || job.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_JOB_CREATE_FAILED
            );
        }

        AiKnowledgeIndexMessage message =
                AiKnowledgeIndexMessage
                        .builder()
                        .jobId(
                                job.getId()
                        )
                        .jobNo(
                                job.getJobNo()
                        )
                        .documentId(
                                document.getId()
                        )
                        .versionId(
                                version.getId()
                        )
                        .jobType(
                                jobType
                        )
                        .requestId(
                                requestId
                        )
                        .operatorId(
                                currentAdmin.getId()
                        )
                        .build();

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(
                document.getSchoolId()
        );
        command.setCampusId(
                document.getCampusId()
        );
        command.setEventKey(
                AiKnowledgeNoGenerator.outboxEventKey(
                        OUTBOX_AGGREGATE_TYPE_INDEX_JOB,
                        job.getId()
                )
        );
        command.setEventType(
                OUTBOX_EVENT_TYPE_KNOWLEDGE_INDEX
        );
        command.setAggregateType(
                OUTBOX_AGGREGATE_TYPE_INDEX_JOB
        );
        command.setAggregateId(
                job.getId()
        );
        command.setAggregateNo(
                job.getJobNo()
        );
        command.setMqTopic(
                aiProperties
                        .getMq()
                        .getKnowledgeIndexTopic()
        );
        command.setMqTag(
                aiProperties
                        .getMq()
                        .getKnowledgeIndexTag()
        );
        command.setMqKeys(
                job.getJobNo()
        );
        command.setPayload(
                message
        );
        command.setScheduledTime(
                now
        );
        command.setMaxRetryCount(
                aiProperties
                        .getMq()
                        .getMaxPublishRetryCount()
        );
        command.setOperatorId(
                currentAdmin.getId()
        );

        OutboxEvent outboxEvent =
                outboxEventCreateService.createOrGetEvent(
                        command
                );

        if (outboxEvent == null
                || outboxEvent.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.OUTBOX_EVENT_PUBLISH_FAILED,
                    "知识库索引Outbox事件创建失败"
            );
        }

        return job;
    }

    private String buildChunkStrategyJson() {

        try {
            Map<String, Object> map =
                    new LinkedHashMap<>();

            map.put(
                    "chunkSize",
                    aiProperties
                            .getKnowledge()
                            .getChunkSize()
            );
            map.put(
                    "chunkOverlap",
                    aiProperties
                            .getKnowledge()
                            .getChunkOverlap()
            );
            map.put(
                    "maxChunkSize",
                    aiProperties
                            .getKnowledge()
                            .getMaxChunkSize()
            );
            map.put(
                    "embeddingProvider",
                    embeddingProvider.providerName()
            );
            map.put(
                    "embeddingModel",
                    embeddingProvider.model()
            );
            map.put(
                    "embeddingDimension",
                    embeddingProvider.dimension()
            );
            map.put(
                    "vectorStoreProvider",
                    vectorStoreClient.providerName()
            );
            map.put(
                    "vectorCollection",
                    resolveVectorCollection()
            );

            return objectMapper.writeValueAsString(
                    map
            );

        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "切片策略JSON生成失败"
            );
        }
    }

    private Integer resolveStatusAfterIndexSubmit(
            AiKnowledgeDocument document,
            String jobType) {

        if (document == null) {
            return AiKnowledgeDocumentStatusEnum
                    .INDEXING
                    .getCode();
        }

        if (AiIndexJobTypeEnum
                .PUBLISH
                .getCode()
                .equals(jobType)) {

            if (AiKnowledgeDocumentStatusEnum
                    .PUBLISHED
                    .getCode()
                    .equals(document.getDocumentStatus())
                    && document.getActiveVersionId() != null) {
                return AiKnowledgeDocumentStatusEnum
                        .PUBLISHED
                        .getCode();
            }

            return AiKnowledgeDocumentStatusEnum
                    .INDEXING
                    .getCode();
        }

        if (AiIndexJobTypeEnum
                .REINDEX
                .getCode()
                .equals(jobType)) {

            if (AiKnowledgeDocumentStatusEnum
                    .PUBLISHED
                    .getCode()
                    .equals(document.getDocumentStatus())) {
                return AiKnowledgeDocumentStatusEnum
                        .PUBLISHED
                        .getCode();
            }

            if (AiKnowledgeDocumentStatusEnum
                    .OFFLINE
                    .getCode()
                    .equals(document.getDocumentStatus())) {
                return AiKnowledgeDocumentStatusEnum
                        .OFFLINE
                        .getCode();
            }

            return AiKnowledgeDocumentStatusEnum
                    .INDEXING
                    .getCode();
        }

        return AiKnowledgeDocumentStatusEnum
                .INDEXING
                .getCode();
    }

    private String resolveVectorCollection() {

        String collection =
                aiProperties
                        .getKnowledge()
                        .getQdrant()
                        .getCollection();

        if (StringUtils.hasText(collection)) {
            return collection.trim();
        }

        collection =
                aiProperties
                        .getKnowledge()
                        .getDefaultVectorCollection();

        if (StringUtils.hasText(collection)) {
            return collection.trim();
        }

        return "campus_runner_knowledge";
    }

    private Integer resolveIndexJobMaxRetryCount() {

        Integer value =
                aiProperties
                        .getKnowledge()
                        .getIndexJobMaxRetryCount();

        if (value == null || value <= 0) {
            return 3;
        }

        return value;
    }

    // =========================================================
    // 召回测试辅助方法
    // =========================================================

    private List<AiKnowledgeRetrievalTestVO.HitItem> buildRetrievalHits(
            List<VectorSearchResult> searchResults) {

        if (CollectionUtils.isEmpty(searchResults)) {
            return List.of();
        }

        List<AiKnowledgeRetrievalTestVO.HitItem> hits =
                new ArrayList<>();

        for (VectorSearchResult result : searchResults) {
            if (result == null) {
                continue;
            }

            AiKnowledgeChunk chunk =
                    findChunkByVectorResult(
                            result
                    );

            if (chunk == null
                    || isDeleted(chunk.getDeleted())) {
                continue;
            }

            AiKnowledgeDocument document =
                    aiKnowledgeDocumentMapper.selectById(
                            chunk.getDocumentId()
                    );

            if (document == null
                    || isDeleted(document.getDeleted())) {
                continue;
            }

            /*
             * 召回测试默认只展示已发布文档。
             * 已下线文档虽然 Qdrant 中可能还有向量，但不参与命中展示。
             */
            if (!AiKnowledgeDocumentStatusEnum
                    .PUBLISHED
                    .getCode()
                    .equals(document.getDocumentStatus())) {
                continue;
            }

            AiKnowledgeRetrievalTestVO.HitItem hit =
                    AiKnowledgeRetrievalTestVO
                            .HitItem
                            .builder()
                            .chunkId(
                                    chunk.getId()
                            )
                            .documentId(
                                    document.getId()
                            )
                            .documentNo(
                                    document.getDocumentNo()
                            )
                            .documentTitle(
                                    document.getTitle()
                            )
                            .versionId(
                                    chunk.getVersionId()
                            )
                            .chunkNo(
                                    chunk.getChunkNo()
                            )
                            .chunkContent(
                                    chunk.getChunkContent()
                            )
                            .score(
                                    result.getScore() == null
                                            ? BigDecimal.ZERO
                                            : result.getScore()
                            )
                            .metadataJson(
                                    chunk.getMetadataJson()
                            )
                            .vectorPointId(
                                    chunk.getVectorPointId()
                            )
                            .build();

            hits.add(
                    hit
            );
        }

        return hits;
    }

    private AiKnowledgeChunk findChunkByVectorResult(
            VectorSearchResult result) {

        if (result == null) {
            return null;
        }

        Long chunkId =
                readLongFromPayload(
                        result.getPayload(),
                        "chunkId"
                );

        if (chunkId != null) {
            AiKnowledgeChunk chunk =
                    aiKnowledgeChunkMapper.selectById(
                            chunkId
                    );

            if (chunk != null
                    && !isDeleted(chunk.getDeleted())) {
                return chunk;
            }
        }

        if (StringUtils.hasText(result.getPointId())) {
            return aiKnowledgeChunkMapper.selectByVectorPointId(
                    result.getPointId()
            );
        }

        return null;
    }

    private Long readLongFromPayload(
            Map<String, Object> payload,
            String key) {

        if (payload == null
                || !payload.containsKey(key)) {
            return null;
        }

        Object value =
                payload.get(key);

        if (value == null) {
            return null;
        }

        if (value instanceof Number number) {
            return number.longValue();
        }

        try {
            return Long.valueOf(
                    value.toString()
            );
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String maskQueryText(
            String queryText) {

        if (!StringUtils.hasText(queryText)) {
            return "";
        }

        String trimmed =
                queryText.trim();

        if (trimmed.length() <= 200) {
            return trimmed;
        }

        return trimmed.substring(0, 200)
                + "...";
    }

    private void saveFailedRetrievalLogQuietly(
            String retrievalNo,
            AiKnowledgeRetrievalTestDTO testDTO,
            AdminUser currentAdmin,
            String traceId,
            Long durationMs,
            String errorMessage) {

        try {
            AiRetrievalLog log =
                    new AiRetrievalLog();

            log.setSchoolId(
                    currentAdmin.getSchoolId() == null
                            ? 1L
                            : currentAdmin.getSchoolId()
            );
            log.setCampusId(
                    currentAdmin.getCampusId() == null
                            ? 1L
                            : currentAdmin.getCampusId()
            );
            log.setRetrievalNo(
                    retrievalNo
            );
            log.setRequestId(
                    testDTO.getRequestId()
            );
            log.setAdminId(
                    currentAdmin.getId()
            );
            log.setScene(
                    testDTO.getScene()
            );
            log.setQueryTextMasked(
                    maskQueryText(
                            testDTO.getQueryText()
                    )
            );
            log.setQueryHash(
                    sha256Hex(
                            testDTO.getQueryText()
                    )
            );
            log.setTopK(
                    testDTO.getTopK()
            );
            log.setMinScore(
                    testDTO.getMinScore()
            );
            log.setFiltersJson(
                    testDTO.getFiltersJson()
            );
            log.setHitCount(0);
            log.setResultJson(null);
            log.setSuccess(0);
            log.setDurationMs(
                    durationMs
            );
            log.setErrorMessage(
                    errorMessage == null
                            ? "知识库召回失败"
                            : errorMessage
            );
            log.setTraceId(
                    traceId
            );
            log.setCreateTime(
                    LocalDateTime.now()
            );
            log.setUpdateTime(
                    LocalDateTime.now()
            );
            log.setCreateUser(
                    currentAdmin.getId()
            );
            log.setUpdateUser(
                    currentAdmin.getId()
            );
            log.setDeleted(NOT_DELETED);

            aiRetrievalLogMapper.insert(
                    log
            );
        } catch (Exception ignored) {
            /*
             * 召回失败日志保存失败时，不覆盖真正的业务异常。
             */
        }
    }
    // =========================================================
    // 文档与版本通用查询
    // =========================================================

    private AiKnowledgeDocument getKnowledgeDocumentOrThrow(
            Long documentId) {

        if (documentId == null || documentId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识文档ID不合法"
            );
        }

        AiKnowledgeDocument document =
                aiKnowledgeDocumentMapper.selectById(
                        documentId
                );

        if (document == null
                || isDeleted(document.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_NOT_FOUND
            );
        }

        return document;
    }

    private AiKnowledgeVersion getVersionOrThrow(
            Long documentId,
            Long versionId) {

        if (versionId == null || versionId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_VERSION_NOT_FOUND,
                    "知识文档版本ID不能为空"
            );
        }

        AiKnowledgeVersion version =
                aiKnowledgeVersionMapper.selectById(
                        versionId
                );

        if (version == null
                || isDeleted(version.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_VERSION_NOT_FOUND
            );
        }

        if (!documentId.equals(
                version.getDocumentId())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_VERSION_INVALID,
                    "版本不属于当前知识文档"
            );
        }

        return version;
    }

    // =========================================================
    // 第六批 DTO 标准化与校验
    // =========================================================

    private void normalizeChunkQuery(
            AiKnowledgeChunkPageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        Integer maxPageSize =
                aiProperties
                        .getRule()
                        .getMaxPageSize();

        if (maxPageSize == null || maxPageSize <= 0) {
            maxPageSize = 100;
        }

        if (queryDTO.getPageSize() > maxPageSize) {
            queryDTO.setPageSize(
                    Long.valueOf(
                            maxPageSize
                    )
            );
        }

        queryDTO.setKeyword(
                trimToNull(
                        queryDTO.getKeyword()
                )
        );
    }

    private void validateChunkQuery(
            Long documentId,
            AiKnowledgeChunkPageQueryDTO queryDTO) {

        if (documentId == null || documentId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_CHUNK_QUERY_INVALID,
                    "知识文档ID不合法"
            );
        }

        if (queryDTO.getChunkNo() != null
                && queryDTO.getChunkNo() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_CHUNK_QUERY_INVALID,
                    "chunkNo不合法"
            );
        }

        if (queryDTO.getVectorStatus() != null
                && !AiKnowledgeVectorStatusEnum.isValid(
                queryDTO.getVectorStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_CHUNK_QUERY_INVALID,
                    "向量状态不合法"
            );
        }
    }

    private void normalizePublishDTO(
            AiKnowledgeDocumentPublishDTO dto) {

        dto.setRequestId(
                trimToNull(
                        dto.getRequestId()
                )
        );
        dto.setPublishRemark(
                trimToNull(
                        dto.getPublishRemark()
                )
        );

        if (dto.getForceReindex() == null) {
            dto.setForceReindex(0);
        }
    }

    private void validatePublishDTO(
            Long documentId,
            AiKnowledgeDocumentPublishDTO dto) {

        if (documentId == null || documentId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识文档ID不合法"
            );
        }

        validateRequestId(
                dto.getRequestId()
        );

        if (dto.getForceReindex() != null
                && dto.getForceReindex() != 0
                && dto.getForceReindex() != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "forceReindex只能是0或1"
            );
        }

        if (dto.getVersion() == null
                || dto.getVersion() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "version不合法"
            );
        }
    }

    private void normalizeOfflineDTO(
            AiKnowledgeDocumentOfflineDTO dto) {

        dto.setRequestId(
                trimToNull(
                        dto.getRequestId()
                )
        );
        dto.setOfflineReason(
                trimToNull(
                        dto.getOfflineReason()
                )
        );
    }

    private void validateOfflineDTO(
            Long documentId,
            AiKnowledgeDocumentOfflineDTO dto) {

        if (documentId == null || documentId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识文档ID不合法"
            );
        }

        validateRequestId(
                dto.getRequestId()
        );

        if (dto.getVersion() == null
                || dto.getVersion() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "version不合法"
            );
        }
    }

    private void normalizeReindexDTO(
            AiKnowledgeDocumentReindexDTO dto) {

        dto.setRequestId(
                trimToNull(
                        dto.getRequestId()
                )
        );
        dto.setReindexReason(
                trimToNull(
                        dto.getReindexReason()
                )
        );

        if (dto.getCleanOldChunks() == null) {
            dto.setCleanOldChunks(1);
        }
    }

    private void validateReindexDTO(
            Long documentId,
            AiKnowledgeDocumentReindexDTO dto) {

        if (documentId == null || documentId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识文档ID不合法"
            );
        }

        validateRequestId(
                dto.getRequestId()
        );

        if (dto.getCleanOldChunks() != null
                && dto.getCleanOldChunks() != 0
                && dto.getCleanOldChunks() != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "cleanOldChunks只能是0或1"
            );
        }

        if (dto.getVersion() == null
                || dto.getVersion() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "version不合法"
            );
        }
    }

    private void normalizeRetrievalTestDTO(
            AiKnowledgeRetrievalTestDTO dto) {

        dto.setRequestId(
                trimToNull(
                        dto.getRequestId()
                )
        );
        dto.setScene(
                normalizeCode(
                        dto.getScene()
                )
        );
        dto.setQueryText(
                trimToNull(
                        dto.getQueryText()
                )
        );
        dto.setFiltersJson(
                trimToNull(
                        dto.getFiltersJson()
                )
        );

        if (dto.getTopK() == null || dto.getTopK() <= 0) {
            dto.setTopK(
                    resolveDefaultRetrievalTopK()
            );
        }

        Integer maxTopK =
                aiProperties
                        .getKnowledge()
                        .getMaxRetrievalTopK();

        if (maxTopK == null || maxTopK <= 0) {
            maxTopK = 20;
        }

        if (dto.getTopK() > maxTopK) {
            dto.setTopK(
                    maxTopK
            );
        }

        if (dto.getMinScore() == null) {
            dto.setMinScore(
                    aiProperties
                            .getKnowledge()
                            .getDefaultMinScore()
            );
        }
    }

    private void validateRetrievalTestDTO(
            AiKnowledgeRetrievalTestDTO dto) {

        validateRequestId(
                dto.getRequestId()
        );

        if (!StringUtils.hasText(dto.getQueryText())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_RETRIEVAL_QUERY_INVALID,
                    "查询内容不能为空"
            );
        }

        if (dto.getQueryText().length() > 1000) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_RETRIEVAL_QUERY_INVALID,
                    "查询内容长度不能超过1000位"
            );
        }

        if (dto.getTopK() == null || dto.getTopK() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_RETRIEVAL_QUERY_INVALID,
                    "topK不合法"
            );
        }

        if (dto.getMinScore() != null
                && (dto.getMinScore().compareTo(BigDecimal.ZERO) < 0
                || dto.getMinScore().compareTo(BigDecimal.ONE) > 0)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_RETRIEVAL_QUERY_INVALID,
                    "minScore必须在0到1之间"
            );
        }

        validateJsonIfPresent(
                dto.getFiltersJson(),
                "filtersJson必须是合法JSON"
        );
    }

    private Integer resolveDefaultRetrievalTopK() {

        Integer value =
                aiProperties
                        .getKnowledge()
                        .getDefaultRetrievalTopK();

        if (value == null || value <= 0) {
            return 5;
        }

        return value;
    }
    // =========================================================
    // 详情构建
    // =========================================================

    private AiKnowledgeDocumentDetailVO buildDocumentDetail(
            Long documentId) {

        AiKnowledgeDocument document =
                aiKnowledgeDocumentMapper.selectById(
                        documentId
                );

        if (document == null
                || isDeleted(document.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_NOT_FOUND
            );
        }

        AiKnowledgeVersion activeVersion =
                null;

        if (document.getActiveVersionId() != null) {
            activeVersion =
                    aiKnowledgeVersionMapper.selectById(
                            document.getActiveVersionId()
                    );
        }

        AiKnowledgeVersion latestVersion =
                null;

        if (document.getLatestVersionId() != null) {
            latestVersion =
                    aiKnowledgeVersionMapper.selectById(
                            document.getLatestVersionId()
                    );
        }

        AiIndexJob lastJob =
                null;

        if (document.getLastIndexJobId() != null) {
            lastJob =
                    aiIndexJobMapper.selectById(
                            document.getLastIndexJobId()
                    );
        }

        return AiKnowledgeDocumentDetailVO
                .builder()
                .id(document.getId())
                .schoolId(document.getSchoolId())
                .campusId(document.getCampusId())
                .documentNo(document.getDocumentNo())
                .title(document.getTitle())
                .category(document.getCategory())
                .sourceType(document.getSourceType())
                .sourceTypeName(
                        AiKnowledgeSourceTypeEnum.getDesc(
                                document.getSourceType()
                        )
                )
                .sourceFileId(document.getSourceFileId())
                .sourceFileName(
                        getFileName(
                                document.getSourceFileId()
                        )
                )
                .sourceOcrJobId(document.getSourceOcrJobId())
                .contentType(document.getContentType())
                .contentTypeName(
                        AiKnowledgeContentTypeEnum.getDesc(
                                document.getContentType()
                        )
                )
                .documentStatus(document.getDocumentStatus())
                .documentStatusName(
                        AiKnowledgeDocumentStatusEnum.getDesc(
                                document.getDocumentStatus()
                        )
                )
                .activeVersionId(document.getActiveVersionId())
                .activeVersion(
                        toVersionVO(
                                activeVersion
                        )
                )
                .latestVersionId(document.getLatestVersionId())
                .latestVersion(
                        toVersionVO(
                                latestVersion
                        )
                )
                .chunkCount(document.getChunkCount())
                .tokenCount(document.getTokenCount())
                .lastIndexJobId(document.getLastIndexJobId())
                .lastIndexJob(
                        toIndexJobVO(
                                lastJob
                        )
                )
                .scopeJson(document.getScopeJson())
                .tagsJson(document.getTagsJson())
                .remark(document.getRemark())
                .version(document.getVersion())
                .publishedTime(document.getPublishedTime())
                .offlineTime(document.getOfflineTime())
                .createTime(document.getCreateTime())
                .updateTime(document.getUpdateTime())
                .build();
    }

    // =========================================================
    // 内容来源解析
    // =========================================================

    private String resolveContentText(
            String sourceType,
            Long sourceFileId,
            Long sourceOcrJobId,
            String requestContentText) {

        if (AiKnowledgeSourceTypeEnum
                .MANUAL
                .getCode()
                .equals(sourceType)) {
            return requireContentText(
                    requestContentText
            );
        }

        if (AiKnowledgeSourceTypeEnum
                .FILE
                .getCode()
                .equals(sourceType)) {

            if (sourceFileId == null || sourceFileId <= 0) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_FILE_INVALID,
                        "文件来源必须传sourceFileId"
                );
            }

            validateKnowledgeFile(
                    sourceFileId
            );

            if (StringUtils.hasText(requestContentText)) {
                return requestContentText.trim();
            }

            return readTextFromFile(
                    sourceFileId
            );
        }

        if (AiKnowledgeSourceTypeEnum
                .OCR
                .getCode()
                .equals(sourceType)) {

            if (sourceOcrJobId == null || sourceOcrJobId <= 0) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                        "OCR来源必须传sourceOcrJobId"
                );
            }

            validateOcrJob(
                    sourceOcrJobId
            );

            if (StringUtils.hasText(requestContentText)) {
                return requestContentText.trim();
            }

            return readTextFromOcrFields(
                    sourceOcrJobId
            );
        }

        throw new BusinessException(
                ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                "知识文档来源类型不支持"
        );
    }

    private String requireContentText(
            String contentText) {

        if (!StringUtils.hasText(contentText)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONTENT_EMPTY
            );
        }

        return contentText.trim();
    }

    private void validateKnowledgeFile(
            Long fileId) {

        FileResource file =
                fileResourceMapper.selectById(
                        fileId
                );

        if (file == null
                || isDeleted(file.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_FILE_INVALID,
                    "来源文件不存在"
            );
        }

        if (!FILE_STATUS_NORMAL.equals(
                file.getFileStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_FILE_INVALID,
                    "来源文件已被禁用"
            );
        }
    }

    private String readTextFromFile(
            Long fileId) {

        FileResource file =
                fileResourceMapper.selectById(
                        fileId
                );

        if (file == null
                || isDeleted(file.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_FILE_INVALID,
                    "来源文件不存在"
            );
        }

        if (!FILE_STATUS_NORMAL.equals(
                file.getFileStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_FILE_INVALID,
                    "来源文件已被禁用"
            );
        }

        if (!FILE_STORAGE_LOCAL.equals(
                file.getStorageType())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_FILE_INVALID,
                    "第一版知识库文件导入仅支持本地存储文件"
            );
        }

        String fileExt =
                file.getFileExt() == null
                        ? ""
                        : file.getFileExt()
                        .toLowerCase(Locale.ROOT);

        if (!List.of(
                "txt",
                "md",
                "markdown",
                "csv",
                "json"
        ).contains(fileExt)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_FILE_INVALID,
                    "第一版知识库文件导入仅支持txt、md、markdown、csv、json"
            );
        }

        if (!StringUtils.hasText(
                file.getFilePath())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_FILE_INVALID,
                    "来源文件路径为空"
            );
        }

        try {
            return Files.readString(
                    Path.of(
                            file.getFilePath()
                    ),
                    StandardCharsets.UTF_8
            ).trim();
        } catch (IOException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_FILE_INVALID,
                    "读取来源文件失败"
            );
        }
    }

    private void validateOcrJob(
            Long ocrJobId) {

        OcrJob job =
                ocrJobMapper.selectById(
                        ocrJobId
                );

        if (job == null
                || isDeleted(job.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_NOT_FOUND
            );
        }

        if (!OCR_JOB_STATUS_SUCCESS.equals(job.getJobStatus())
                && !OCR_JOB_STATUS_MANUAL_REVIEW.equals(
                job.getJobStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_STATUS_NOT_ALLOWED,
                    "只有识别成功或待人工复核的OCR任务可导入知识库"
            );
        }
    }

    private String readTextFromOcrFields(
            Long ocrJobId) {

        LambdaQueryWrapper<OcrField> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OcrField::getJobId,
                ocrJobId
        );
        wrapper.orderByAsc(
                OcrField::getSortNo
        );
        wrapper.orderByAsc(
                OcrField::getId
        );

        List<OcrField> fields =
                ocrFieldMapper.selectList(
                        wrapper
                );

        if (CollectionUtils.isEmpty(fields)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONTENT_EMPTY,
                    "OCR字段结果为空"
            );
        }

        StringBuilder builder =
                new StringBuilder();

        for (OcrField field : fields) {
            if (field == null) {
                continue;
            }

            String value =
                    StringUtils.hasText(
                            field.getCorrectedValue()
                    )
                            ? field.getCorrectedValue()
                            : field.getRawValue();

            if (!StringUtils.hasText(value)) {
                continue;
            }

            if (StringUtils.hasText(
                    field.getFieldLabel())) {
                builder.append(
                        field.getFieldLabel()
                ).append("：");
            } else if (StringUtils.hasText(
                    field.getFieldName())) {
                builder.append(
                        field.getFieldName()
                ).append("：");
            }

            builder.append(
                    value.trim()
            ).append("\n");
        }

        String text =
                builder.toString()
                        .trim();

        if (!StringUtils.hasText(text)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONTENT_EMPTY,
                    "OCR可导入文本为空"
            );
        }

        return text;
    }

    private void validateContentLength(
            String contentText) {

        if (!StringUtils.hasText(contentText)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONTENT_EMPTY
            );
        }

        Integer maxLength =
                aiProperties
                        .getKnowledge()
                        .getMaxDocumentContentLength();

        if (maxLength == null || maxLength <= 0) {
            maxLength = 200000;
        }

        if (contentText.length() > maxLength) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识文档正文长度不能超过 " + maxLength
            );
        }
    }

    // =========================================================
    // DTO 标准化与校验
    // =========================================================

    private void normalizePageQuery(
            AiKnowledgeDocumentPageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        Integer maxPageSize =
                aiProperties.getRule()
                        .getMaxPageSize();

        if (maxPageSize == null || maxPageSize <= 0) {
            maxPageSize = 100;
        }

        if (queryDTO.getPageSize() > maxPageSize) {
            queryDTO.setPageSize(
                    Long.valueOf(
                            maxPageSize
                    )
            );
        }

        queryDTO.setDocumentNo(
                trimToNull(
                        queryDTO.getDocumentNo()
                )
        );
        queryDTO.setTitle(
                trimToNull(
                        queryDTO.getTitle()
                )
        );
        queryDTO.setCategory(
                normalizeCode(
                        queryDTO.getCategory()
                )
        );
        queryDTO.setSourceType(
                normalizeCode(
                        queryDTO.getSourceType()
                )
        );
        queryDTO.setContentType(
                normalizeCode(
                        queryDTO.getContentType()
                )
        );
    }

    private void validatePageQuery(
            AiKnowledgeDocumentPageQueryDTO queryDTO) {

        if (StringUtils.hasText(queryDTO.getSourceType())
                && !AiKnowledgeSourceTypeEnum.isValid(
                queryDTO.getSourceType())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "来源类型不合法"
            );
        }

        if (StringUtils.hasText(queryDTO.getContentType())
                && !AiKnowledgeContentTypeEnum.isValid(
                queryDTO.getContentType())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "内容类型不合法"
            );
        }

        if (queryDTO.getDocumentStatus() != null
                && !AiKnowledgeDocumentStatusEnum.isValid(
                queryDTO.getDocumentStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "文档状态不合法"
            );
        }

        if (queryDTO.getBeginTime() != null
                && queryDTO.getEndTime() != null
                && queryDTO.getBeginTime()
                .isAfter(queryDTO.getEndTime())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "开始时间不能晚于结束时间"
            );
        }
    }

    private void normalizeCreateDTO(
            AiKnowledgeDocumentCreateDTO dto) {

        dto.setRequestId(
                trimToNull(
                        dto.getRequestId()
                )
        );
        dto.setTitle(
                trimToNull(
                        dto.getTitle()
                )
        );
        dto.setCategory(
                normalizeCode(
                        dto.getCategory()
                )
        );
        dto.setSourceType(
                normalizeCode(
                        dto.getSourceType()
                )
        );
        dto.setContentType(
                normalizeCode(
                        dto.getContentType()
                )
        );
        dto.setContentText(
                trimToNull(
                        dto.getContentText()
                )
        );
        dto.setScopeJson(
                trimToNull(
                        dto.getScopeJson()
                )
        );
        dto.setTagsJson(
                trimToNull(
                        dto.getTagsJson()
                )
        );
        dto.setRemark(
                trimToNull(
                        dto.getRemark()
                )
        );
    }

    private void validateCreateDTO(
            AiKnowledgeDocumentCreateDTO dto) {

        validateRequestId(
                dto.getRequestId()
        );

        validateBaseDocumentFields(
                dto.getTitle(),
                dto.getCategory(),
                dto.getSourceType(),
                dto.getSourceFileId(),
                dto.getSourceOcrJobId(),
                dto.getContentType(),
                dto.getScopeJson(),
                dto.getTagsJson()
        );
    }

    private void normalizeUpdateDTO(
            AiKnowledgeDocumentUpdateDTO dto) {

        dto.setRequestId(
                trimToNull(
                        dto.getRequestId()
                )
        );
        dto.setTitle(
                trimToNull(
                        dto.getTitle()
                )
        );
        dto.setCategory(
                normalizeCode(
                        dto.getCategory()
                )
        );
        dto.setSourceType(
                normalizeCode(
                        dto.getSourceType()
                )
        );
        dto.setContentType(
                normalizeCode(
                        dto.getContentType()
                )
        );
        dto.setContentText(
                trimToNull(
                        dto.getContentText()
                )
        );
        dto.setScopeJson(
                trimToNull(
                        dto.getScopeJson()
                )
        );
        dto.setTagsJson(
                trimToNull(
                        dto.getTagsJson()
                )
        );
        dto.setRemark(
                trimToNull(
                        dto.getRemark()
                )
        );
    }

    private void validateUpdateDTO(
            Long documentId,
            AiKnowledgeDocumentUpdateDTO dto) {

        if (documentId == null || documentId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识文档ID不合法"
            );
        }

        validateRequestId(
                dto.getRequestId()
        );

        validateBaseDocumentFields(
                dto.getTitle(),
                dto.getCategory(),
                dto.getSourceType(),
                dto.getSourceFileId(),
                dto.getSourceOcrJobId(),
                dto.getContentType(),
                dto.getScopeJson(),
                dto.getTagsJson()
        );

        if (dto.getVersion() == null
                || dto.getVersion() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "version不合法"
            );
        }
    }

    private void normalizeDeleteDTO(
            AiKnowledgeDocumentDeleteDTO dto) {

        dto.setRequestId(
                trimToNull(
                        dto.getRequestId()
                )
        );
        dto.setDeleteReason(
                trimToNull(
                        dto.getDeleteReason()
                )
        );
    }

    private void validateDeleteDTO(
            Long documentId,
            AiKnowledgeDocumentDeleteDTO dto) {

        if (documentId == null || documentId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识文档ID不合法"
            );
        }

        validateRequestId(
                dto.getRequestId()
        );

        if (dto.getVersion() == null
                || dto.getVersion() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "version不合法"
            );
        }
    }

    private void validateBaseDocumentFields(
            String title,
            String category,
            String sourceType,
            Long sourceFileId,
            Long sourceOcrJobId,
            String contentType,
            String scopeJson,
            String tagsJson) {

        if (!StringUtils.hasText(title)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "标题不能为空"
            );
        }

        if (title.length() > 200) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "标题长度不能超过200位"
            );
        }

        if (!StringUtils.hasText(category)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识分类不能为空"
            );
        }

        if (category.length() > 64) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识分类长度不能超过64位"
            );
        }

        if (!AiKnowledgeSourceTypeEnum.isValid(
                sourceType)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "来源类型不合法"
            );
        }

        if (!AiKnowledgeContentTypeEnum.isValid(
                contentType)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "内容类型不合法"
            );
        }

        if (AiKnowledgeSourceTypeEnum
                .FILE
                .getCode()
                .equals(sourceType)
                && (sourceFileId == null || sourceFileId <= 0)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_FILE_INVALID,
                    "文件来源必须传sourceFileId"
            );
        }

        if (AiKnowledgeSourceTypeEnum
                .OCR
                .getCode()
                .equals(sourceType)
                && (sourceOcrJobId == null || sourceOcrJobId <= 0)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "OCR来源必须传sourceOcrJobId"
            );
        }

        validateJsonIfPresent(
                scopeJson,
                "scopeJson必须是合法JSON"
        );

        validateJsonIfPresent(
                tagsJson,
                "tagsJson必须是合法JSON"
        );
    }

    private void validateRequestId(
            String requestId) {

        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        if (requestId.length() > 64) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度不能超过64位"
            );
        }
    }

    private void validateJsonIfPresent(
            String json,
            String message) {

        if (!StringUtils.hasText(json)) {
            return;
        }

        try {
            objectMapper.readTree(
                    json
            );
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    message
            );
        }
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private AiKnowledgeDocumentVO toDocumentVO(
            AiKnowledgeDocument item) {

        if (item == null) {
            return null;
        }

        AiKnowledgeVersion latestVersion =
                null;

        if (item.getLatestVersionId() != null) {
            latestVersion =
                    aiKnowledgeVersionMapper.selectById(
                            item.getLatestVersionId()
                    );
        }

        AiIndexJob latestJob =
                null;

        if (item.getLastIndexJobId() != null) {
            latestJob =
                    aiIndexJobMapper.selectById(
                            item.getLastIndexJobId()
                    );
        }

        return AiKnowledgeDocumentVO
                .builder()
                .id(item.getId())
                .schoolId(item.getSchoolId())
                .campusId(item.getCampusId())
                .documentNo(item.getDocumentNo())
                .title(item.getTitle())
                .category(item.getCategory())
                .sourceType(item.getSourceType())
                .sourceTypeName(
                        AiKnowledgeSourceTypeEnum.getDesc(
                                item.getSourceType()
                        )
                )
                .sourceFileId(item.getSourceFileId())
                .sourceFileName(
                        getFileName(
                                item.getSourceFileId()
                        )
                )
                .sourceOcrJobId(item.getSourceOcrJobId())
                .contentType(item.getContentType())
                .contentTypeName(
                        AiKnowledgeContentTypeEnum.getDesc(
                                item.getContentType()
                        )
                )
                .documentStatus(item.getDocumentStatus())
                .documentStatusName(
                        AiKnowledgeDocumentStatusEnum.getDesc(
                                item.getDocumentStatus()
                        )
                )
                .activeVersionId(item.getActiveVersionId())
                .latestVersionId(item.getLatestVersionId())
                .latestVersionNo(
                        latestVersion == null
                                ? null
                                : latestVersion.getVersionNo()
                )
                .chunkCount(item.getChunkCount())
                .tokenCount(item.getTokenCount())
                .lastIndexJobId(item.getLastIndexJobId())
                .lastIndexJobStatusName(
                        latestJob == null
                                ? null
                                : AiIndexJobStatusEnum.getDesc(
                                latestJob.getJobStatus()
                        )
                )
                .publishedTime(item.getPublishedTime())
                .offlineTime(item.getOfflineTime())
                .tagsJson(item.getTagsJson())
                .remark(item.getRemark())
                .version(item.getVersion())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    private AiKnowledgeVersionVO toVersionVO(
            AiKnowledgeVersion item) {

        if (item == null
                || isDeleted(item.getDeleted())) {
            return null;
        }

        return AiKnowledgeVersionVO
                .builder()
                .id(item.getId())
                .documentId(item.getDocumentId())
                .versionNo(item.getVersionNo())
                .versionStatus(item.getVersionStatus())
                .versionStatusName(
                        AiKnowledgeVersionStatusEnum.getDesc(
                                item.getVersionStatus()
                        )
                )
                .titleSnapshot(item.getTitleSnapshot())
                .contentText(item.getContentText())
                .contentHash(item.getContentHash())
                .sourceFileId(item.getSourceFileId())
                .sourceOcrJobId(item.getSourceOcrJobId())
                .chunkCount(item.getChunkCount())
                .tokenCount(item.getTokenCount())
                .indexJobId(item.getIndexJobId())
                .indexedTime(item.getIndexedTime())
                .publishedTime(item.getPublishedTime())
                .failReason(item.getFailReason())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    private AiIndexJobVO toIndexJobVO(
            AiIndexJob item) {

        if (item == null
                || isDeleted(item.getDeleted())) {
            return null;
        }

        return AiIndexJobVO
                .builder()
                .id(item.getId())
                .jobNo(item.getJobNo())
                .documentId(item.getDocumentId())
                .versionId(item.getVersionId())
                .jobType(item.getJobType())
                .jobTypeName(
                        AiIndexJobTypeEnum.getDesc(
                                item.getJobType()
                        )
                )
                .jobStatus(item.getJobStatus())
                .jobStatusName(
                        AiIndexJobStatusEnum.getDesc(
                                item.getJobStatus()
                        )
                )
                .embeddingModel(item.getEmbeddingModel())
                .vectorCollection(item.getVectorCollection())
                .chunkStrategyJson(item.getChunkStrategyJson())
                .totalChunks(item.getTotalChunks())
                .successChunks(item.getSuccessChunks())
                .failedChunks(item.getFailedChunks())
                .retryCount(item.getRetryCount())
                .maxRetryCount(item.getMaxRetryCount())
                .nextRetryTime(item.getNextRetryTime())
                .startTime(item.getStartTime())
                .finishTime(item.getFinishTime())
                .errorCode(item.getErrorCode())
                .errorMessage(item.getErrorMessage())
                .version(item.getVersion())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    @SuppressWarnings("unused")
    private AiKnowledgeChunkVO toChunkVO(
            AiKnowledgeChunk item) {

        if (item == null
                || isDeleted(item.getDeleted())) {
            return null;
        }

        return AiKnowledgeChunkVO
                .builder()
                .id(item.getId())
                .documentId(item.getDocumentId())
                .versionId(item.getVersionId())
                .chunkNo(item.getChunkNo())
                .chunkHash(item.getChunkHash())
                .chunkContent(item.getChunkContent())
                .tokenCount(item.getTokenCount())
                .metadataJson(item.getMetadataJson())
                .embeddingModel(item.getEmbeddingModel())
                .vectorCollection(item.getVectorCollection())
                .vectorPointId(item.getVectorPointId())
                .vectorStatus(item.getVectorStatus())
                .vectorStatusName(
                        AiKnowledgeVectorStatusEnum.getDesc(
                                item.getVectorStatus()
                        )
                )
                .indexedTime(item.getIndexedTime())
                .errorMessage(item.getErrorMessage())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    private String getFileName(
            Long fileId) {

        if (fileId == null || fileId <= 0) {
            return null;
        }

        FileResource file =
                fileResourceMapper.selectById(
                        fileId
                );

        if (file == null
                || isDeleted(file.getDeleted())) {
            return null;
        }

        return file.getOriginalName();
    }

    // =========================================================
    // 当前管理员
    // =========================================================

    private AdminUser getCurrentEnabledAdmin() {

        Object loginId =
                StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "后台管理员未登录"
            );
        }

        Long adminId =
                Long.valueOf(
                        loginId.toString()
                );

        AdminUser adminUser =
                adminUserMapper.selectById(
                        adminId
                );

        if (adminUser == null
                || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.USER_NOT_FOUND,
                    "后台管理员不存在"
            );
        }

        if (!ADMIN_STATUS_ENABLED.equals(
                adminUser.getAdminStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.USER_DISABLED,
                    "后台管理员已禁用"
            );
        }

        return adminUser;
    }

    // =========================================================
    // 工具方法
    // =========================================================

    private Map<String, Object> buildRequestMap(
            Object... keyValues) {

        if (keyValues == null
                || keyValues.length % 2 != 0) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要参数数量不合法"
            );
        }

        Map<String, Object> result =
                new TreeMap<>();

        for (int i = 0; i < keyValues.length; i += 2) {
            Object key =
                    keyValues[i];

            if (!(key instanceof String keyString)
                    || !StringUtils.hasText(keyString)) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "请求摘要参数key不合法"
                );
            }

            result.put(
                    keyString,
                    keyValues[i + 1]
            );
        }

        return result;
    }

    private String buildRequestHash(
            Map<String, Object> requestParams) {

        try {
            String canonicalJson =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(
                                    requestParams
                            )
                    );

            return sha256Hex(
                    canonicalJson
            );

        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    private String sha256Hex(
            String value) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] bytes =
                    digest.digest(
                            value.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat
                    .of()
                    .formatHex(bytes);

        } catch (NoSuchAlgorithmException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "SHA-256算法不可用"
            );
        }
    }

    private String normalizeCode(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim()
                .toUpperCase(Locale.ROOT);
    }

    private String trimToNull(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private String defaultString(
            Object value) {

        return value == null
                ? ""
                : String.valueOf(value);
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}