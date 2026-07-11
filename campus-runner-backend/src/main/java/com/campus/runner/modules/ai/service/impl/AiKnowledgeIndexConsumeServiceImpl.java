package com.campus.runner.modules.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.entity.AiIndexJob;
import com.campus.runner.modules.ai.entity.AiKnowledgeChunk;
import com.campus.runner.modules.ai.entity.AiKnowledgeDocument;
import com.campus.runner.modules.ai.entity.AiKnowledgeVersion;
import com.campus.runner.modules.ai.enums.*;
import com.campus.runner.modules.ai.mapper.AiIndexJobMapper;
import com.campus.runner.modules.ai.mapper.AiKnowledgeChunkMapper;
import com.campus.runner.modules.ai.mapper.AiKnowledgeDocumentMapper;
import com.campus.runner.modules.ai.mapper.AiKnowledgeVersionMapper;
import com.campus.runner.modules.ai.mq.AiKnowledgeIndexMessage;
import com.campus.runner.modules.ai.rag.chunk.AiKnowledgeTextChunker;
import com.campus.runner.modules.ai.rag.chunk.AiTextChunk;
import com.campus.runner.modules.ai.rag.embedding.EmbeddingProvider;
import com.campus.runner.modules.ai.rag.vector.VectorPoint;
import com.campus.runner.modules.ai.rag.vector.VectorStoreClient;
import com.campus.runner.modules.ai.service.AiKnowledgeIndexConsumeService;
import com.campus.runner.modules.ai.support.AiKnowledgeNoGenerator;
import com.campus.runner.modules.ai.vo.AiKnowledgeIndexConsumeResultVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AiKnowledgeIndexConsumeServiceImpl
        implements AiKnowledgeIndexConsumeService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer ZERO = 0;

    private final AiIndexJobMapper aiIndexJobMapper;

    private final AiKnowledgeDocumentMapper aiKnowledgeDocumentMapper;

    private final AiKnowledgeVersionMapper aiKnowledgeVersionMapper;

    private final AiKnowledgeChunkMapper aiKnowledgeChunkMapper;

    private final AiKnowledgeTextChunker textChunker;

    private final EmbeddingProvider embeddingProvider;

    private final VectorStoreClient vectorStoreClient;

    private final AiProperties aiProperties;

    private final ObjectMapper objectMapper;

    private final TransactionTemplate transactionTemplate;

    @Override
    public AiKnowledgeIndexConsumeResultVO consume(
            MessageExt messageExt) {

        if (messageExt == null
                || messageExt.getBody() == null) {
            return AiKnowledgeIndexConsumeResultVO
                    .builder()
                    .success(false)
                    .skipped(false)
                    .message("知识库索引消息为空")
                    .build();
        }

        String payloadJson =
                new String(
                        messageExt.getBody(),
                        StandardCharsets.UTF_8
                );

        AiKnowledgeIndexMessage message =
                parseMessage(
                        payloadJson
                );

        try {
            return transactionTemplate.execute(
                    status -> doConsumeInTransaction(
                            message,
                            payloadJson
                    )
            );
        } catch (BusinessException exception) {
            markJobFailedQuietly(
                    message,
                    exception.getCode() == null
                            ? null
                            : String.valueOf(exception.getCode()),
                    exception.getMessage()
            );

            return buildFailedResult(
                    message,
                    exception.getMessage()
            );
        } catch (Exception exception) {
            markJobFailedQuietly(
                    message,
                    String.valueOf(
                            ErrorCodeEnum.AI_INDEX_JOB_PROCESS_FAILED.getCode()
                    ),
                    exception.getMessage()
            );

            return buildFailedResult(
                    message,
                    "知识库索引消费异常：" + exception.getMessage()
            );
        }
    }

    private AiKnowledgeIndexConsumeResultVO doConsumeInTransaction(
            AiKnowledgeIndexMessage message,
            String payloadJson) {

        validateMessage(
                message
        );

        AiIndexJob lockedJob =
                aiIndexJobMapper.selectByIdForUpdate(
                        message.getJobId()
                );

        if (lockedJob == null
                || isDeleted(lockedJob.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_JOB_NOT_FOUND
            );
        }

        if (AiIndexJobStatusEnum
                .SUCCESS
                .getCode()
                .equals(lockedJob.getJobStatus())) {
            return buildSkippedResult(
                    lockedJob,
                    "知识库索引任务已成功，重复消息跳过"
            );
        }

        if (AiIndexJobStatusEnum
                .CANCELED
                .getCode()
                .equals(lockedJob.getJobStatus())) {
            return buildSkippedResult(
                    lockedJob,
                    "知识库索引任务已取消，消息跳过"
            );
        }

        if (!AiIndexJobStatusEnum.canStart(
                lockedJob.getJobStatus())) {
            return buildSkippedResult(
                    lockedJob,
                    "知识库索引任务当前状态不允许消费，状态="
                            + AiIndexJobStatusEnum.getDesc(
                            lockedJob.getJobStatus()
                    )
            );
        }

        if (!lockedJob.getDocumentId()
                .equals(message.getDocumentId())
                || !lockedJob.getVersionId()
                .equals(message.getVersionId())
                || !lockedJob.getJobType()
                .equals(message.getJobType())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_MESSAGE_INVALID,
                    "知识库索引消息与任务不匹配"
            );
        }

        AiKnowledgeDocument document =
                aiKnowledgeDocumentMapper.selectByIdForUpdate(
                        lockedJob.getDocumentId()
                );

        if (document == null
                || isDeleted(document.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_NOT_FOUND
            );
        }

        AiKnowledgeVersion version =
                aiKnowledgeVersionMapper.selectByIdForUpdate(
                        lockedJob.getVersionId()
                );

        if (version == null
                || isDeleted(version.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_VERSION_NOT_FOUND
            );
        }

        if (!document.getId()
                .equals(version.getDocumentId())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_VERSION_INVALID,
                    "索引版本不属于当前知识文档"
            );
        }

        markJobProcessing(
                lockedJob
        );

        IndexBuildResult buildResult =
                rebuildChunksAndVectors(
                        document,
                        version,
                        lockedJob
                );

        markJobSuccess(
                lockedJob,
                document,
                version,
                buildResult
        );

        return AiKnowledgeIndexConsumeResultVO
                .builder()
                .success(true)
                .skipped(false)
                .jobId(
                        lockedJob.getId()
                )
                .jobNo(
                        lockedJob.getJobNo()
                )
                .documentId(
                        document.getId()
                )
                .documentNo(
                        document.getDocumentNo()
                )
                .versionId(
                        version.getId()
                )
                .jobType(
                        lockedJob.getJobType()
                )
                .jobStatus(
                        AiIndexJobStatusEnum
                                .SUCCESS
                                .getCode()
                )
                .jobStatusName(
                        AiIndexJobStatusEnum
                                .SUCCESS
                                .getDesc()
                )
                .totalChunks(
                        buildResult.totalChunks()
                )
                .successChunks(
                        buildResult.successChunks()
                )
                .failedChunks(
                        buildResult.failedChunks()
                )
                .message("知识库索引任务消费成功")
                .build();
    }

    private IndexBuildResult rebuildChunksAndVectors(
            AiKnowledgeDocument document,
            AiKnowledgeVersion version,
            AiIndexJob job) {

        String contentText =
                version.getContentText();

        if (!StringUtils.hasText(contentText)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONTENT_EMPTY,
                    "知识文档版本正文为空"
            );
        }

        /*
         * 1. 先查询旧切片，用于删除 Qdrant 旧向量。
         *
         * 注意：
         * 当前第一版为了简单，会直接删除当前 version 的旧向量和旧 chunk。
         * 如果是线上高并发环境，发布流程建议使用 staging collection 或新版本 pointId，
         * 等全部写入成功后再切 activeVersionId。
         */
        List<AiKnowledgeChunk> oldChunks =
                listChunksByVersion(
                        version.getId()
                );

        List<String> oldPointIds =
                oldChunks.stream()
                        .filter(item -> item != null
                                && StringUtils.hasText(
                                item.getVectorPointId()
                        ))
                        .map(AiKnowledgeChunk::getVectorPointId)
                        .toList();

        if (!CollectionUtils.isEmpty(oldPointIds)) {
            vectorStoreClient.deletePoints(
                    resolveVectorCollection(
                            job
                    ),
                    oldPointIds
            );
        }

        aiKnowledgeChunkMapper.deleteByVersionIdPhysically(
                version.getId()
        );

        /*
         * 2. 文本切片。
         */
        List<AiTextChunk> textChunks =
                textChunker.split(
                        contentText
                );

        if (CollectionUtils.isEmpty(textChunks)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_CHUNK_SAVE_FAILED,
                    "知识文档切片结果为空"
            );
        }

        /*
         * 3. 调用 Ollama bge-m3 生成向量。
         */
        List<String> chunkTexts =
                textChunks.stream()
                        .map(AiTextChunk::getContent)
                        .toList();

        List<List<Float>> vectors =
                embeddingProvider.embedBatch(
                        chunkTexts
                );

        if (vectors.size() != textChunks.size()) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_EMBEDDING_FAILED,
                    "Embedding返回数量与切片数量不一致"
            );
        }

        String collection =
                resolveVectorCollection(
                        job
                );

        vectorStoreClient.ensureCollection(
                collection,
                embeddingProvider.dimension()
        );

        /*
         * 4. 先写 MySQL chunk，拿到 chunkId。
         */
        List<AiKnowledgeChunk> savedChunks =
                new ArrayList<>();

        LocalDateTime now =
                LocalDateTime.now();

        for (int i = 0; i < textChunks.size(); i++) {
            AiTextChunk textChunk =
                    textChunks.get(i);

            String pointId =
                    AiKnowledgeNoGenerator.vectorPointId(
                            document.getId(),
                            version.getId(),
                            textChunk.getChunkNo()
                    );

            AiKnowledgeChunk chunk =
                    new AiKnowledgeChunk();

            chunk.setSchoolId(
                    document.getSchoolId()
            );
            chunk.setCampusId(
                    document.getCampusId()
            );
            chunk.setDocumentId(
                    document.getId()
            );
            chunk.setVersionId(
                    version.getId()
            );
            chunk.setChunkNo(
                    textChunk.getChunkNo()
            );
            chunk.setChunkHash(
                    sha256Hex(
                            textChunk.getContent()
                    )
            );
            chunk.setChunkContent(
                    textChunk.getContent()
            );
            chunk.setTokenCount(
                    textChunk.getTokenCount()
            );
            chunk.setMetadataJson(
                    buildChunkMetadataJson(
                            document,
                            version,
                            textChunk
                    )
            );
            chunk.setEmbeddingModel(
                    embeddingProvider.model()
            );
            chunk.setVectorCollection(
                    collection
            );
            chunk.setVectorPointId(
                    pointId
            );
            chunk.setVectorStatus(
                    AiKnowledgeVectorStatusEnum
                            .PENDING
                            .getCode()
            );
            chunk.setIndexedTime(null);
            chunk.setErrorMessage(null);
            chunk.setCreateTime(now);
            chunk.setUpdateTime(now);
            chunk.setCreateUser(
                    resolveOperatorId(
                            job
                    )
            );
            chunk.setUpdateUser(
                    resolveOperatorId(
                            job
                    )
            );
            chunk.setDeleted(NOT_DELETED);

            int rows =
                    aiKnowledgeChunkMapper.insert(
                            chunk
                    );

            if (rows != 1
                    || chunk.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_KNOWLEDGE_CHUNK_SAVE_FAILED
                );
            }

            savedChunks.add(
                    chunk
            );
        }

        /*
         * 5. 写入 Qdrant。
         */
        List<VectorPoint> points =
                new ArrayList<>();

        for (int i = 0; i < savedChunks.size(); i++) {
            AiKnowledgeChunk chunk =
                    savedChunks.get(i);

            List<Float> vector =
                    vectors.get(i);

            Map<String, Object> payload =
                    buildVectorPayload(
                            document,
                            version,
                            chunk
                    );

            points.add(
                    VectorPoint
                            .builder()
                            .pointId(
                                    chunk.getVectorPointId()
                            )
                            .vector(
                                    vector
                            )
                            .payload(
                                    payload
                            )
                            .build()
            );
        }

        vectorStoreClient.upsertPoints(
                collection,
                points
        );

        /*
         * 6. Qdrant 写入成功后，更新 chunk 状态。
         */
        LocalDateTime indexedTime =
                LocalDateTime.now();

        for (AiKnowledgeChunk chunk : savedChunks) {
            LambdaUpdateWrapper<AiKnowledgeChunk> wrapper =
                    new LambdaUpdateWrapper<>();

            wrapper.eq(
                    AiKnowledgeChunk::getId,
                    chunk.getId()
            );
            wrapper.eq(
                    AiKnowledgeChunk::getDeleted,
                    NOT_DELETED
            );
            wrapper.set(
                    AiKnowledgeChunk::getVectorStatus,
                    AiKnowledgeVectorStatusEnum
                            .INDEXED
                            .getCode()
            );
            wrapper.set(
                    AiKnowledgeChunk::getIndexedTime,
                    indexedTime
            );
            wrapper.set(
                    AiKnowledgeChunk::getUpdateTime,
                    indexedTime
            );
            wrapper.set(
                    AiKnowledgeChunk::getUpdateUser,
                    resolveOperatorId(
                            job
                    )
            );

            aiKnowledgeChunkMapper.update(
                    null,
                    wrapper
            );
        }

        int tokenCount =
                savedChunks.stream()
                        .map(AiKnowledgeChunk::getTokenCount)
                        .filter(item -> item != null)
                        .mapToInt(Integer::intValue)
                        .sum();

        return new IndexBuildResult(
                savedChunks.size(),
                savedChunks.size(),
                0,
                tokenCount
        );
    }

    private void markJobProcessing(
            AiIndexJob job) {

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<AiIndexJob> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                AiIndexJob::getId,
                job.getId()
        );
        wrapper.eq(
                AiIndexJob::getDeleted,
                NOT_DELETED
        );
        wrapper.eq(
                AiIndexJob::getVersion,
                job.getVersion()
        );
        wrapper.set(
                AiIndexJob::getJobStatus,
                AiIndexJobStatusEnum
                        .PROCESSING
                        .getCode()
        );
        wrapper.set(
                AiIndexJob::getStartTime,
                now
        );
        wrapper.set(
                AiIndexJob::getErrorCode,
                null
        );
        wrapper.set(
                AiIndexJob::getErrorMessage,
                null
        );
        wrapper.set(
                AiIndexJob::getUpdateTime,
                now
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                aiIndexJobMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_JOB_CONCURRENT_CHANGED
            );
        }

        job.setJobStatus(
                AiIndexJobStatusEnum
                        .PROCESSING
                        .getCode()
        );
        job.setVersion(
                job.getVersion() + 1
        );
    }

    private void markJobSuccess(
            AiIndexJob job,
            AiKnowledgeDocument document,
            AiKnowledgeVersion version,
            IndexBuildResult buildResult) {

        LocalDateTime now =
                LocalDateTime.now();

        /*
         * 1. 更新索引任务成功。
         */
        LambdaUpdateWrapper<AiIndexJob> jobWrapper =
                new LambdaUpdateWrapper<>();

        jobWrapper.eq(
                AiIndexJob::getId,
                job.getId()
        );
        jobWrapper.eq(
                AiIndexJob::getDeleted,
                NOT_DELETED
        );
        jobWrapper.eq(
                AiIndexJob::getVersion,
                job.getVersion()
        );
        jobWrapper.set(
                AiIndexJob::getJobStatus,
                AiIndexJobStatusEnum
                        .SUCCESS
                        .getCode()
        );
        jobWrapper.set(
                AiIndexJob::getTotalChunks,
                buildResult.totalChunks()
        );
        jobWrapper.set(
                AiIndexJob::getSuccessChunks,
                buildResult.successChunks()
        );
        jobWrapper.set(
                AiIndexJob::getFailedChunks,
                buildResult.failedChunks()
        );
        jobWrapper.set(
                AiIndexJob::getFinishTime,
                now
        );
        jobWrapper.set(
                AiIndexJob::getErrorCode,
                null
        );
        jobWrapper.set(
                AiIndexJob::getErrorMessage,
                null
        );
        jobWrapper.set(
                AiIndexJob::getUpdateTime,
                now
        );
        jobWrapper.setSql(
                "version = version + 1"
        );

        int jobRows =
                aiIndexJobMapper.update(
                        null,
                        jobWrapper
                );

        if (jobRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_JOB_CONCURRENT_CHANGED
            );
        }

        /*
         * 2. 更新版本状态。
         */
        boolean isPublishJob =
                AiIndexJobTypeEnum
                        .PUBLISH
                        .getCode()
                        .equals(job.getJobType());

        Integer nextVersionStatus =
                isPublishJob
                        ? AiKnowledgeVersionStatusEnum
                        .PUBLISHED
                        .getCode()
                        : resolveVersionStatusAfterReindex(
                        document,
                        version
                );

        LambdaUpdateWrapper<AiKnowledgeVersion> versionWrapper =
                new LambdaUpdateWrapper<>();

        versionWrapper.eq(
                AiKnowledgeVersion::getId,
                version.getId()
        );
        versionWrapper.eq(
                AiKnowledgeVersion::getDeleted,
                NOT_DELETED
        );
        versionWrapper.set(
                AiKnowledgeVersion::getVersionStatus,
                nextVersionStatus
        );
        versionWrapper.set(
                AiKnowledgeVersion::getChunkCount,
                buildResult.totalChunks()
        );
        versionWrapper.set(
                AiKnowledgeVersion::getTokenCount,
                buildResult.tokenCount()
        );
        versionWrapper.set(
                AiKnowledgeVersion::getIndexedTime,
                now
        );
        versionWrapper.set(
                AiKnowledgeVersion::getIndexJobId,
                job.getId()
        );
        versionWrapper.set(
                AiKnowledgeVersion::getFailReason,
                null
        );

        if (isPublishJob) {
            versionWrapper.set(
                    AiKnowledgeVersion::getPublishedTime,
                    now
            );
        }

        versionWrapper.set(
                AiKnowledgeVersion::getUpdateTime,
                now
        );

        aiKnowledgeVersionMapper.update(
                null,
                versionWrapper
        );

        /*
         * 3. 更新文档状态。
         *
         * PUBLISH：
         * activeVersionId 切到当前版本，状态变成已发布。
         *
         * REINDEX：
         * 不改变 activeVersionId。
         * 已发布文档保持已发布，下线文档保持下线，其他回到草稿。
         */
        LambdaUpdateWrapper<AiKnowledgeDocument> documentWrapper =
                new LambdaUpdateWrapper<>();

        documentWrapper.eq(
                AiKnowledgeDocument::getId,
                document.getId()
        );
        documentWrapper.eq(
                AiKnowledgeDocument::getDeleted,
                NOT_DELETED
        );
        documentWrapper.set(
                AiKnowledgeDocument::getChunkCount,
                buildResult.totalChunks()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getTokenCount,
                buildResult.tokenCount()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getLastIndexJobId,
                job.getId()
        );
        documentWrapper.set(
                AiKnowledgeDocument::getUpdateTime,
                now
        );

        if (isPublishJob) {
            documentWrapper.set(
                    AiKnowledgeDocument::getDocumentStatus,
                    AiKnowledgeDocumentStatusEnum
                            .PUBLISHED
                            .getCode()
            );
            documentWrapper.set(
                    AiKnowledgeDocument::getActiveVersionId,
                    version.getId()
            );
            documentWrapper.set(
                    AiKnowledgeDocument::getPublishedTime,
                    now
            );
            documentWrapper.set(
                    AiKnowledgeDocument::getOfflineTime,
                    null
            );
        } else {
            documentWrapper.set(
                    AiKnowledgeDocument::getDocumentStatus,
                    resolveDocumentStatusAfterReindex(
                            document
                    )
            );
        }

        aiKnowledgeDocumentMapper.update(
                null,
                documentWrapper
        );
    }

    private Integer resolveVersionStatusAfterReindex(
            AiKnowledgeDocument document,
            AiKnowledgeVersion version) {

        if (document.getActiveVersionId() != null
                && document.getActiveVersionId()
                .equals(version.getId())
                && AiKnowledgeDocumentStatusEnum
                .PUBLISHED
                .getCode()
                .equals(document.getDocumentStatus())) {
            return AiKnowledgeVersionStatusEnum
                    .PUBLISHED
                    .getCode();
        }

        return AiKnowledgeVersionStatusEnum
                .INDEXED
                .getCode();
    }

    private Integer resolveDocumentStatusAfterReindex(
            AiKnowledgeDocument document) {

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
                .DRAFT
                .getCode();
    }

    private void markJobFailedQuietly(
            AiKnowledgeIndexMessage message,
            String errorCode,
            String errorMessage) {

        if (message == null
                || message.getJobId() == null) {
            return;
        }

        try {
            transactionTemplate.executeWithoutResult(
                    status -> markJobFailedInTransaction(
                            message,
                            errorCode,
                            errorMessage
                    )
            );
        } catch (Exception ignored) {
            /*
             * 失败状态更新失败时，不覆盖真正的消费异常。
             * 后续可以由补偿任务扫描 PENDING / PROCESSING 超时任务。
             */
        }
    }

    private void markJobFailedInTransaction(
            AiKnowledgeIndexMessage message,
            String errorCode,
            String errorMessage) {

        AiIndexJob job =
                aiIndexJobMapper.selectByIdForUpdate(
                        message.getJobId()
                );

        if (job == null
                || isDeleted(job.getDeleted())) {
            return;
        }

        if (AiIndexJobStatusEnum
                .SUCCESS
                .getCode()
                .equals(job.getJobStatus())) {
            return;
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<AiIndexJob> jobWrapper =
                new LambdaUpdateWrapper<>();

        jobWrapper.eq(
                AiIndexJob::getId,
                job.getId()
        );
        jobWrapper.eq(
                AiIndexJob::getDeleted,
                NOT_DELETED
        );
        jobWrapper.set(
                AiIndexJob::getJobStatus,
                AiIndexJobStatusEnum
                        .FAILED
                        .getCode()
        );
        jobWrapper.set(
                AiIndexJob::getFailedChunks,
                job.getTotalChunks() == null
                        ? 0
                        : job.getTotalChunks()
        );
        jobWrapper.set(
                AiIndexJob::getRetryCount,
                job.getRetryCount() == null
                        ? 1
                        : job.getRetryCount() + 1
        );
        jobWrapper.set(
                AiIndexJob::getFinishTime,
                now
        );
        jobWrapper.set(
                AiIndexJob::getErrorCode,
                errorCode
        );
        jobWrapper.set(
                AiIndexJob::getErrorMessage,
                limitErrorMessage(
                        errorMessage
                )
        );
        jobWrapper.set(
                AiIndexJob::getUpdateTime,
                now
        );
        jobWrapper.setSql(
                "version = version + 1"
        );

        aiIndexJobMapper.update(
                null,
                jobWrapper
        );

        AiKnowledgeVersion version =
                aiKnowledgeVersionMapper.selectByIdForUpdate(
                        job.getVersionId()
                );

        if (version != null
                && !isDeleted(version.getDeleted())) {
            LambdaUpdateWrapper<AiKnowledgeVersion> versionWrapper =
                    new LambdaUpdateWrapper<>();

            versionWrapper.eq(
                    AiKnowledgeVersion::getId,
                    version.getId()
            );
            versionWrapper.eq(
                    AiKnowledgeVersion::getDeleted,
                    NOT_DELETED
            );
            versionWrapper.set(
                    AiKnowledgeVersion::getVersionStatus,
                    AiKnowledgeVersionStatusEnum
                            .INDEX_FAILED
                            .getCode()
            );
            versionWrapper.set(
                    AiKnowledgeVersion::getFailReason,
                    limitErrorMessage(
                            errorMessage
                    )
            );
            versionWrapper.set(
                    AiKnowledgeVersion::getUpdateTime,
                    now
            );

            aiKnowledgeVersionMapper.update(
                    null,
                    versionWrapper
            );
        }

        AiKnowledgeDocument document =
                aiKnowledgeDocumentMapper.selectByIdForUpdate(
                        job.getDocumentId()
                );

        if (document != null
                && !isDeleted(document.getDeleted())
                && !AiKnowledgeDocumentStatusEnum
                .PUBLISHED
                .getCode()
                .equals(document.getDocumentStatus())
                && !AiKnowledgeDocumentStatusEnum
                .OFFLINE
                .getCode()
                .equals(document.getDocumentStatus())) {

            LambdaUpdateWrapper<AiKnowledgeDocument> documentWrapper =
                    new LambdaUpdateWrapper<>();

            documentWrapper.eq(
                    AiKnowledgeDocument::getId,
                    document.getId()
            );
            documentWrapper.eq(
                    AiKnowledgeDocument::getDeleted,
                    NOT_DELETED
            );
            documentWrapper.set(
                    AiKnowledgeDocument::getDocumentStatus,
                    AiKnowledgeDocumentStatusEnum
                            .INDEX_FAILED
                            .getCode()
            );
            documentWrapper.set(
                    AiKnowledgeDocument::getLastIndexJobId,
                    job.getId()
            );
            documentWrapper.set(
                    AiKnowledgeDocument::getUpdateTime,
                    now
            );

            aiKnowledgeDocumentMapper.update(
                    null,
                    documentWrapper
            );
        }
    }

    private List<AiKnowledgeChunk> listChunksByVersion(
            Long versionId) {

        LambdaQueryWrapper<AiKnowledgeChunk> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                AiKnowledgeChunk::getVersionId,
                versionId
        );
        wrapper.eq(
                AiKnowledgeChunk::getDeleted,
                NOT_DELETED
        );
        wrapper.orderByAsc(
                AiKnowledgeChunk::getChunkNo
        );

        return aiKnowledgeChunkMapper.selectList(
                wrapper
        );
    }

    private Map<String, Object> buildVectorPayload(
            AiKnowledgeDocument document,
            AiKnowledgeVersion version,
            AiKnowledgeChunk chunk) {

        Map<String, Object> payload =
                new LinkedHashMap<>();

        payload.put("chunkId", chunk.getId());
        payload.put("documentId", document.getId());
        payload.put("documentNo", document.getDocumentNo());
        payload.put("documentTitle", document.getTitle());
        payload.put("versionId", version.getId());
        payload.put("versionNo", version.getVersionNo());
        payload.put("chunkNo", chunk.getChunkNo());
        payload.put("category", document.getCategory());
        payload.put("documentStatus", document.getDocumentStatus());
        payload.put("sourceType", document.getSourceType());
        payload.put("contentType", document.getContentType());

        return payload;
    }

    private String buildChunkMetadataJson(
            AiKnowledgeDocument document,
            AiKnowledgeVersion version,
            AiTextChunk textChunk) {

        try {
            Map<String, Object> metadata =
                    new LinkedHashMap<>();

            metadata.put("documentId", document.getId());
            metadata.put("documentNo", document.getDocumentNo());
            metadata.put("documentTitle", document.getTitle());
            metadata.put("category", document.getCategory());
            metadata.put("versionId", version.getId());
            metadata.put("versionNo", version.getVersionNo());
            metadata.put("chunkNo", textChunk.getChunkNo());
            metadata.put("startOffset", textChunk.getStartOffset());
            metadata.put("endOffset", textChunk.getEndOffset());

            return objectMapper.writeValueAsString(
                    metadata
            );

        } catch (Exception exception) {
            return "{}";
        }
    }

    private AiKnowledgeIndexMessage parseMessage(
            String payloadJson) {

        if (!StringUtils.hasText(payloadJson)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_MESSAGE_INVALID,
                    "知识库索引消息体为空"
            );
        }

        try {
            return objectMapper.readValue(
                    payloadJson,
                    AiKnowledgeIndexMessage.class
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_MESSAGE_INVALID,
                    "知识库索引消息JSON解析失败"
            );
        }
    }

    private void validateMessage(
            AiKnowledgeIndexMessage message) {

        if (message == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_MESSAGE_INVALID,
                    "知识库索引消息为空"
            );
        }

        if (message.getJobId() == null
                || message.getJobId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_MESSAGE_INVALID,
                    "jobId不合法"
            );
        }

        if (message.getDocumentId() == null
                || message.getDocumentId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_MESSAGE_INVALID,
                    "documentId不合法"
            );
        }

        if (message.getVersionId() == null
                || message.getVersionId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_MESSAGE_INVALID,
                    "versionId不合法"
            );
        }

        if (!AiIndexJobTypeEnum.isValid(
                message.getJobType())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_INDEX_MESSAGE_INVALID,
                    "jobType不合法"
            );
        }
    }

    private String resolveVectorCollection(
            AiIndexJob job) {

        if (job != null
                && StringUtils.hasText(
                job.getVectorCollection())) {
            return job.getVectorCollection()
                    .trim();
        }

        String collection =
                aiProperties
                        .getKnowledge()
                        .getQdrant()
                        .getCollection();

        if (StringUtils.hasText(collection)) {
            return collection.trim();
        }

        return aiProperties
                .getKnowledge()
                .getDefaultVectorCollection();
    }

    private Long resolveOperatorId(
            AiIndexJob job) {

        if (job != null && job.getCreateUser() != null) {
            return job.getCreateUser();
        }

        return 0L;
    }

    private String sha256Hex(
            String value) {

        if (value == null) {
            value = "";
        }

        try {
            java.security.MessageDigest digest =
                    java.security.MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] bytes =
                    digest.digest(
                            value.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return java.util.HexFormat
                    .of()
                    .formatHex(bytes);

        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "SHA-256计算失败"
            );
        }
    }

    private String limitErrorMessage(
            String errorMessage) {

        if (!StringUtils.hasText(errorMessage)) {
            return "知识库索引任务处理失败";
        }

        if (errorMessage.length() <= 1000) {
            return errorMessage;
        }

        return errorMessage.substring(0, 1000);
    }

    private AiKnowledgeIndexConsumeResultVO buildSkippedResult(
            AiIndexJob job,
            String message) {

        return AiKnowledgeIndexConsumeResultVO
                .builder()
                .success(true)
                .skipped(true)
                .jobId(
                        job.getId()
                )
                .jobNo(
                        job.getJobNo()
                )
                .documentId(
                        job.getDocumentId()
                )
                .documentNo(null)
                .versionId(
                        job.getVersionId()
                )
                .jobType(
                        job.getJobType()
                )
                .jobStatus(
                        job.getJobStatus()
                )
                .jobStatusName(
                        AiIndexJobStatusEnum.getDesc(
                                job.getJobStatus()
                        )
                )
                .totalChunks(
                        job.getTotalChunks()
                )
                .successChunks(
                        job.getSuccessChunks()
                )
                .failedChunks(
                        job.getFailedChunks()
                )
                .message(message)
                .build();
    }

    private AiKnowledgeIndexConsumeResultVO buildFailedResult(
            AiKnowledgeIndexMessage message,
            String errorMessage) {

        return AiKnowledgeIndexConsumeResultVO
                .builder()
                .success(false)
                .skipped(false)
                .jobId(
                        message == null ? null : message.getJobId()
                )
                .jobNo(
                        message == null ? null : message.getJobNo()
                )
                .documentId(
                        message == null ? null : message.getDocumentId()
                )
                .documentNo(null)
                .versionId(
                        message == null ? null : message.getVersionId()
                )
                .jobType(
                        message == null ? null : message.getJobType()
                )
                .jobStatus(
                        AiIndexJobStatusEnum
                                .FAILED
                                .getCode()
                )
                .jobStatusName(
                        AiIndexJobStatusEnum
                                .FAILED
                                .getDesc()
                )
                .totalChunks(ZERO)
                .successChunks(ZERO)
                .failedChunks(ZERO)
                .message(errorMessage)
                .build();
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    /**
     * 内部索引结果。
     */
    private record IndexBuildResult(
            Integer totalChunks,
            Integer successChunks,
            Integer failedChunks,
            Integer tokenCount
    ) {
    }
}