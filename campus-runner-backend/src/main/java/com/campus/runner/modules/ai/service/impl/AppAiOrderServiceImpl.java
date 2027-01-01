package com.campus.runner.modules.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.dto.AiOrderClarifyRequest;
import com.campus.runner.modules.ai.dto.AiOrderConfirmRequest;
import com.campus.runner.modules.ai.dto.AiOrderDraftContext;
import com.campus.runner.modules.ai.dto.AiOrderDraftParseRequest;
import com.campus.runner.modules.ai.dto.AiRequestIdBody;
import com.campus.runner.modules.ai.entity.AiOrderDraft;
import com.campus.runner.modules.ai.enums.AiOrderDraftStatusEnum;
import com.campus.runner.modules.ai.enums.AiOrderErrorCode;
import com.campus.runner.modules.ai.mapper.AiOrderDraftMapper;
import com.campus.runner.modules.ai.service.AppAiOrderService;
import com.campus.runner.modules.ai.support.AiOrderContentSafetyService;
import com.campus.runner.modules.ai.support.AiOrderDraftParseOrchestrator;
import com.campus.runner.modules.ai.support.AiOrderIntentModelResult;
import com.campus.runner.modules.ai.support.AiOrderParseOutcome;
import com.campus.runner.modules.ai.support.AiOrderResolution;
import com.campus.runner.modules.ai.support.AiOrderRiskGuard;
import com.campus.runner.modules.ai.support.AiOrderSlotResolver;
import com.campus.runner.modules.ai.vo.AiOrderDraftClaimVO;
import com.campus.runner.modules.ai.vo.AiOrderDraftVO;
import com.campus.runner.modules.ai.vo.AiOrderSlotVO;
import com.campus.runner.modules.eta.dto.EtaEstimateDTO;
import com.campus.runner.modules.eta.service.AppEtaService;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.dto.OrderCreateDTO;
import com.campus.runner.modules.order.service.AppOrderService;
import com.campus.runner.modules.order.vo.OrderCreateVO;
import com.campus.runner.modules.pricing.dto.PriceQuoteCreateDTO;
import com.campus.runner.modules.pricing.entity.PriceQuote;
import com.campus.runner.modules.pricing.enums.PriceQuoteStatusEnum;
import com.campus.runner.modules.pricing.mapper.PriceQuoteMapper;
import com.campus.runner.modules.pricing.service.AppPricingService;
import com.campus.runner.modules.pricing.vo.PriceQuoteVO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Supplier;

/**
 * P15 自然语言智能下单 Service。
 *
 * 核心设计：
 * 1. Header Idempotency-Key 与 requestId 统一为一个 canonicalRequestId。
 * 2. requestHash 使用深度规范化后的业务快照，避免 Map 顺序造成误冲突。
 * 3. parse/clarify 的 LLM 调用处于数据库事务之外。
 * 4. processing_token + version + 状态条件更新控制并发。
 * 5. quote 在生成报价前不持有草稿行锁，最终通过 version CAS 绑定。
 * 6. confirm 在一个短业务事务中完成：锁草稿、校验报价、创建订单、确认草稿。
 * 7. 报价后 finalOverrides 只允许修改不影响价格和 ETA 的字段。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppAiOrderServiceImpl
        implements AppAiOrderService {

    private static final Long NOT_DELETED = 0L;

    private static final long PROCESSING_RECOVER_SECONDS = 180L;

    private static final int REQUEST_ID_MIN_LENGTH = 8;

    private static final int REQUEST_ID_MAX_LENGTH = 64;

    private static final int PARSE_TEXT_MIN_LENGTH = 2;

    private static final int PARSE_TEXT_MAX_LENGTH = 2000;

    private static final int CLARIFY_TEXT_MAX_LENGTH = 1000;

    /**
     * 报价生成后仍允许修改、但不会影响报价和 ETA 的字段。
     *
     * categoryId、pickupLocationId、deliveryLocationId、weightKg、
     * expectDeliveryTime 等字段禁止在 confirm 阶段覆盖。
     */
    private static final Set<String> FINAL_OVERRIDE_FIELDS =
            Set.of(
                    "pickupAddressDetail",
                    "pickupCode",
                    "deliveryAddressDetail",
                    "contactName",
                    "contactPhone",
                    "itemDescription",
                    "orderRemark"
            );

    private final AiOrderDraftMapper draftMapper;
    private final SysUserMapper userMapper;
    private final PriceQuoteMapper priceQuoteMapper;
    private final IdempotentService idempotentService;
    private final TransactionTemplate transactionTemplate;
    private final AiOrderDraftParseOrchestrator parseOrchestrator;
    private final AiOrderContentSafetyService contentSafetyService;
    private final AiOrderSlotResolver slotResolver;
    private final AiOrderRiskGuard riskGuard;
    private final AppPricingService pricingService;
    private final AppEtaService etaService;
    private final AppOrderService orderService;
    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    // =========================================================
    // 1. 解析自然语言
    // =========================================================

    @Override
    public AiOrderDraftVO parse(
            String canonicalRequestId,
            AiOrderDraftParseRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        Long userId = currentUserId();
        SysUser user = enabledUser(userId);

        String requestId =
                normalizeRequestId(
                        canonicalRequestId
                );

        String text =
                normalizeText(
                        request.getText(),
                        PARSE_TEXT_MIN_LENGTH,
                        PARSE_TEXT_MAX_LENGTH,
                        "下单描述"
                );

        request.setRequestId(requestId);
        request.setText(text);

        contentSafetyService.validate(text);
        validateContext(request.getContext(), user);

        Map<String, Object> context = canonicalMap(contextMap(request.getContext()));

        Map<String, Object> hashFields = new TreeMap<>();

        hashFields.put(
                "operation",
                "PARSE"
        );
        hashFields.put(
                "userId",
                userId
        );
        hashFields.put(
                "requestId",
                requestId
        );
        hashFields.put(
                "textHash",
                sha256(text)
        );
        hashFields.put(
                "context",
                context
        );

        String requestHash =
                requestHash(hashFields);

        AiOrderDraftClaimVO claim =
                transactionTemplate.execute(
                        status -> executeIdempotent(
                                "PARSE",
                                requestId,
                                IdempotentBizTypeEnum
                                        .AI_ORDER_DRAFT_PARSE
                                        .getCode(),
                                null,
                                requestHash,
                                now().plusHours(2),
                                userId,
                                AiOrderDraftClaimVO.class,
                                () -> createParsingDraft(
                                        user,
                                        requestId,
                                        text,
                                        requestHash,
                                        context
                                )
                        )
                );

        validateClaim(claim);

        AiOrderDraft draft =
                requireOwned(
                        claim.getDraftId(),
                        userId
                );

        /*
         * 幂等重放：
         * 已经完成或失败时直接返回当前草稿，不重复调用模型。
         */
        if (!AiOrderDraftStatusEnum
                .PARSING
                .getCode()
                .equals(draft.getDraftStatus())) {

            return toVO(draft);
        }

        String processingToken =
                processingToken(
                        "PARSE",
                        userId,
                        draft.getId(),
                        requestId,
                        "RUNNING"
                );

        int claimRows =
                draftMapper.claimParseProcessing(
                        draft.getId(),
                        userId,
                        AiOrderDraftStatusEnum
                                .PARSING
                                .getCode(),
                        processingToken,
                        now().minusSeconds(
                                PROCESSING_RECOVER_SECONDS
                        )
                );

        if (claimRows != 1) {
            AiOrderDraft current =
                    requireOwned(
                            draft.getId(),
                            userId
                    );

            if (!AiOrderDraftStatusEnum
                    .PARSING
                    .getCode()
                    .equals(current.getDraftStatus())) {

                return toVO(current);
            }

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "智能下单草稿正在解析，请勿重复提交"
            );
        }

        /*
         * 模型调用位于数据库事务之外。
         */
        try {
            AiOrderParseOutcome outcome =
                    parseOrchestrator.parse(
                            text,
                            context,
                            null
                    );

            AiOrderResolution resolution =
                    slotResolver.resolve(
                            user,
                            outcome.getSemantic(),
                            context,
                            Map.of()
                    );

            transactionTemplate.executeWithoutResult(
                    status -> completeParse(
                            draft.getId(),
                            userId,
                            processingToken,
                            outcome,
                            resolution
                    )
            );

            return toVO(
                    requireOwned(
                            draft.getId(),
                            userId
                    )
            );
        } catch (RuntimeException exception) {
            markParsingFailureSafely(
                    draft.getId(),
                    userId,
                    processingToken,
                    exception
            );

            throw exception;
        }
    }

    // =========================================================
    // 2. 查询草稿
    // =========================================================

    @Override
    public AiOrderDraftVO getDraft(Long draftId) {

        Long userId = currentUserId();

        AiOrderDraft draft =
                transactionTemplate.execute(
                        status -> {
                            AiOrderDraft locked =
                                    requireOwnedForUpdate(
                                            draftId,
                                            userId
                                    );

                            return expireIfNecessaryLocked(
                                    locked,
                                    userId
                            );
                        }
                );

        if (draft == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "智能下单草稿不存在"
            );
        }

        return toVO(draft);
    }

    // =========================================================
    // 3. 澄清草稿
    // =========================================================

    @Override
    public AiOrderDraftVO clarify(
            Long draftId,
            String canonicalRequestId,
            AiOrderClarifyRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        Long userId = currentUserId();
        SysUser user = enabledUser(userId);

        String requestId =
                normalizeRequestId(
                        canonicalRequestId
                );

        String answer =
                normalizeText(
                        request.getAnswer(),
                        1,
                        CLARIFY_TEXT_MAX_LENGTH,
                        "澄清内容"
                );

        request.setRequestId(requestId);
        request.setAnswer(answer);

        contentSafetyService.validate(answer);
        slotResolver.validateOverrides(request.getSlotOverrides());

        Map<String, Object> overrides =
                canonicalMap(
                        request.getSlotOverrides()
                );

        Map<String, Object> hashFields =
                new TreeMap<>();

        hashFields.put(
                "operation",
                "CLARIFY"
        );
        hashFields.put(
                "draftId",
                draftId
        );
        hashFields.put(
                "userId",
                userId
        );
        hashFields.put(
                "requestId",
                requestId
        );
        hashFields.put(
                "answerHash",
                sha256(answer)
        );
        hashFields.put(
                "slotOverrides",
                overrides
        );
        hashFields.put(
                "version",
                request.getVersion()
        );

        String claimToken =
                processingToken(
                        "CLARIFY",
                        userId,
                        draftId,
                        requestId,
                        "CLAIM"
                );

        String runningToken =
                processingToken(
                        "CLARIFY",
                        userId,
                        draftId,
                        requestId,
                        "RUNNING"
                );

        AiOrderDraftClaimVO claim =
                transactionTemplate.execute(
                        status -> executeIdempotent(
                                "CLARIFY",
                                requestId,
                                IdempotentBizTypeEnum
                                        .AI_ORDER_DRAFT_CLARIFY
                                        .getCode(),
                                draftId,
                                requestHash(hashFields),
                                now().plusHours(2),
                                userId,
                                AiOrderDraftClaimVO.class,
                                () -> claimClarification(
                                        draftId,
                                        userId,
                                        request.getVersion(),
                                        claimToken
                                )
                        )
                );

        validateClaim(claim);

        AiOrderDraft current =
                requireOwned(claim.getDraftId(), userId);

        /*
         * 相同幂等请求已经执行完成。
         */
        if (current.getProcessingToken() == null) {
            return toVO(current);
        }

        if (!Objects.equals(
                current.getProcessingToken(),
                claimToken)) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "智能下单草稿正在处理中，请勿重复提交"
            );
        }

        int startRows =
                draftMapper.startClarification(
                        draftId,
                        userId,
                        claimToken,
                        runningToken
                );

        if (startRows != 1) {
            current =
                    requireOwned(
                            draftId,
                            userId
                    );

            if (current.getProcessingToken() == null) {
                return toVO(current);
            }

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "智能下单草稿正在处理中，请勿重复提交"
            );
        }

        current =
                requireOwned(
                        draftId,
                        userId
                );

        /*
         * 模型调用位于数据库事务之外。
         */
        try {
            AiOrderIntentModelResult previous =
                    read(
                            current.getSemanticJson(),
                            AiOrderIntentModelResult.class
                    );

            Map<String, Object> context =
                    readMap(
                            current.getContextJson()
                    );

            AiOrderParseOutcome outcome =
                    parseOrchestrator.parse(
                            answer,
                            context,
                            previous
                    );

            AiOrderIntentModelResult merged =
                    merge(
                            previous,
                            outcome.getSemantic()
                    );

            Map<String, Object> effectiveOverrides =
                    retainedOverrides(
                            current,
                            overrides
                    );

            AiOrderResolution resolution =
                    slotResolver.resolve(
                            user,
                            merged,
                            context,
                            effectiveOverrides
                    );

            transactionTemplate.executeWithoutResult(
                    status -> completeClarification(
                            draftId,
                            userId,
                            request,
                            runningToken,
                            outcome,
                            merged,
                            resolution,
                            overrides
                    )
            );

            return toVO(
                    requireOwned(
                            draftId,
                            userId
                    )
            );
        } catch (RuntimeException exception) {
            releaseProcessingSafely(
                    draftId,
                    userId,
                    runningToken
            );

            throw exception;
        }
    }

    // =========================================================
    // 4. 草稿报价
    // =========================================================

    @Override
    public PriceQuoteVO quote(
            Long draftId,
            String canonicalRequestId,
            AiRequestIdBody request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        Long userId = currentUserId();

        String requestId =
                normalizeRequestId(
                        canonicalRequestId
                );

        request.setRequestId(requestId);

        /*
         * 先读取快照，不持有行锁执行 ETA 和定价。
         */
        AiOrderDraft snapshot =
                requireOwned(
                        draftId,
                        userId
                );

        assertNotExpired(snapshot);

        if (!AiOrderDraftStatusEnum.canQuote(
                snapshot.getDraftStatus())) {

            throw new BusinessException(
                    AiOrderErrorCode.DRAFT_INCOMPLETE
            );
        }

        Map<String, Object> normalized =
                readMap(
                        snapshot.getNormalizedOrderJson()
                );

        List<String> missing =
                readList(
                        snapshot.getMissingSlotsJson(),
                        new TypeReference<List<String>>() {
                        }
                );

        if (!missing.isEmpty()) {
            throw new BusinessException(
                    AiOrderErrorCode.DRAFT_INCOMPLETE
            );
        }

        Map<String, Object> hashFields =
                new TreeMap<>();

        hashFields.put(
                "operation",
                "QUOTE"
        );
        hashFields.put(
                "draftId",
                draftId
        );
        hashFields.put(
                "userId",
                userId
        );
        hashFields.put(
                "requestId",
                requestId
        );
        hashFields.put(
                "draftVersion",
                snapshot.getVersion()
        );
        hashFields.put(
                "normalizedOrder",
                normalized
        );

        return executeIdempotent(
                "QUOTE",
                requestId,
                IdempotentBizTypeEnum
                        .AI_ORDER_DRAFT_QUOTE
                        .getCode(),
                draftId,
                requestHash(hashFields),
                now().plusHours(2),
                userId,
                PriceQuoteVO.class,
                () -> doQuote(
                        draftId,
                        userId,
                        requestId,
                        snapshot.getVersion(),
                        normalized
                )
        );
    }

    // =========================================================
    // 5. 确认下单
    // =========================================================

    @Override
    public OrderCreateVO confirm(
            Long draftId,
            String canonicalRequestId,
            AiOrderConfirmRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        if (!Boolean.TRUE.equals(
                request.getConfirm())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "confirm必须为true"
            );
        }

        Long userId = currentUserId();

        String requestId =
                normalizeRequestId(
                        canonicalRequestId
                );

        request.setRequestId(requestId);

        Map<String, Object> finalOverrides =
                sanitizeFinalOverrides(
                        request.getFinalOverrides()
                );

        Map<String, Object> hashFields =
                new TreeMap<>();

        hashFields.put(
                "operation",
                "CONFIRM"
        );
        hashFields.put(
                "draftId",
                draftId
        );
        hashFields.put(
                "userId",
                userId
        );
        hashFields.put(
                "requestId",
                requestId
        );
        hashFields.put(
                "draftVersion",
                request.getDraftVersion()
        );
        hashFields.put(
                "quoteId",
                request.getQuoteId()
        );
        hashFields.put(
                "confirm",
                Boolean.TRUE
        );
        hashFields.put(
                "finalOverrides",
                finalOverrides
        );

        return executeIdempotent(
                "CONFIRM",
                requestId,
                IdempotentBizTypeEnum
                        .AI_ORDER_DRAFT_CONFIRM
                        .getCode(),
                draftId,
                requestHash(hashFields),
                null,
                userId,
                OrderCreateVO.class,
                () -> {
                    /*
                     * 风险检查在锁草稿之前执行，减少行锁持有时间。
                     * AppOrderService.createOrder 仍应保留最终风控与业务校验。
                     */
                    riskGuard.assertOrderAllowed(userId);

                    OrderCreateVO result =
                            transactionTemplate.execute(
                                    status -> doConfirmTransactional(
                                            draftId,
                                            userId,
                                            request,
                                            finalOverrides
                                    )
                            );

                    if (result == null) {
                        throw new BusinessException(
                                ErrorCodeEnum.SYSTEM_ERROR,
                                "智能下单确认结果为空"
                        );
                    }

                    return result;
                }
        );
    }

    // =========================================================
    // 6. 删除草稿
    // =========================================================

    @Override
    public Boolean delete(
            Long draftId) {

        Long userId = currentUserId();

        Boolean result =
                transactionTemplate.execute(
                        status -> {
                            AiOrderDraft draft =
                                    draftMapper
                                            .selectOwnedIncludingDeletedForUpdate(
                                                    draftId,
                                                    userId
                                            );

                            if (draft == null
                                    || isDeleted(
                                    draft.getDeleted())) {

                                return Boolean.TRUE;
                            }

                            if (!AiOrderDraftStatusEnum.canDelete(
                                    draft.getDraftStatus())) {

                                throw new BusinessException(
                                        ErrorCodeEnum.PARAM_ERROR,
                                        "当前草稿状态不允许删除"
                                );
                            }

                            cancelValidQuote(
                                    draft.getQuoteId(),
                                    userId
                            );

                            int rows =
                                    draftMapper.logicalDeleteOwned(
                                            draftId,
                                            userId,
                                            draft.getVersion(),
                                            now()
                                    );

                            if (rows != 1) {
                                throw new BusinessException(
                                        AiOrderErrorCode
                                                .DRAFT_VERSION_CONFLICT
                                );
                            }

                            return Boolean.TRUE;
                        }
                );

        return Boolean.TRUE.equals(result);
    }

    // =========================================================
    // parse 内部方法
    // =========================================================

    private AiOrderDraftClaimVO createParsingDraft(
            SysUser user,
            String requestId,
            String text,
            String requestHash,
            Map<String, Object> context) {

        AiOrderDraft draft =
                new AiOrderDraft();

        draft.setDraftNo(
                nextDraftNo()
        );
        draft.setSchoolId(
                user.getSchoolId()
        );
        draft.setCampusId(
                user.getCampusId()
        );
        draft.setUserId(
                user.getId()
        );
        draft.setRequestId(
                requestId
        );
        draft.setRequestHash(
                requestHash
        );
        draft.setIdempotencyKey(
                requestId
        );
        draft.setOriginalText(
                text
        );
        draft.setContextJson(
                json(context)
        );
        draft.setDraftStatus(
                AiOrderDraftStatusEnum
                        .PARSING
                        .getCode()
        );
        draft.setClarificationHistoryJson(
                "[]"
        );
        draft.setExpiresAt(
                now().plusMinutes(
                        draftExpireMinutes()
                )
        );
        draft.setModelProfileCode(
                aiProperties
                        .getOrderDraft()
                        .getModelProfileCode()
        );
        draft.setVersion(
                0L
        );
        draft.setCreateUser(
                user.getId()
        );
        draft.setUpdateUser(
                user.getId()
        );
        draft.setDeleted(
                NOT_DELETED
        );

        int rows =
                draftMapper.insert(
                        draft
                );

        if (rows != 1
                || draft.getId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "智能下单草稿创建失败"
            );
        }

        return new AiOrderDraftClaimVO(
                draft.getId()
        );
    }

    private void completeParse(
            Long draftId,
            Long userId,
            String processingToken,
            AiOrderParseOutcome outcome,
            AiOrderResolution resolution) {

        AiOrderDraft draft =
                draftMapper.selectOwnedForUpdate(
                        draftId,
                        userId
                );

        if (draft == null
                || !AiOrderDraftStatusEnum
                .PARSING
                .getCode()
                .equals(draft.getDraftStatus())
                || !Objects.equals(
                processingToken,
                draft.getProcessingToken())) {

            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }

        applyResult(
                draft,
                outcome,
                outcome.getSemantic(),
                resolution
        );

        draft.setProcessingToken(
                null
        );
        draft.setVersion(
                nextVersion(
                        draft.getVersion()
                )
        );
        draft.setUpdateUser(
                userId
        );
        draft.setUpdateTime(
                now()
        );

        int rows =
                draftMapper.updateById(
                        draft
                );

        if (rows != 1) {
            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }
    }

    private void markParsingFailureSafely(
            Long draftId,
            Long userId,
            String processingToken,
            RuntimeException originalException) {

        try {
            transactionTemplate.executeWithoutResult(
                    status -> failParsing(
                            draftId,
                            userId,
                            processingToken
                    )
            );
        } catch (Exception saveException) {
            /*
             * 失败状态落库异常不能覆盖原始模型异常。
             */
            log.error(
                    "保存智能下单解析失败状态异常，draftId={}",
                    draftId,
                    saveException
            );
        }

        log.warn(
                "智能下单解析失败，draftId={}, exceptionType={}",
                draftId,
                originalException
                        .getClass()
                        .getSimpleName()
        );
    }

    private void failParsing(
            Long draftId,
            Long userId,
            String processingToken) {

        AiOrderDraft draft =
                draftMapper.selectOwnedForUpdate(
                        draftId,
                        userId
                );

        if (draft == null
                || !AiOrderDraftStatusEnum
                .PARSING
                .getCode()
                .equals(draft.getDraftStatus())
                || !Objects.equals(
                processingToken,
                draft.getProcessingToken())) {

            return;
        }

        draft.setDraftStatus(
                AiOrderDraftStatusEnum
                        .FAILED
                        .getCode()
        );
        draft.setFailReason(
                "AI order intent parsing failed"
        );
        draft.setVersion(
                nextVersion(
                        draft.getVersion()
                )
        );
        draft.setProcessingToken(
                null
        );
        draft.setUpdateUser(
                userId
        );
        draft.setUpdateTime(
                now()
        );

        int rows =
                draftMapper.updateById(
                        draft
                );

        if (rows != 1) {
            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }
    }

    // =========================================================
    // clarify 内部方法
    // =========================================================

    private AiOrderDraftClaimVO claimClarification(
            Long draftId,
            Long userId,
            Long version,
            String claimToken) {

        AiOrderDraft draft =
                requireOwned(
                        draftId,
                        userId
                );

        assertNotExpired(draft);

        if (!AiOrderDraftStatusEnum.canClarify(
                draft.getDraftStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "当前草稿状态不允许澄清"
            );
        }

        if (!Objects.equals(
                draft.getVersion(),
                version)) {

            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }

        int rows =
                draftMapper.claimClarification(
                        draftId,
                        userId,
                        version,
                        AiOrderDraftStatusEnum
                                .NEED_CLARIFICATION
                                .getCode(),
                        AiOrderDraftStatusEnum
                                .READY_FOR_QUOTE
                                .getCode(),
                        AiOrderDraftStatusEnum
                                .QUOTED
                                .getCode(),
                        claimToken,
                        now().minusSeconds(
                                PROCESSING_RECOVER_SECONDS
                        )
                );

        if (rows != 1) {
            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }

        return new AiOrderDraftClaimVO(
                draftId
        );
    }

    private void completeClarification(
            Long draftId,
            Long userId,
            AiOrderClarifyRequest request,
            String processingToken,
            AiOrderParseOutcome outcome,
            AiOrderIntentModelResult semantic,
            AiOrderResolution resolution,
            Map<String, Object> normalizedOverrides) {

        AiOrderDraft draft =
                draftMapper.selectOwnedForUpdate(
                        draftId,
                        userId
                );

        if (draft == null
                || !Objects.equals(
                draft.getVersion(),
                request.getVersion())
                || !Objects.equals(
                draft.getProcessingToken(),
                processingToken)) {

            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }

        cancelValidQuote(
                draft.getQuoteId(),
                userId
        );

        appendHistory(
                draft,
                request.getAnswer(),
                normalizedOverrides
        );

        applyResult(
                draft,
                outcome,
                semantic,
                resolution
        );

        draft.setQuoteId(
                null
        );
        draft.setProcessingToken(
                null
        );
        draft.setVersion(
                nextVersion(
                        draft.getVersion()
                )
        );
        draft.setUpdateUser(
                userId
        );
        draft.setUpdateTime(
                now()
        );

        int rows =
                draftMapper.updateById(
                        draft
                );

        if (rows != 1) {
            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }
    }

    private void releaseProcessingSafely(
            Long draftId,
            Long userId,
            String token) {

        try {
            draftMapper.releaseProcessing(
                    draftId,
                    userId,
                    token
            );
        } catch (Exception exception) {
            log.error(
                    "释放智能下单 processingToken 失败，draftId={}",
                    draftId,
                    exception
            );
        }
    }

    private Map<String, Object> retainedOverrides(
            AiOrderDraft draft,
            Map<String, Object> requestedOverrides) {

        Map<String, Object> retained =
                new LinkedHashMap<>(
                        readMap(
                                draft.getNormalizedOrderJson()
                        )
                );

        retained.keySet()
                .retainAll(
                        AiOrderSlotResolver
                                .OVERRIDE_FIELDS
                );

        if (requestedOverrides != null) {
            retained.putAll(
                    requestedOverrides
            );
        }

        return retained;
    }

    // =========================================================
    // quote 内部方法
    // =========================================================

    private PriceQuoteVO doQuote(
            Long draftId,
            Long userId,
            String requestId,
            Long expectedVersion,
            Map<String, Object> normalized) {

        /*
         * ETA 和定价在持有 ai_order_draft 行锁之前完成。
         */
        validateEta(
                normalized,
                draftId,
                requestId
        );

        PriceQuoteCreateDTO dto =
                new PriceQuoteCreateDTO();

        dto.setRequestId(
                derivedRequestId(
                        "AIQ",
                        requestId,
                        draftId
                )
        );
        dto.setOrderDraftId(
                draftId
        );
        dto.setCategoryId(
                longValue(
                        normalized,
                        "categoryId"
                )
        );
        dto.setPickupLocationId(
                longValue(
                        normalized,
                        "pickupLocationId"
                )
        );
        dto.setDeliveryLocationId(
                longValue(
                        normalized,
                        "deliveryLocationId"
                )
        );
        dto.setWeightKg(
                decimalValue(
                        normalized,
                        "weightKg"
                )
        );
        dto.setExpectDeliveryTime(
                timeValue(
                        normalized,
                        "expectDeliveryTime"
                )
        );

        PriceQuoteVO quote =
                pricingService.createPriceQuote(
                        dto
                );

        if (quote == null
                || quote.getId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "智能下单报价创建失败"
            );
        }

        try {
            transactionTemplate.executeWithoutResult(
                    status -> bindQuote(
                            draftId,
                            userId,
                            expectedVersion,
                            quote.getId()
                    )
            );
        } catch (RuntimeException exception) {
            /*
             * 草稿 CAS 失败时，撤销刚创建但尚未绑定的报价。
             */
            cancelValidQuoteSafely(
                    quote.getId(),
                    userId
            );

            throw exception;
        }

        return quote;
    }

    private void bindQuote(
            Long draftId,
            Long userId,
            Long expectedVersion,
            Long newQuoteId) {

        AiOrderDraft locked =
                requireOwnedForUpdate(
                        draftId,
                        userId
                );

        assertNotExpired(locked);

        if (!Objects.equals(
                expectedVersion,
                locked.getVersion())) {

            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }

        if (!AiOrderDraftStatusEnum.canQuote(
                locked.getDraftStatus())) {

            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_INCOMPLETE
            );
        }

        List<String> missing =
                readList(
                        locked.getMissingSlotsJson(),
                        new TypeReference<List<String>>() {
                        }
                );

        if (!missing.isEmpty()) {
            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_INCOMPLETE
            );
        }

        cancelValidQuote(
                locked.getQuoteId(),
                userId
        );

        int rows =
                draftMapper.bindQuoteByVersion(
                        draftId,
                        userId,
                        expectedVersion,
                        AiOrderDraftStatusEnum
                                .READY_FOR_QUOTE
                                .getCode(),
                        AiOrderDraftStatusEnum
                                .QUOTED
                                .getCode(),
                        newQuoteId,
                        now()
                );

        if (rows != 1) {
            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }
    }

    // =========================================================
    // confirm 内部方法
    // =========================================================

    private OrderCreateVO doConfirmTransactional(
            Long draftId,
            Long userId,
            AiOrderConfirmRequest request,
            Map<String, Object> finalOverrides) {

        AiOrderDraft draft =
                requireOwnedForUpdate(
                        draftId,
                        userId
                );

        assertNotExpired(draft);

        if (!Objects.equals(
                draft.getVersion(),
                request.getDraftVersion())) {

            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }

        if (!AiOrderDraftStatusEnum.canConfirm(
                draft.getDraftStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "草稿尚未完成报价"
            );
        }

        if (!Objects.equals(
                draft.getQuoteId(),
                request.getQuoteId())) {

            throw new BusinessException(
                    AiOrderErrorCode.QUOTE_EXPIRED
            );
        }

        PriceQuote quote =
                priceQuoteMapper.selectById(
                        request.getQuoteId()
                );

        validateUsableQuote(
                quote,
                userId,
                draftId
        );

        Map<String, Object> normalized =
                new LinkedHashMap<>(
                        readMap(
                                draft.getNormalizedOrderJson()
                        )
                );

        normalized.putAll(
                finalOverrides
        );

        assertQuoteMatchesNormalized(
                quote,
                normalized
        );

        OrderCreateDTO dto =
                toOrderCreateDTO(
                        normalized,
                        quote,
                        request.getRequestId()
                );

        /*
         * AppOrderService.createOrder 应加入当前事务，
         * 并负责：
         * 1. 订单幂等；
         * 2. 再次校验报价与订单字段一致；
         * 3. 原子标记报价 USED；
         * 4. 创建订单、资金记录、状态日志和 Outbox。
         */
        OrderCreateVO order =
                orderService.createOrder(
                        dto
                );

        if (order == null
                || order.getOrderId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "正式订单创建失败"
            );
        }

        int rows =
                draftMapper.markConfirmedByVersion(
                        draftId,
                        userId,
                        request.getDraftVersion(),
                        AiOrderDraftStatusEnum
                                .QUOTED
                                .getCode(),
                        AiOrderDraftStatusEnum
                                .CONFIRMED
                                .getCode(),
                        request.getQuoteId(),
                        order.getOrderId(),
                        now()
                );

        if (rows != 1) {
            /*
             * 当前方法位于同一事务中：
             * CAS 失败会抛异常并回滚订单创建及报价消费。
             */
            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }

        return order;
    }

    private Map<String, Object> sanitizeFinalOverrides(
            Map<String, Object> source) {

        if (source == null
                || source.isEmpty()) {

            return new LinkedHashMap<>();
        }

        for (String key : source.keySet()) {
            if (!FINAL_OVERRIDE_FIELDS.contains(key)) {
                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "报价后不允许修改字段："
                                + key
                                + "，请重新澄清并获取报价"
                );
            }
        }

        Map<String, Object> sanitized =
                slotResolver.sanitizeFinalOverrides(
                        source
                );

        Map<String, Object> result =
                canonicalMap(
                        sanitized
                );

        for (String key : result.keySet()) {
            if (!FINAL_OVERRIDE_FIELDS.contains(key)) {
                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "最终覆盖字段不合法："
                                + key
                );
            }
        }

        return result;
    }

    private void validateUsableQuote(
            PriceQuote quote,
            Long userId,
            Long draftId) {

        if (quote == null
                || !Objects.equals(
                quote.getUserId(),
                userId)
                || !Objects.equals(
                quote.getOrderDraftId(),
                draftId)
                || !PriceQuoteStatusEnum
                .VALID
                .getCode()
                .equals(quote.getStatus())
                || quote.getUsedOrderId() != null
                || quote.getExpiresAt() == null
                || !quote.getExpiresAt()
                .isAfter(now())) {

            throw new BusinessException(
                    AiOrderErrorCode.QUOTE_EXPIRED
            );
        }
    }

    /**
     * Service 层提前校验报价字段。
     * AppOrderService 仍必须保留最终一致性校验，不能只依赖这里。
     */
    private void assertQuoteMatchesNormalized(
            PriceQuote quote,
            Map<String, Object> normalized) {

        if (!Objects.equals(
                quote.getCategoryId(),
                longValue(
                        normalized,
                        "categoryId"
                ))) {

            throw new BusinessException(
                    ErrorCodeEnum
                            .PRICE_QUOTE_INPUT_NOT_MATCH_ORDER,
                    "报价分类与智能草稿不一致"
            );
        }

        if (!Objects.equals(
                quote.getPickupLocationId(),
                longValue(
                        normalized,
                        "pickupLocationId"
                ))) {

            throw new BusinessException(
                    ErrorCodeEnum
                            .PRICE_QUOTE_INPUT_NOT_MATCH_ORDER,
                    "报价取件地点与智能草稿不一致"
            );
        }

        if (!Objects.equals(
                quote.getDeliveryLocationId(),
                longValue(
                        normalized,
                        "deliveryLocationId"
                ))) {

            throw new BusinessException(
                    ErrorCodeEnum
                            .PRICE_QUOTE_INPUT_NOT_MATCH_ORDER,
                    "报价送达地点与智能草稿不一致"
            );
        }

        BigDecimal quoteWeight =
                normalizeWeight(
                        quote.getWeightKg()
                );

        BigDecimal draftWeight =
                normalizeWeight(
                        decimalValue(
                                normalized,
                                "weightKg"
                        )
                );

        if (quoteWeight != null
                && draftWeight != null
                && quoteWeight.compareTo(
                draftWeight) != 0) {

            throw new BusinessException(
                    ErrorCodeEnum
                            .PRICE_QUOTE_INPUT_NOT_MATCH_ORDER,
                    "报价重量与智能草稿不一致"
            );
        }
    }

    // =========================================================
    // 草稿状态与公共业务
    // =========================================================

    private AiOrderDraft expireIfNecessaryLocked(
            AiOrderDraft draft,
            Long userId) {

        if (!shouldExpire(draft)) {
            return draft;
        }

        cancelValidQuote(
                draft.getQuoteId(),
                userId
        );

        int rows =
                draftMapper.expireOwnedByVersion(
                        draft.getId(),
                        userId,
                        draft.getVersion(),
                        AiOrderDraftStatusEnum
                                .CONFIRMED
                                .getCode(),
                        AiOrderDraftStatusEnum
                                .EXPIRED
                                .getCode(),
                        now()
                );

        if (rows != 1) {
            throw new BusinessException(
                    AiOrderErrorCode
                            .DRAFT_VERSION_CONFLICT
            );
        }

        return requireOwned(
                draft.getId(),
                userId
        );
    }

    private boolean shouldExpire(
            AiOrderDraft draft) {

        return draft.getExpiresAt() != null
                && !draft.getExpiresAt()
                .isAfter(now())
                && !AiOrderDraftStatusEnum
                .CONFIRMED
                .getCode()
                .equals(draft.getDraftStatus())
                && !AiOrderDraftStatusEnum
                .EXPIRED
                .getCode()
                .equals(draft.getDraftStatus());
    }

    private void assertNotExpired(
            AiOrderDraft draft) {

        if (draft.getExpiresAt() == null
                || !draft.getExpiresAt()
                .isAfter(now())
                || AiOrderDraftStatusEnum
                .EXPIRED
                .getCode()
                .equals(draft.getDraftStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "智能下单草稿已过期"
            );
        }
    }

    private void applyResult(
            AiOrderDraft draft,
            AiOrderParseOutcome outcome,
            AiOrderIntentModelResult semantic,
            AiOrderResolution resolution) {

        if (outcome == null
                || semantic == null
                || resolution == null
                || resolution.getNormalizedOrder() == null
                || resolution.getMissingSlots() == null
                || resolution.getSlots() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "智能下单解析结果不完整"
            );
        }

        draft.setSemanticJson(
                json(semantic)
        );
        draft.setNormalizedOrderJson(
                json(
                        canonicalize(
                                resolution.getNormalizedOrder()
                        )
                )
        );
        draft.setSlotsJson(
                json(
                        resolution.getSlots()
                )
        );
        draft.setMissingSlotsJson(
                json(
                        resolution.getMissingSlots()
                )
        );
        draft.setClarificationQuestion(
                resolution.getClarificationQuestion()
        );
        draft.setDraftStatus(
                resolution.getMissingSlots()
                        .isEmpty()
                        ? AiOrderDraftStatusEnum
                        .READY_FOR_QUOTE
                        .getCode()
                        : AiOrderDraftStatusEnum
                        .NEED_CLARIFICATION
                        .getCode()
        );
        draft.setModelProfileCode(
                outcome.getModelProfileCode()
        );
        draft.setModelName(
                outcome.getModelName()
        );
        draft.setPromptVersion(
                outcome.getPromptVersion()
        );
        draft.setInputTokens(
                outcome.getInputTokens()
        );
        draft.setOutputTokens(
                outcome.getOutputTokens()
        );
        draft.setLatencyMs(
                outcome.getLatencyMs()
        );
        draft.setFailReason(
                null
        );
    }

    private void appendHistory(
            AiOrderDraft draft,
            String answer,
            Map<String, Object> slotOverrides) {

        List<Map<String, Object>> history =
                readList(
                        draft.getClarificationHistoryJson(),
                        new TypeReference<List<Map<String, Object>>>() {
                        }
                );

        history =
                new ArrayList<>(
                        history
                );

        if (history.size()
                >= maxClarificationRounds()) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "澄清次数已达上限，请重新创建草稿"
            );
        }

        Map<String, Object> item =
                new LinkedHashMap<>();

        item.put(
                "answer",
                answer
        );
        item.put(
                "slotOverrides",
                slotOverrides == null
                        ? Map.of()
                        : slotOverrides
        );
        item.put(
                "time",
                now()
        );

        history.add(
                item
        );

        draft.setClarificationHistoryJson(
                json(history)
        );
    }

    private AiOrderIntentModelResult merge(
            AiOrderIntentModelResult oldValue,
            AiOrderIntentModelResult newValue) {

        if (oldValue == null) {
            return newValue;
        }

        if (newValue == null) {
            return oldValue;
        }

        AiOrderIntentModelResult result =
                new AiOrderIntentModelResult();

        result.setIntent(
                first(
                        newValue.getIntent(),
                        oldValue.getIntent()
                )
        );
        result.setCategoryText(
                first(
                        newValue.getCategoryText(),
                        oldValue.getCategoryText()
                )
        );
        result.setPickupLocationText(
                first(
                        newValue.getPickupLocationText(),
                        oldValue.getPickupLocationText()
                )
        );
        result.setPickupAddressDetail(
                first(
                        newValue.getPickupAddressDetail(),
                        oldValue.getPickupAddressDetail()
                )
        );
        result.setPickupCode(
                first(
                        newValue.getPickupCode(),
                        oldValue.getPickupCode()
                )
        );
        result.setDeliveryLocationText(
                first(
                        newValue.getDeliveryLocationText(),
                        oldValue.getDeliveryLocationText()
                )
        );
        result.setDeliveryAddressDetail(
                first(
                        newValue.getDeliveryAddressDetail(),
                        oldValue.getDeliveryAddressDetail()
                )
        );
        result.setContactName(
                first(
                        newValue.getContactName(),
                        oldValue.getContactName()
                )
        );
        result.setContactPhone(
                first(
                        newValue.getContactPhone(),
                        oldValue.getContactPhone()
                )
        );
        result.setItemDescription(
                first(
                        newValue.getItemDescription(),
                        oldValue.getItemDescription()
                )
        );
        result.setOrderRemark(
                first(
                        newValue.getOrderRemark(),
                        oldValue.getOrderRemark()
                )
        );
        result.setExpectedDeliveryTimeText(
                first(
                        newValue.getExpectedDeliveryTimeText(),
                        oldValue.getExpectedDeliveryTimeText()
                )
        );
        result.setWeightKg(
                newValue.getWeightKg() != null
                        ? newValue.getWeightKg()
                        : oldValue.getWeightKg()
        );
        result.setBudgetText(
                first(
                        newValue.getBudgetText(),
                        oldValue.getBudgetText()
                )
        );
        result.setConfidence(
                newValue.getConfidence() != null
                        ? newValue.getConfidence()
                        : oldValue.getConfidence()
        );
        result.setClarificationHints(
                newValue.getClarificationHints() != null
                        ? newValue.getClarificationHints()
                        : oldValue.getClarificationHints()
        );

        return result;
    }

    // =========================================================
    // ETA、报价、订单 DTO
    // =========================================================

    private void validateEta(
            Map<String, Object> normalized,
            Long draftId,
            String requestId) {

        EtaEstimateDTO dto =
                new EtaEstimateDTO();

        dto.setRequestId(
                derivedRequestId(
                        "AIETA",
                        requestId,
                        draftId
                )
        );
        dto.setCategoryId(
                longValue(
                        normalized,
                        "categoryId"
                )
        );
        dto.setPickupLocationId(
                longValue(
                        normalized,
                        "pickupLocationId"
                )
        );
        dto.setDeliveryLocationId(
                longValue(
                        normalized,
                        "deliveryLocationId"
                )
        );
        dto.setPickupAddressDetail(
                stringValue(
                        normalized,
                        "pickupAddressDetail"
                )
        );
        dto.setDeliveryAddressDetail(
                requiredString(
                        normalized,
                        "deliveryAddressDetail"
                )
        );
        dto.setWeightKg(
                decimalValue(
                        normalized,
                        "weightKg"
                )
        );
        dto.setExpectDeliveryTime(
                timeValue(
                        normalized,
                        "expectDeliveryTime"
                )
        );

        var eta =
                etaService.estimateBeforeOrder(
                        dto
                );

        if (dto.getExpectDeliveryTime() != null
                && eta != null
                && eta.getPredictedDeliveryAt() != null
                && dto.getExpectDeliveryTime()
                .isBefore(
                        eta.getPredictedDeliveryAt()
                )) {

            throw new BusinessException(
                    AiOrderErrorCode.DRAFT_INCOMPLETE,
                    "期望送达时间早于系统ETA，请调整时间"
            );
        }
    }

    private OrderCreateDTO toOrderCreateDTO(
            Map<String, Object> normalized,
            PriceQuote quote,
            String requestId) {

        OrderCreateDTO dto =
                new OrderCreateDTO();

        dto.setRequestId(
                requestId
        );
        dto.setPriceQuoteId(
                quote.getId()
        );
        dto.setCategoryId(
                longValue(
                        normalized,
                        "categoryId"
                )
        );
        dto.setPickupLocationId(
                longValue(
                        normalized,
                        "pickupLocationId"
                )
        );
        dto.setPickupAddressDetail(
                stringValue(
                        normalized,
                        "pickupAddressDetail"
                )
        );
        dto.setPickupCode(
                stringValue(
                        normalized,
                        "pickupCode"
                )
        );
        dto.setDeliveryLocationId(
                longValue(
                        normalized,
                        "deliveryLocationId"
                )
        );
        dto.setDeliveryAddressDetail(
                requiredString(
                        normalized,
                        "deliveryAddressDetail"
                )
        );
        dto.setContactName(
                requiredString(
                        normalized,
                        "contactName"
                )
        );
        dto.setContactPhone(
                requiredString(
                        normalized,
                        "contactPhone"
                )
        );
        dto.setItemDescription(
                requiredString(
                        normalized,
                        "itemDescription"
                )
        );
        dto.setOrderRemark(
                stringValue(
                        normalized,
                        "orderRemark"
                )
        );
        dto.setWeightKg(
                decimalValue(
                        normalized,
                        "weightKg"
                )
        );
        dto.setExpectDeliveryTime(
                timeValue(
                        normalized,
                        "expectDeliveryTime"
                )
        );

        /*
         * 金额仅取服务端报价。
         */
        dto.setOrderAmount(
                quote.getTotalAmount()
        );

        return dto;
    }

    private void cancelValidQuote(
            Long quoteId,
            Long userId) {

        if (quoteId == null) {
            return;
        }

        priceQuoteMapper.update(
                null,
                new LambdaUpdateWrapper<PriceQuote>()
                        .eq(
                                PriceQuote::getId,
                                quoteId
                        )
                        .eq(
                                PriceQuote::getUserId,
                                userId
                        )
                        .eq(
                                PriceQuote::getStatus,
                                PriceQuoteStatusEnum
                                        .VALID
                                        .getCode()
                        )
                        .isNull(
                                PriceQuote::getUsedOrderId
                        )
                        .set(
                                PriceQuote::getStatus,
                                PriceQuoteStatusEnum
                                        .CANCELLED
                                        .getCode()
                        )
                        .set(
                                PriceQuote::getUpdateUser,
                                userId
                        )
                        .set(
                                PriceQuote::getUpdateTime,
                                now()
                        )
                        .setSql(
                                "version = version + 1"
                        )
        );
    }

    private void cancelValidQuoteSafely(
            Long quoteId,
            Long userId) {

        try {
            cancelValidQuote(
                    quoteId,
                    userId
            );
        } catch (Exception exception) {
            log.error(
                    "撤销智能下单报价失败，quoteId={}",
                    quoteId,
                    exception
            );
        }
    }

    // =========================================================
    // 幂等、Hash、标准化
    // =========================================================

    private <T> T executeIdempotent(
            String operation,
            String requestId,
            Integer bizType,
            Long bizId,
            String requestHash,
            LocalDateTime expireTime,
            Long userId,
            Class<T> responseType,
            Supplier<T> action) {

        String key =
                "AI_ORDER:"
                        + operation
                        + ":"
                        + userId
                        + ":"
                        + requestId;

        return idempotentService.execute(
                key,
                bizType,
                bizId,
                null,
                requestHash,
                expireTime,
                userId,
                responseType,
                action
        );
    }

    private String requestHash(
            Object value) {

        return sha256(
                json(
                        canonicalize(value)
                )
        );
    }

    /**
     * 深度规范化：
     * 1. Map 按 key 排序；
     * 2. 字符串 trim；
     * 3. BigDecimal 去除无意义尾零；
     * 4. Collection 保持业务顺序；
     * 5. 普通 DTO 先转成 Map，再递归规范化。
     */
    private Object canonicalize(
            Object value) {

        if (value == null) {
            return null;
        }

        if (value instanceof String stringValue) {
            return stringValue.trim();
        }

        if (value instanceof BigDecimal decimal) {
            return decimal
                    .stripTrailingZeros()
                    .toPlainString();
        }

        if (value instanceof Number
                || value instanceof Boolean
                || value instanceof Enum<?>
                || value instanceof LocalDateTime) {

            return value;
        }

        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result =
                    new TreeMap<>();

            for (Map.Entry<?, ?> entry
                    : map.entrySet()) {

                if (entry.getKey() == null) {
                    continue;
                }

                result.put(
                        String.valueOf(
                                entry.getKey()
                        ),
                        canonicalize(
                                entry.getValue()
                        )
                );
            }

            return result;
        }

        if (value instanceof Collection<?> collection) {
            List<Object> result =
                    new ArrayList<>(
                            collection.size()
                    );

            for (Object item : collection) {
                result.add(
                        canonicalize(item)
                );
            }

            return result;
        }

        if (value.getClass().isArray()) {
            int length =
                    Array.getLength(value);

            List<Object> result =
                    new ArrayList<>(length);

            for (int index = 0;
                 index < length;
                 index++) {

                result.add(
                        canonicalize(
                                Array.get(
                                        value,
                                        index
                                )
                        )
                );
            }

            return result;
        }

        Object converted =
                objectMapper.convertValue(
                        value,
                        Object.class
                );

        if (converted == value) {
            return String.valueOf(value);
        }

        return canonicalize(converted);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> canonicalMap(
            Map<String, Object> value) {

        if (value == null
                || value.isEmpty()) {

            return new LinkedHashMap<>();
        }

        Object normalized =
                canonicalize(value);

        return new LinkedHashMap<>(
                (Map<String, Object>) normalized
        );
    }

    private String normalizeRequestId(
            String requestId) {

        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        String normalized =
                requestId.trim();

        if (normalized.length()
                < REQUEST_ID_MIN_LENGTH
                || normalized.length()
                > REQUEST_ID_MAX_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度必须在8到64位之间"
            );
        }

        return normalized;
    }

    private String normalizeText(
            String value,
            int minLength,
            int maxLength,
            String fieldName) {

        if (!StringUtils.hasText(value)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    fieldName + "不能为空"
            );
        }

        String normalized =
                value.trim();

        if (normalized.length() < minLength
                || normalized.length() > maxLength) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    fieldName
                            + "长度必须在"
                            + minLength
                            + "到"
                            + maxLength
                            + "位之间"
            );
        }

        return normalized;
    }

    private String processingToken(
            String operation,
            Long userId,
            Long draftId,
            String requestId,
            String phase) {

        String source =
                operation
                        + ":"
                        + userId
                        + ":"
                        + draftId
                        + ":"
                        + requestId;

        return operation
                + ":"
                + sha256(source)
                .substring(0, 32)
                + ":"
                + phase;
    }

    private String derivedRequestId(
            String prefix,
            String requestId,
            Long draftId) {

        return prefix
                + "-"
                + sha256(
                requestId
                        + ":"
                        + draftId
        )
                .substring(0, 32);
    }

    // =========================================================
    // 查询、用户、上下文
    // =========================================================

    private AiOrderDraft requireOwned(
            Long draftId,
            Long userId) {

        if (draftId == null
                || draftId <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "draftId不合法"
            );
        }

        AiOrderDraft draft =
                draftMapper.selectOwned(
                        draftId,
                        userId
                );

        if (draft == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "智能下单草稿不存在"
            );
        }

        return draft;
    }

    private AiOrderDraft requireOwnedForUpdate(
            Long draftId,
            Long userId) {

        AiOrderDraft draft =
                draftMapper.selectOwnedForUpdate(
                        draftId,
                        userId
                );

        if (draft == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "智能下单草稿不存在"
            );
        }

        return draft;
    }

    private Long currentUserId() {

        StpKit.APP.checkLogin();

        return StpKit.APP
                .getLoginIdAsLong();
    }

    private SysUser enabledUser(
            Long userId) {

        SysUser user =
                userMapper.selectAppUserById(
                        userId
                );

        if (user == null) {
            throw new BusinessException(
                    ErrorCodeEnum.USER_NOT_FOUND
            );
        }

        if (!UserStatusEnum
                .ENABLED
                .getCode()
                .equals(user.getUserStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_DISABLED
            );
        }

        return user;
    }

    private void validateContext(
            AiOrderDraftContext context,
            SysUser user) {

        if (context == null) {
            return;
        }

        if (context.getCurrentCampusId() != null
                && !Objects.equals(
                context.getCurrentCampusId(),
                user.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "当前校区不属于登录用户"
            );
        }

        validateOptionalLength(
                context.getDefaultContactName(),
                50,
                "默认联系人"
        );

        validateOptionalLength(
                context.getDefaultContactPhone(),
                32,
                "默认联系电话"
        );
    }

    private void validateOptionalLength(
            String value,
            int maxLength,
            String fieldName) {

        if (value != null
                && value.trim().length() > maxLength) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    fieldName
                            + "长度不能超过"
                            + maxLength
                            + "位"
            );
        }
    }

    private Map<String, Object> contextMap(
            AiOrderDraftContext context) {

        if (context == null) {
            return new LinkedHashMap<>();
        }

        Map<String, Object> result =
                new LinkedHashMap<>();

        result.put(
                "currentCampusId",
                context.getCurrentCampusId()
        );
        result.put(
                "defaultContactName",
                normalizeNullable(
                        context.getDefaultContactName()
                )
        );
        result.put(
                "defaultContactPhone",
                normalizeNullable(
                        context.getDefaultContactPhone()
                )
        );
        result.put(
                "currentLocation",
                context.getCurrentLocation()
        );

        return result;
    }

    // =========================================================
    // VO、JSON、类型转换
    // =========================================================

    private AiOrderDraftVO toVO(
            AiOrderDraft draft) {

        return AiOrderDraftVO
                .builder()
                .draftId(
                        draft.getId()
                )
                .status(
                        draft.getDraftStatus()
                )
                .originalText(
                        draft.getOriginalText()
                )
                .slots(
                        readList(
                                draft.getSlotsJson(),
                                new TypeReference<List<AiOrderSlotVO>>() {
                                }
                        )
                )
                .missingSlots(
                        readList(
                                draft.getMissingSlotsJson(),
                                new TypeReference<List<String>>() {
                                }
                        )
                )
                .clarificationQuestion(
                        draft.getClarificationQuestion()
                )
                .normalizedOrder(
                        readMap(
                                draft.getNormalizedOrderJson()
                        )
                )
                .quoteId(
                        draft.getQuoteId()
                )
                .expiresAt(
                        draft.getExpiresAt()
                )
                .createTime(
                        draft.getCreateTime()
                )
                .version(
                        draft.getVersion()
                )
                .build();
    }

    private Map<String, Object> readMap(
            String json) {

        if (!StringUtils.hasText(json)) {
            return new LinkedHashMap<>();
        }

        Map<String, Object> result =
                read(
                        json,
                        new TypeReference<LinkedHashMap<String, Object>>() {
                        }
                );

        return result == null
                ? new LinkedHashMap<>()
                : result;
    }

    private <T> List<T> readList(
            String json,
            TypeReference<List<T>> type) {

        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }

        List<T> result =
                read(
                        json,
                        type
                );

        return result == null
                ? new ArrayList<>()
                : result;
    }

    private <T> T read(
            String json,
            Class<T> type) {

        if (!StringUtils.hasText(json)) {
            return null;
        }

        try {
            return objectMapper.readValue(
                    json,
                    type
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "AI下单数据解析失败"
            );
        }
    }

    private <T> T read(
            String json,
            TypeReference<T> type) {

        if (!StringUtils.hasText(json)) {
            return null;
        }

        try {
            return objectMapper.readValue(
                    json,
                    type
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "AI下单数据解析失败"
            );
        }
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
                    "AI下单数据序列化失败"
            );
        }
    }

    private Long longValue(
            Map<String, Object> map,
            String key) {

        Object value =
                map.get(key);

        if (value == null) {
            return null;
        }

        try {
            return value instanceof Number number
                    ? number.longValue()
                    : Long.valueOf(
                    String.valueOf(value)
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    AiOrderErrorCode.DRAFT_INCOMPLETE,
                    key + "格式错误"
            );
        }
    }

    private BigDecimal decimalValue(
            Map<String, Object> map,
            String key) {

        Object value =
                map.get(key);

        if (value == null) {
            return null;
        }

        try {
            return new BigDecimal(
                    String.valueOf(value)
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    AiOrderErrorCode.DRAFT_INCOMPLETE,
                    key + "格式错误"
            );
        }
    }

    private LocalDateTime timeValue(
            Map<String, Object> map,
            String key) {

        Object value =
                map.get(key);

        if (value == null) {
            return null;
        }

        if (value instanceof LocalDateTime time) {
            return time;
        }

        String source =
                String.valueOf(value);

        try {
            return LocalDateTime.parse(
                    source
            );
        } catch (Exception ignored) {
            try {
                return LocalDateTime.parse(
                        source,
                        DateTimeFormatter.ofPattern(
                                "yyyy-MM-dd HH:mm:ss"
                        )
                );
            } catch (Exception exception) {
                throw new BusinessException(
                        AiOrderErrorCode.DRAFT_INCOMPLETE,
                        key + "格式错误"
                );
            }
        }
    }

    private String stringValue(
            Map<String, Object> map,
            String key) {

        Object value =
                map.get(key);

        return value == null
                ? null
                : String.valueOf(value)
                .trim();
    }

    private String requiredString(
            Map<String, Object> map,
            String key) {

        String value =
                stringValue(
                        map,
                        key
                );

        if (!StringUtils.hasText(value)) {
            throw new BusinessException(
                    AiOrderErrorCode.DRAFT_INCOMPLETE,
                    key + "不能为空"
            );
        }

        return value;
    }

    private String first(
            String first,
            String second) {

        return StringUtils.hasText(first)
                ? first.trim()
                : second;
    }

    private String normalizeNullable(
            String value) {

        return StringUtils.hasText(value)
                ? value.trim()
                : null;
    }

    private BigDecimal normalizeWeight(
            BigDecimal value) {

        return value == null
                ? null
                : value.stripTrailingZeros();
    }

    private long draftExpireMinutes() {

        Integer configured =
                aiProperties
                        .getOrderDraft()
                        .getDraftExpireMinutes();

        return configured == null
                || configured < 1
                ? 30L
                : configured.longValue();
    }

    private int maxClarificationRounds() {

        Integer configured =
                aiProperties
                        .getOrderDraft()
                        .getMaxClarificationRounds();

        return configured == null
                || configured < 1
                ? 5
                : configured;
    }

    private Long nextVersion(
            Long currentVersion) {

        return currentVersion == null
                ? 1L
                : currentVersion + 1L;
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    private void validateClaim(
            AiOrderDraftClaimVO claim) {

        if (claim == null
                || claim.getDraftId() == null
                || claim.getDraftId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "智能下单幂等结果无效"
            );
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private String nextDraftNo() {

        return "AIOD"
                + now().format(
                DateTimeFormatter.ofPattern(
                        "yyyyMMddHHmmssSSS"
                )
        )
                + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 8)
                .toUpperCase(
                        Locale.ROOT
                );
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
}
