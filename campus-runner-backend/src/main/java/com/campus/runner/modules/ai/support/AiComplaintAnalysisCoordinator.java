package com.campus.runner.modules.ai.support;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.entity.AiComplaintAnalysis;
import com.campus.runner.modules.ai.enums.AiComplaintAnalysisSceneEnum;
import com.campus.runner.modules.ai.enums.AiComplaintAnalysisStatusEnum;
import com.campus.runner.modules.ai.mapper.AiComplaintAnalysisMapper;
import com.campus.runner.modules.ai.vo.AiComplaintAnalysisVO;
import com.campus.runner.modules.ai.vo.AiComplaintGenerationClaimVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * 投诉 AI 分析协调器。
 *
 * 事务结构：
 *
 * 短事务一：
 * 1. 处理超时任务恢复。
 * 2. 写入幂等记录。
 * 3. 创建 PENDING 分析记录。
 *
 * 事务外：
 * 1. 汇总业务事实。
 * 2. 执行 RAG。
 * 3. 调用大模型。
 * 4. 校验模型输出。
 *
 * 短事务二：
 * 1. 使用状态 CAS 更新分析结果。
 * 2. 写入 SUCCESS 或 FAILED。
 *
 * 模型调用不能放在数据库事务里，
 * 否则会长时间占用连接、事务和数据库锁。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiComplaintAnalysisCoordinator {

    private static final Long NOT_DELETED = 0L;

    private final AiComplaintAnalysisMapper analysisMapper;

    private final IdempotentService idempotentService;

    private final AiComplaintAnalysisOrchestrator orchestrator;

    private final AiProperties aiProperties;

    private final ObjectMapper objectMapper;

    private final TransactionTemplate transactionTemplate;

    public AiComplaintAnalysisVO  execute(
            AiComplaintAnalysisSceneEnum scene,
            Long actorId,
            Long complaintId,
            Long orderId,
            Long schoolId,
            Long campusId,
            String requestId,
            Map<String, Object> requestHashFields,
            Supplier<AiComplaintAnalysisContext> contextSupplier) {

        validateExecuteParameters(
                scene,
                actorId,
                orderId,
                schoolId,
                campusId,
                requestId,
                contextSupplier
        );

        String normalizedRequestId = requestId.trim();

        String activeGenerationKey =
                activeGenerationKey(
                        scene,
                        actorId,
                        complaintId,
                        orderId
                );

        /*
         * 超过处理时限的 PENDING/PROCESSING 任务，
         * 释放 activeGenerationKey，避免永久阻塞。
         */
        transactionTemplate.executeWithoutResult(
                status -> analysisMapper.releaseRecoverableGeneration(
                        activeGenerationKey,
                        LocalDateTime.now().minusSeconds(processingTimeoutSeconds()),
                        actorId
                )
        );

        Map<String, Object> canonicalRequestSnapshot =
                canonicalRequestSnapshot(
                        scene,
                        actorId,
                        complaintId,
                        orderId,
                        normalizedRequestId,
                        requestHashFields
                );

        String requestHash = sha256(json(canonicalRequestSnapshot));

        Integer bizType = bizType(scene);

        String idempotentKey =
                buildIdempotentKey(
                        scene,
                        actorId,
                        orderId,
                        normalizedRequestId
                );

        AiComplaintGenerationClaimVO claim;

        try {
            claim =
                    transactionTemplate.execute(
                            status -> idempotentService.execute(
                                    idempotentKey,
                                    bizType,
                                    complaintId == null
                                            ? orderId
                                            : complaintId,
                                    null,
                                    requestHash,
                                    LocalDateTime.now()
                                            .plusHours(6),
                                    actorId,
                                    AiComplaintGenerationClaimVO.class,
                                    () -> createPending(
                                            scene,
                                            actorId,
                                            complaintId,
                                            orderId,
                                            schoolId,
                                            campusId,
                                            normalizedRequestId,
                                            requestHash,
                                            canonicalRequestSnapshot
                                    )
                            )
                    );
        } catch (DuplicateKeyException exception) {
            /*
             * active_generation_key 唯一约束冲突：
             * 表示同一个投诉或草稿已有任务正在生成。
             */
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_PROCESSING
            );
        }

        if (claim == null
                || claim.getAnalysisId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_CONFLICT
            );
        }

        AiComplaintAnalysis analysis = load(claim.getAnalysisId());

        /*
         * 幂等记录已经成功时，直接返回原结果，
         * 不会再次调用大模型。
         */
        if (AiComplaintAnalysisStatusEnum
                .SUCCESS
                .getCode()
                .equals(analysis.getAnalysisStatus())) {

            return toVO(analysis);
        }

        if (AiComplaintAnalysisStatusEnum
                .FAILED
                .getCode()
                .equals(analysis.getAnalysisStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_TEXT_UNANALYZABLE,
                    "此前相同请求分析失败，请使用新的requestId重新发起分析"
            );
        }

        /*
         * 使用：
         * UPDATE ... WHERE id=? AND status=PENDING
         *
         * 将任务从 PENDING 抢占为 PROCESSING。
         * 只有一个并发请求能够成功。
         */
        if (analysisMapper.claimProcessing(analysis.getId()) != 1) {

            analysis = load(analysis.getId());

            if (AiComplaintAnalysisStatusEnum
                    .SUCCESS
                    .getCode()
                    .equals(analysis.getAnalysisStatus())) {

                return toVO(
                        analysis
                );
            }

            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_PROCESSING
            );
        }

        Long processingAnalysisId = analysis.getId();

        /*
         * 注意：
         * 下面的模型调用处于数据库事务之外。
         */
        try {
            AiComplaintAnalysisContext context = contextSupplier.get();

            if (context == null) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_COMPLAINT_TEXT_UNANALYZABLE,
                        "AI投诉分析上下文为空"
                );
            }

            AiComplaintAnalysisOutcome outcome = orchestrator.analyze(context);

            transactionTemplate.executeWithoutResult(
                    status -> saveSuccess(
                            processingAnalysisId,
                            outcome,
                            actorId
                    )
            );

            return toVO(
                    load(
                            processingAnalysisId
                    )
            );
        } catch (BusinessException exception) {

            String rawResponseExcerpt =
                    exception instanceof
                            AiComplaintModelResultException resultException
                            ? resultException.getRawResponseExcerpt()
                            : null;

            markFailureSafely(
                    processingAnalysisId,
                    actorId,
                    exception.getMessage(),
                    rawResponseExcerpt
            );

            throw exception;
        } catch (Exception exception) {

            log.error(
                    "投诉AI分析执行异常，analysisId={}",
                    processingAnalysisId,
                    exception
            );

            markFailureSafely(
                    processingAnalysisId,
                    actorId,
                    "AI分析服务暂不可用",
                    null
            );

            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_TEXT_UNANALYZABLE,
                    "AI分析服务暂不可用，请稍后重试"
            );
        }
    }

    public AiComplaintAnalysis load(
            Long analysisId) {

        if (analysisId == null
                || analysisId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_NOT_FOUND
            );
        }

        AiComplaintAnalysis analysis = analysisMapper.selectById(analysisId);

        if (analysis == null
                || !NOT_DELETED.equals(
                analysis.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_NOT_FOUND
            );
        }

        return analysis;
    }

    /**
     * 只查询最新成功结果。
     *
     * 某次重新生成失败后，
     * 仍然返回此前最后一次成功的分析。
     */
    public AiComplaintAnalysisVO latest(
            Long complaintId) {

        AiComplaintAnalysis analysis =
                analysisMapper.selectLatestSuccess(
                        complaintId
                );

        if (analysis == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_NOT_FOUND
            );
        }

        return toVO(
                analysis
        );
    }

    public AiComplaintAnalysisVO toVO(
            AiComplaintAnalysis analysis) {

        if (analysis == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_NOT_FOUND
            );
        }

        return AiComplaintAnalysisVO
                .builder()
                .analysisId(
                        analysis.getId()
                )
                .orderId(
                        analysis.getOrderId()
                )
                .summary(
                        analysis.getSummary()
                )
                .suggestedComplaintType(
                        analysis.getSuggestedComplaintType()
                )
                .keyIssues(
                        read(
                                analysis.getKeyIssuesJson(),
                                new TypeReference<List<String>>() {
                                }
                        )
                )
                .timeline(
                        read(
                                analysis.getTimelineJson(),
                                new TypeReference<>() {
                                }
                        )
                )
                .missingEvidence(
                        read(
                                analysis.getMissingEvidenceJson(),
                                new TypeReference<List<String>>() {
                                }
                        )
                )
                .riskSignals(
                        read(
                                analysis.getRiskSignalsJson(),
                                new TypeReference<List<String>>() {
                                }
                        )
                )
                .suggestedText(
                        analysis.getSuggestedText()
                )
                .recommendedActions(
                        read(
                                analysis.getRecommendedActionsJson(),
                                new TypeReference<List<String>>() {
                                }
                        )
                )
                .confidence(
                        analysis.getConfidence()
                )
                .disclaimer(
                        analysis.getDisclaimer()
                )
                .createTime(
                        analysis.getCreateTime()
                )
                .build();
    }

    private AiComplaintGenerationClaimVO createPending(
            AiComplaintAnalysisSceneEnum scene,
            Long actorId,
            Long complaintId,
            Long orderId,
            Long schoolId,
            Long campusId,
            String requestId,
            String requestHash,
            Map<String, Object> snapshot) {

        AiComplaintAnalysis analysis =
                new AiComplaintAnalysis();

        analysis.setAnalysisNo(
                nextNo()
        );
        analysis.setSchoolId(
                schoolId
        );
        analysis.setCampusId(
                campusId
        );
        analysis.setComplaintId(
                complaintId
        );
        analysis.setOrderId(
                orderId
        );
        analysis.setDraftOwnerId(
                scene == AiComplaintAnalysisSceneEnum.DRAFT
                        ? actorId
                        : null
        );
        analysis.setRequestId(
                requestId
        );
        analysis.setRequestHash(
                requestHash
        );
        analysis.setScene(
                scene.getCode()
        );
        analysis.setAnalysisStatus(
                AiComplaintAnalysisStatusEnum
                        .PENDING
                        .getCode()
        );
        analysis.setActiveGenerationKey(
                activeGenerationKey(
                        scene,
                        actorId,
                        complaintId,
                        orderId
                )
        );
        analysis.setInputSnapshotJson(
                json(snapshot)
        );
        analysis.setModelProfileCode(
                aiProperties
                        .getComplaintAnalysis()
                        .getModelProfileCode()
        );
        analysis.setDisclaimer(
                aiProperties
                        .getComplaintAnalysis()
                        .getDisclaimer()
        );
        analysis.setVersionNo(
                nextVersionNo(
                        complaintId
                )
        );
        analysis.setCreateUser(
                actorId
        );
        analysis.setUpdateUser(
                actorId
        );
        analysis.setDeleted(
                NOT_DELETED
        );

        int rows =
                analysisMapper.insert(
                        analysis
                );

        if (rows != 1
                || analysis.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "AI投诉分析任务创建失败"
            );
        }

        return new AiComplaintGenerationClaimVO(
                analysis.getId()
        );
    }

    /**
     * 使用状态条件更新保存成功结果。
     *
     * 防止超时补偿、重复回调或并发请求覆盖已经完成的结果。
     */
    private void saveSuccess(
            Long analysisId,
            AiComplaintAnalysisOutcome outcome,
            Long actorId) {

        if (outcome == null
                || outcome.getResult() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_MODEL_RESULT_INVALID
            );
        }

        AiComplaintModelResult result =
                outcome.getResult();

        LambdaUpdateWrapper<AiComplaintAnalysis> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                AiComplaintAnalysis::getId,
                analysisId
        );
        wrapper.eq(
                AiComplaintAnalysis::getDeleted,
                NOT_DELETED
        );
        wrapper.eq(
                AiComplaintAnalysis::getAnalysisStatus,
                AiComplaintAnalysisStatusEnum
                        .PROCESSING
                        .getCode()
        );

        wrapper.set(
                AiComplaintAnalysis::getSummary,
                result.getSummary()
        );
        wrapper.set(
                AiComplaintAnalysis::getSuggestedComplaintType,
                result.getSuggestedComplaintType()
        );
        wrapper.set(
                AiComplaintAnalysis::getKeyIssuesJson,
                json(result.getKeyIssues())
        );
        wrapper.set(
                AiComplaintAnalysis::getTimelineJson,
                json(result.getTimeline())
        );
        wrapper.set(
                AiComplaintAnalysis::getMissingEvidenceJson,
                json(result.getMissingEvidence())
        );
        wrapper.set(
                AiComplaintAnalysis::getRiskSignalsJson,
                json(result.getRiskSignals())
        );
        wrapper.set(
                AiComplaintAnalysis::getSuggestedText,
                result.getSuggestedText()
        );
        wrapper.set(
                AiComplaintAnalysis::getRecommendedActionsJson,
                json(result.getRecommendedActions())
        );
        wrapper.set(
                AiComplaintAnalysis::getConfidence,
                result.getConfidence()
        );
        wrapper.set(
                AiComplaintAnalysis::getDisclaimer,
                result.getDisclaimer()
        );
        wrapper.set(
                AiComplaintAnalysis::getRagSourcesJson,
                json(outcome.getRagSources())
        );
        wrapper.set(
                AiComplaintAnalysis::getModelProfileCode,
                outcome.getModelProfileCode()
        );
        wrapper.set(
                AiComplaintAnalysis::getModelName,
                outcome.getModelName()
        );
        wrapper.set(
                AiComplaintAnalysis::getInputTokens,
                outcome.getInputTokens()
        );
        wrapper.set(
                AiComplaintAnalysis::getOutputTokens,
                outcome.getOutputTokens()
        );
        wrapper.set(
                AiComplaintAnalysis::getLatencyMs,
                outcome.getLatencyMs()
        );
        wrapper.set(
                AiComplaintAnalysis::getAnalysisStatus,
                AiComplaintAnalysisStatusEnum
                        .SUCCESS
                        .getCode()
        );
        wrapper.set(
                AiComplaintAnalysis::getActiveGenerationKey,
                null
        );
        wrapper.set(
                AiComplaintAnalysis::getFailReason,
                null
        );
        wrapper.set(
                AiComplaintAnalysis::getRawResponseExcerpt,
                null
        );
        wrapper.set(
                AiComplaintAnalysis::getUpdateUser,
                actorId
        );
        wrapper.set(
                AiComplaintAnalysis::getUpdateTime,
                LocalDateTime.now()
        );

        int rows =
                analysisMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            AiComplaintAnalysis current =
                    load(
                            analysisId
                    );

            if (AiComplaintAnalysisStatusEnum
                    .SUCCESS
                    .getCode()
                    .equals(current.getAnalysisStatus())) {
                return;
            }

            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_CONFLICT,
                    "AI分析状态已发生变化，无法保存结果"
            );
        }
    }

    private void markFailureSafely(
            Long analysisId,
            Long actorId,
            String failReason,
            String rawResponseExcerpt) {

        try {
            transactionTemplate.executeWithoutResult(
                    status -> saveFailure(
                            analysisId,
                            actorId,
                            failReason,
                            rawResponseExcerpt
                    )
            );
        } catch (Exception exception) {
            /*
             * 失败状态落库异常不能覆盖原始模型异常。
             * 通过日志和监控继续告警。
             */
            log.error(
                    "保存投诉AI分析失败状态异常，analysisId={}",
                    analysisId,
                    exception
            );
        }
    }

    /**
     * 仅允许 PROCESSING → FAILED。
     */
    private void saveFailure(
            Long analysisId,
            Long actorId,
            String failReason,
            String rawResponseExcerpt) {

        LambdaUpdateWrapper<AiComplaintAnalysis> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                AiComplaintAnalysis::getId,
                analysisId
        );
        wrapper.eq(
                AiComplaintAnalysis::getDeleted,
                NOT_DELETED
        );
        wrapper.eq(
                AiComplaintAnalysis::getAnalysisStatus,
                AiComplaintAnalysisStatusEnum
                        .PROCESSING
                        .getCode()
        );

        wrapper.set(
                AiComplaintAnalysis::getAnalysisStatus,
                AiComplaintAnalysisStatusEnum
                        .FAILED
                        .getCode()
        );
        wrapper.set(
                AiComplaintAnalysis::getActiveGenerationKey,
                null
        );
        wrapper.set(
                AiComplaintAnalysis::getFailReason,
                truncate(
                        failReason,
                        1000
                )
        );
        wrapper.set(
                AiComplaintAnalysis::getRawResponseExcerpt,
                truncate(
                        rawResponseExcerpt,
                        4000
                )
        );
        wrapper.set(
                AiComplaintAnalysis::getUpdateUser,
                actorId
        );
        wrapper.set(
                AiComplaintAnalysis::getUpdateTime,
                LocalDateTime.now()
        );

        int rows =
                analysisMapper.update(
                        null,
                        wrapper
                );

        if (rows == 1) {
            return;
        }

        AiComplaintAnalysis current =
                load(
                        analysisId
                );

        /*
         * 已经由其他请求完成时，不再覆盖最终状态。
         */
        if (AiComplaintAnalysisStatusEnum
                .SUCCESS
                .getCode()
                .equals(current.getAnalysisStatus())
                || AiComplaintAnalysisStatusEnum
                .FAILED
                .getCode()
                .equals(current.getAnalysisStatus())) {
            return;
        }

        throw new BusinessException(
                ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_CONFLICT,
                "AI分析失败状态保存冲突"
        );
    }

    private Map<String, Object> canonicalRequestSnapshot(
            AiComplaintAnalysisSceneEnum scene,
            Long actorId,
            Long complaintId,
            Long orderId,
            String requestId,
            Map<String, Object> source) {

        /*
         * TreeMap 保证字段顺序稳定，
         * 避免同一请求因为 Map 顺序不同而生成不同 SHA-256。
         */
        Map<String, Object> result =
                new TreeMap<>();

        if (source != null) {
            result.putAll(
                    source
            );
        }

        result.put(
                "scene",
                scene.getCode()
        );
        result.put(
                "actorId",
                actorId
        );
        result.put(
                "complaintId",
                complaintId
        );
        result.put(
                "orderId",
                orderId
        );
        result.put(
                "requestId",
                requestId
        );

        return result;
    }

    private String buildIdempotentKey(
            AiComplaintAnalysisSceneEnum scene,
            Long actorId,
            Long orderId,
            String requestId) {

        return "AI_COMPLAINT:"
                + scene.getCode()
                + ":"
                + actorId
                + ":"
                + orderId
                + ":"
                + requestId;
    }

    private Integer nextVersionNo(
            Long complaintId) {

        if (complaintId == null) {
            return 1;
        }

        Integer maxVersion =
                analysisMapper.selectMaxVersion(
                        complaintId
                );

        return maxVersion == null
                ? 1
                : maxVersion + 1;
    }

    private Integer bizType(
            AiComplaintAnalysisSceneEnum scene) {

        return switch (scene) {
            case DRAFT ->
                    IdempotentBizTypeEnum
                            .AI_COMPLAINT_DRAFT_ANALYZE
                            .getCode();

            case ADMIN ->
                    IdempotentBizTypeEnum
                            .AI_COMPLAINT_ANALYSIS_GENERATE
                            .getCode();

            case REGENERATE ->
                    IdempotentBizTypeEnum
                            .AI_COMPLAINT_ANALYSIS_REGENERATE
                            .getCode();
        };
    }

    private String activeGenerationKey(
            AiComplaintAnalysisSceneEnum scene,
            Long actorId,
            Long complaintId,
            Long orderId) {

        if (scene
                == AiComplaintAnalysisSceneEnum.DRAFT) {

            return "DRAFT:"
                    + actorId
                    + ":"
                    + orderId;
        }

        return "COMPLAINT:"
                + complaintId;
    }

    private long processingTimeoutSeconds() {

        Integer configured =
                aiProperties
                        .getComplaintAnalysis()
                        .getProcessingTimeoutSeconds();

        return configured == null
                || configured < 1
                ? 180L
                : configured.longValue();
    }

    private void validateExecuteParameters(
            AiComplaintAnalysisSceneEnum scene,
            Long actorId,
            Long orderId,
            Long schoolId,
            Long campusId,
            String requestId,
            Supplier<AiComplaintAnalysisContext> contextSupplier) {

        if (scene == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "AI分析场景不能为空"
            );
        }

        if (actorId == null || actorId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED
            );
        }

        if (orderId == null || orderId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "orderId不合法"
            );
        }

        if (schoolId == null || schoolId <= 0
                || campusId == null || campusId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "学校或校区信息不合法"
            );
        }

        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        String normalized =
                requestId.trim();

        if (normalized.length() < 8
                || normalized.length() > 64) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度必须在8到64位之间"
            );
        }

        if (contextSupplier == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "AI分析上下文构造器不能为空"
            );
        }
    }

    private String nextNo() {

        return "AICA"
                + LocalDateTime.now()
                .format(
                        DateTimeFormatter.ofPattern(
                                "yyyyMMddHHmmssSSS"
                        )
                )
                + ThreadLocalRandom
                .current()
                .nextInt(
                        1000,
                        10000
                );
    }

    private String json(
            Object value) {

        try {
            return objectMapper.writeValueAsString(
                    value
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "AI投诉分析数据序列化失败"
            );
        }
    }

    private String sha256(
            String value) {

        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest
                                    .getInstance("SHA-256")
                                    .digest(
                                            value.getBytes(
                                                    StandardCharsets.UTF_8
                                            )
                                    )
                    );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要计算失败"
            );
        }
    }

    /**
     * 当前 VO 中这些 JSON 字段均为数组。
     * 数据库旧记录为空时按空数组处理。
     */
    private <T> T read(
            String json,
            TypeReference<T> type) {

        try {
            String source =
                    StringUtils.hasText(json)
                            ? json
                            : "[]";

            return objectMapper.readValue(
                    source,
                    type
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_MODEL_RESULT_INVALID
            );
        }
    }

    private String truncate(
            String value,
            int maxLength) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        String normalized =
                value.trim();

        return normalized.length() <= maxLength
                ? normalized
                : normalized.substring(
                0,
                maxLength
        );
    }
}