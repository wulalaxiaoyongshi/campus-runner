package com.campus.runner.modules.review.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.log.service.AdminOperationLogService;
import com.campus.runner.modules.review.config.ReviewCreditMqProperties;
import com.campus.runner.modules.review.dto.CreditChangeCommand;
import com.campus.runner.modules.review.dto.ReviewAppealHandleRequest;
import com.campus.runner.modules.review.dto.ReviewAppealPageQueryDTO;
import com.campus.runner.modules.review.dto.ReviewPageQueryDTO;
import com.campus.runner.modules.review.dto.ReviewVisibilityUpdateRequest;
import com.campus.runner.modules.review.entity.OrderReview;
import com.campus.runner.modules.review.entity.ReviewAppeal;
import com.campus.runner.modules.review.entity.ReviewEvidence;
import com.campus.runner.modules.review.enums.CreditBizTypeConstant;
import com.campus.runner.modules.review.enums.CreditChangeTypeEnum;
import com.campus.runner.modules.review.enums.CreditOperatorTypeEnum;
import com.campus.runner.modules.review.enums.CreditRuleCodeConstant;
import com.campus.runner.modules.review.enums.ReviewAggregateTypeConstant;
import com.campus.runner.modules.review.enums.ReviewAppealDecisionEnum;
import com.campus.runner.modules.review.enums.ReviewAppealReasonTypeEnum;
import com.campus.runner.modules.review.enums.ReviewAppealStatusEnum;
import com.campus.runner.modules.review.enums.ReviewEvidenceTypeEnum;
import com.campus.runner.modules.review.enums.ReviewOutboxEventTypeConstant;
import com.campus.runner.modules.review.enums.ReviewRoleEnum;
import com.campus.runner.modules.review.enums.ReviewStatusEnum;
import com.campus.runner.modules.review.enums.ReviewVisibilityEnum;
import com.campus.runner.modules.review.mapper.OrderReviewMapper;
import com.campus.runner.modules.review.mapper.ReviewAppealMapper;
import com.campus.runner.modules.review.mapper.ReviewEvidenceMapper;
import com.campus.runner.modules.review.service.AdminReviewService;
import com.campus.runner.modules.review.service.CreditCoreService;
import com.campus.runner.modules.review.vo.ReviewAppealVO;
import com.campus.runner.modules.review.vo.ReviewEvidenceVO;
import com.campus.runner.modules.review.vo.ReviewOperationResultVO;
import com.campus.runner.modules.review.vo.ReviewPageVO;
import com.campus.runner.modules.review.vo.ReviewVO;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 后台评价管理服务实现。
 *
 * 企业级关键点：
 * 1. 管理端全部校验 Sa-Token 管理员登录。
 * 2. 普通管理员只能操作本 school/campus 数据。
 * 3. 可见性修改使用 requestId 幂等 + review.version 乐观锁。
 * 4. 申诉处理使用 requestId 幂等 + appeal.version + review.version 双乐观锁。
 * 5. 申诉通过后，信用修正仍然走 CreditCoreService。
 * 6. 可见性变更和申诉处理完成都写 Outbox 事件。
 */
@Service
@RequiredArgsConstructor
public class AdminReviewServiceImpl
        implements AdminReviewService {

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long NOT_DELETED = 0L;

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final int DEFAULT_PAGE_NO = 1;

    private static final int DEFAULT_PAGE_SIZE = 10;

    private static final int MAX_PAGE_SIZE = 100;

    private static final String REVIEW_VISIBILITY_KEY_PREFIX =
            "ADMIN:REVIEW:VISIBILITY:";

    private static final String REVIEW_APPEAL_HANDLE_KEY_PREFIX =
            "ADMIN:REVIEW_APPEAL:HANDLE:";

    private static final String OP_REVIEW_VISIBILITY =
            "REVIEW_VISIBILITY_UPDATE";

    private static final String OP_REVIEW_APPEAL_HANDLE =
            "REVIEW_APPEAL_HANDLE";

    private static final String REVIEW_VISIBILITY_CHANGED_EVENT_KEY_PREFIX =
            "REVIEW_VISIBILITY_CHANGED:";

    private static final String REVIEW_APPEAL_HANDLED_EVENT_KEY_PREFIX =
            "REVIEW_APPEAL_HANDLED:";

    private final AdminUserMapper adminUserMapper;

    private final OrderReviewMapper orderReviewMapper;

    private final ReviewEvidenceMapper reviewEvidenceMapper;

    private final ReviewAppealMapper reviewAppealMapper;

    private final CreditCoreService creditCoreService;

    private final OutboxEventCreateService outboxEventCreateService;

    private final IdempotentService idempotentService;

    private final AdminOperationLogService adminOperationLogService;

    private final ReviewCreditMqProperties reviewCreditMqProperties;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 分页查询评价
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<ReviewPageVO> pageReviews(
            ReviewPageQueryDTO queryDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeReviewPageQuery(queryDTO);

        LambdaQueryWrapper<OrderReview> wrapper =
                new LambdaQueryWrapper<>();

        applyReviewDataScope(wrapper, adminUser);

        if (StringUtils.hasText(queryDTO.getReviewNo())) {
            wrapper.like(
                    OrderReview::getReviewNo,
                    queryDTO.getReviewNo()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    OrderReview::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getOrderId() != null) {
            wrapper.eq(
                    OrderReview::getOrderId,
                    queryDTO.getOrderId()
            );
        }

        if (queryDTO.getReviewerId() != null) {
            wrapper.eq(
                    OrderReview::getReviewerId,
                    queryDTO.getReviewerId()
            );
        }

        if (queryDTO.getReviewerRole() != null) {
            wrapper.eq(
                    OrderReview::getReviewerRole,
                    queryDTO.getReviewerRole()
            );
        }

        if (queryDTO.getRevieweeId() != null) {
            wrapper.eq(
                    OrderReview::getRevieweeId,
                    queryDTO.getRevieweeId()
            );
        }

        if (queryDTO.getRevieweeRole() != null) {
            wrapper.eq(
                    OrderReview::getRevieweeRole,
                    queryDTO.getRevieweeRole()
            );
        }

        if (queryDTO.getRating() != null) {
            wrapper.eq(
                    OrderReview::getRating,
                    queryDTO.getRating()
            );
        }

        if (queryDTO.getVisibility() != null) {
            if (!ReviewVisibilityEnum.isValid(
                    queryDTO.getVisibility())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "评价可见性不合法"
                );
            }

            wrapper.eq(
                    OrderReview::getVisibility,
                    queryDTO.getVisibility()
            );
        }

        if (queryDTO.getReviewStatus() != null) {
            if (!ReviewStatusEnum.isValid(
                    queryDTO.getReviewStatus())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "评价状态不合法"
                );
            }

            wrapper.eq(
                    OrderReview::getReviewStatus,
                    queryDTO.getReviewStatus()
            );
        }

        if (queryDTO.getAnonymousFlag() != null) {
            wrapper.eq(
                    OrderReview::getAnonymousFlag,
                    queryDTO.getAnonymousFlag()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    OrderReview::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    OrderReview::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                OrderReview::getCreateTime
        );

        wrapper.orderByDesc(
                OrderReview::getId
        );

        IPage<OrderReview> page =
                orderReviewMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<ReviewPageVO> records =
                page.getRecords()
                        .stream()
                        .map(review ->
                                toReviewPageVO(
                                        review,
                                        false
                                )
                        )
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 2. 查询评价详情
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public ReviewVO getReviewDetail(
            Long reviewId) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        OrderReview review =
                getExistingReview(reviewId);

        checkReviewDataScope(review, adminUser);

        List<ReviewEvidence> evidences =
                reviewEvidenceMapper.selectByReviewId(
                        review.getId()
                );

        return toReviewVO(
                review,
                evidences,
                false
        );
    }

    // =========================================================
    // 3. 修改评价可见性
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewOperationResultVO updateReviewVisibility(
            Long reviewId,
            ReviewVisibilityUpdateRequest request) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeVisibilityRequest(request);
        validateVisibilityRequest(request);
        validateReviewId(reviewId);

        String idempotentKey =
                REVIEW_VISIBILITY_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + reviewId
                        + ":"
                        + request.getRequestId();

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("operationType", OP_REVIEW_VISIBILITY);
        hashParams.put("operatorId", adminUser.getId());
        hashParams.put("reviewId", reviewId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("visibility", request.getVisibility());
        hashParams.put("reason", request.getReason());

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .REVIEW_ADMIN_OPERATION
                        .getCode(),
                reviewId,
                String.valueOf(reviewId),
                requestHash,
                null,
                adminUser.getId(),
                ReviewOperationResultVO.class,
                () -> doUpdateReviewVisibility(
                        reviewId,
                        request,
                        adminUser
                )
        );
    }

    private ReviewOperationResultVO doUpdateReviewVisibility(
            Long reviewId,
            ReviewVisibilityUpdateRequest request,
            AdminUser adminUser) {

        OrderReview review =
                orderReviewMapper.selectByIdForUpdate(
                        reviewId
                );

        if (review == null
                || isDeleted(review.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_NOT_FOUND,
                    "评价不存在"
            );
        }

        checkReviewDataScope(review, adminUser);

        if (ReviewVisibilityEnum.USER_DELETED
                .getCode()
                .equals(review.getVisibility())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_VISIBILITY_NOT_ALLOWED,
                    "用户已删除的评价，后台不能恢复"
            );
        }

        if (request.getVisibility()
                .equals(review.getVisibility())) {

            return buildReviewOperationResult(
                    review,
                    "评价可见性未变化"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<OrderReview> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderReview::getId,
                review.getId()
        );

        wrapper.eq(
                OrderReview::getVersion,
                safeVersion(review.getVersion())
        );

        wrapper.ne(
                OrderReview::getVisibility,
                ReviewVisibilityEnum.USER_DELETED.getCode()
        );

        wrapper.set(
                OrderReview::getVisibility,
                request.getVisibility()
        );

        wrapper.set(
                OrderReview::getUpdateTime,
                now
        );

        wrapper.set(
                OrderReview::getUpdateUser,
                adminUser.getId()
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                orderReviewMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_STATUS_NOT_ALLOWED,
                    "评价状态已变化，请刷新后重试"
            );
        }

        OrderReview updated =
                orderReviewMapper.selectById(
                        review.getId()
                );

        createReviewVisibilityChangedOutboxEvent(
                updated,
                adminUser,
                request.getReason()
        );

        recordOperationLogSafely(
                adminUser,
                OP_REVIEW_VISIBILITY,
                updated.getId(),
                updated.getReviewNo(),
                "修改评价可见性"
        );

        return buildReviewOperationResult(
                updated,
                "评价可见性修改成功"
        );
    }

    // =========================================================
    // 4. 分页查询评价申诉
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<ReviewAppealVO> pageReviewAppeals(
            ReviewAppealPageQueryDTO queryDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeAppealPageQuery(queryDTO);

        LambdaQueryWrapper<ReviewAppeal> wrapper =
                new LambdaQueryWrapper<>();

        applyAppealDataScope(wrapper, adminUser);

        if (StringUtils.hasText(queryDTO.getAppealNo())) {
            wrapper.like(
                    ReviewAppeal::getAppealNo,
                    queryDTO.getAppealNo()
            );
        }

        if (queryDTO.getReviewId() != null) {
            wrapper.eq(
                    ReviewAppeal::getReviewId,
                    queryDTO.getReviewId()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    ReviewAppeal::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getAppellantId() != null) {
            wrapper.eq(
                    ReviewAppeal::getAppellantId,
                    queryDTO.getAppellantId()
            );
        }

        if (queryDTO.getAppellantRole() != null) {
            wrapper.eq(
                    ReviewAppeal::getAppellantRole,
                    queryDTO.getAppellantRole()
            );
        }

        if (queryDTO.getReasonType() != null) {
            wrapper.eq(
                    ReviewAppeal::getReasonType,
                    queryDTO.getReasonType()
            );
        }

        if (queryDTO.getAppealStatus() != null) {
            if (!ReviewAppealStatusEnum.isValid(
                    queryDTO.getAppealStatus())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "申诉状态不合法"
                );
            }

            wrapper.eq(
                    ReviewAppeal::getAppealStatus,
                    queryDTO.getAppealStatus()
            );
        }

        if (queryDTO.getDecision() != null) {
            if (!ReviewAppealDecisionEnum.isValid(
                    queryDTO.getDecision())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "处理决定不合法"
                );
            }

            wrapper.eq(
                    ReviewAppeal::getDecision,
                    queryDTO.getDecision()
            );
        }

        if (queryDTO.getHandlerAdminId() != null) {
            wrapper.eq(
                    ReviewAppeal::getHandlerAdminId,
                    queryDTO.getHandlerAdminId()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    ReviewAppeal::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    ReviewAppeal::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByAsc(
                ReviewAppeal::getAppealStatus
        );

        wrapper.orderByDesc(
                ReviewAppeal::getCreateTime
        );

        wrapper.orderByDesc(
                ReviewAppeal::getId
        );

        IPage<ReviewAppeal> page =
                reviewAppealMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<ReviewAppealVO> records =
                page.getRecords()
                        .stream()
                        .map(appeal -> {
                            OrderReview review =
                                    orderReviewMapper.selectById(
                                            appeal.getReviewId()
                                    );

                            return toReviewAppealVO(
                                    appeal,
                                    review
                            );
                        })
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 5. 处理评价申诉
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewAppealVO handleReviewAppeal(
            Long appealId,
            ReviewAppealHandleRequest request) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeAppealHandleRequest(request);
        validateAppealHandleRequest(request);
        validateAppealId(appealId);

        String idempotentKey =
                REVIEW_APPEAL_HANDLE_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + appealId
                        + ":"
                        + request.getRequestId();

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("operationType", OP_REVIEW_APPEAL_HANDLE);
        hashParams.put("operatorId", adminUser.getId());
        hashParams.put("appealId", appealId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("appealStatus", request.getAppealStatus());
        hashParams.put("decision", request.getDecision());
        hashParams.put("creditCorrection", request.getCreditCorrection());
        hashParams.put("handleResult", request.getHandleResult());

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .REVIEW_ADMIN_OPERATION
                        .getCode(),
                appealId,
                String.valueOf(appealId),
                requestHash,
                null,
                adminUser.getId(),
                ReviewAppealVO.class,
                () -> doHandleReviewAppeal(
                        appealId,
                        request,
                        adminUser
                )
        );
    }

    private ReviewAppealVO doHandleReviewAppeal(
            Long appealId,
            ReviewAppealHandleRequest request,
            AdminUser adminUser) {

        ReviewAppeal appeal =
                reviewAppealMapper.selectByIdForUpdate(
                        appealId
                );

        if (appeal == null
                || isDeleted(appeal.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_APPEAL_NOT_FOUND,
                    "评价申诉不存在"
            );
        }

        checkAppealDataScope(appeal, adminUser);

        if (!ReviewAppealStatusEnum.canHandle(
                appeal.getAppealStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_APPEAL_STATUS_NOT_ALLOWED,
                    "当前申诉状态不允许处理"
            );
        }

        OrderReview review =
                orderReviewMapper.selectByIdForUpdate(
                        appeal.getReviewId()
                );

        if (review == null
                || isDeleted(review.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_NOT_FOUND,
                    "申诉关联评价不存在"
            );
        }

        checkReviewDataScope(review, adminUser);

        LocalDateTime now =
                LocalDateTime.now();

        updateAppealHandled(
                appeal,
                request,
                adminUser,
                now
        );

        updateReviewAfterAppealHandled(
                review,
                request,
                adminUser,
                now
        );

        if (ReviewAppealStatusEnum.APPROVED
                .getCode()
                .equals(request.getAppealStatus())) {

            applyAppealCreditCorrection(
                    appeal,
                    request,
                    adminUser
            );
        }

        ReviewAppeal updatedAppeal =
                reviewAppealMapper.selectById(
                        appeal.getId()
                );

        OrderReview updatedReview =
                orderReviewMapper.selectById(
                        review.getId()
                );

        createReviewAppealHandledOutboxEvent(
                updatedAppeal,
                updatedReview,
                adminUser
        );

        recordOperationLogSafely(
                adminUser,
                OP_REVIEW_APPEAL_HANDLE,
                updatedAppeal.getId(),
                updatedAppeal.getAppealNo(),
                "处理评价申诉"
        );

        return toReviewAppealVO(
                updatedAppeal,
                updatedReview
        );
    }

    private void updateAppealHandled(
            ReviewAppeal appeal,
            ReviewAppealHandleRequest request,
            AdminUser adminUser,
            LocalDateTime now) {

        LambdaUpdateWrapper<ReviewAppeal> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                ReviewAppeal::getId,
                appeal.getId()
        );

        wrapper.eq(
                ReviewAppeal::getVersion,
                safeVersion(appeal.getVersion())
        );

        wrapper.in(
                ReviewAppeal::getAppealStatus,
                ReviewAppealStatusEnum.PENDING.getCode(),
                ReviewAppealStatusEnum.PROCESSING.getCode()
        );

        wrapper.set(
                ReviewAppeal::getAppealStatus,
                request.getAppealStatus()
        );

        wrapper.set(
                ReviewAppeal::getDecision,
                request.getDecision()
        );

        wrapper.set(
                ReviewAppeal::getHandleResult,
                request.getHandleResult()
        );

        wrapper.set(
                ReviewAppeal::getCreditCorrection,
                request.getCreditCorrection()
        );

        wrapper.set(
                ReviewAppeal::getHandlerAdminId,
                adminUser.getId()
        );

        wrapper.set(
                ReviewAppeal::getHandleTime,
                now
        );

        /*
         * 释放 activeKey。
         *
         * 未结束申诉 active_key = REVIEW:{reviewId}
         * 结束后改为 APPEAL:{appealNo}
         * 这样同一评价后续如果允许再次申诉，不会被唯一键卡死。
         */
        wrapper.set(
                ReviewAppeal::getActiveKey,
                "APPEAL:" + appeal.getAppealNo()
        );

        wrapper.set(
                ReviewAppeal::getUpdateTime,
                now
        );

        wrapper.set(
                ReviewAppeal::getUpdateUser,
                adminUser.getId()
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                reviewAppealMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_APPEAL_CONCURRENT_CHANGED,
                    "评价申诉已被其他管理员处理"
            );
        }
    }

    private void updateReviewAfterAppealHandled(
            OrderReview review,
            ReviewAppealHandleRequest request,
            AdminUser adminUser,
            LocalDateTime now) {

        LambdaUpdateWrapper<OrderReview> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderReview::getId,
                review.getId()
        );

        wrapper.eq(
                OrderReview::getVersion,
                safeVersion(review.getVersion())
        );

        wrapper.set(
                OrderReview::getReviewStatus,
                ReviewStatusEnum.APPEAL_HANDLED.getCode()
        );

        if (ReviewAppealStatusEnum.APPROVED
                .getCode()
                .equals(request.getAppealStatus())
                && ReviewAppealDecisionEnum.needHideReview(
                request.getDecision())) {

            wrapper.set(
                    OrderReview::getVisibility,
                    ReviewVisibilityEnum.ADMIN_HIDDEN.getCode()
            );
        }

        wrapper.set(
                OrderReview::getUpdateTime,
                now
        );

        wrapper.set(
                OrderReview::getUpdateUser,
                adminUser.getId()
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                orderReviewMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_STATUS_NOT_ALLOWED,
                    "评价状态已变化，请刷新后重试"
            );
        }
    }

    private void applyAppealCreditCorrection(
            ReviewAppeal appeal,
            ReviewAppealHandleRequest request,
            AdminUser adminUser) {

        /*
         * 申诉通过后，无论 creditCorrection 是否为 0，
         * 都给 appellant 的信用账户累计 appeal_success_count。
         *
         * 如果 decision 是信用修正类，creditCorrection 不能为 0，
         * validateAppealHandleRequest 已经校验。
         */
        CreditChangeCommand command =
                new CreditChangeCommand();

        command.setSchoolId(appeal.getSchoolId());
        command.setCampusId(appeal.getCampusId());

        command.setUserId(appeal.getAppellantId());
        command.setSubjectRole(appeal.getAppellantRole());

        command.setRuleCode(
                CreditRuleCodeConstant
                        .REVIEW_APPEAL_CORRECTION
        );

        command.setChangeType(
                CreditChangeTypeEnum
                        .APPEAL_CORRECTION
                        .getCode()
        );

        command.setChangeScore(
                request.getCreditCorrection()
        );

        command.setBizType(
                CreditBizTypeConstant.REVIEW_APPEAL
        );

        command.setBizId(appeal.getId());
        command.setBizNo(appeal.getAppealNo());

        command.setIdempotentKey(
                CreditBizTypeConstant.REVIEW_APPEAL
                        + ":HANDLE:"
                        + appeal.getId()
        );

        command.setRequestId(
                request.getRequestId()
        );

        command.setReason(
                "评价申诉通过，信用修正，申诉编号："
                        + appeal.getAppealNo()
        );

        command.setOperatorType(
                CreditOperatorTypeEnum.ADMIN.getCode()
        );

        command.setOperatorId(
                adminUser.getId()
        );

        Map<String, Object> extra =
                new TreeMap<>();

        extra.put("appealId", appeal.getId());
        extra.put("appealNo", appeal.getAppealNo());
        extra.put("reviewId", appeal.getReviewId());
        extra.put("orderNo", appeal.getOrderNo());
        extra.put("decision", request.getDecision());
        extra.put("creditCorrection", request.getCreditCorrection());
        extra.put("adminId", adminUser.getId());

        command.setExtra(extra);

        command.setIncreaseAppealSuccessCount(true);

        creditCoreService.applyCreditChange(command);
    }

    // =========================================================
    // Outbox 事件
    // =========================================================

    private void createReviewVisibilityChangedOutboxEvent(
            OrderReview review,
            AdminUser adminUser,
            String reason) {

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(review.getSchoolId());
        command.setCampusId(review.getCampusId());

        command.setEventKey(
                REVIEW_VISIBILITY_CHANGED_EVENT_KEY_PREFIX
                        + review.getId()
                        + ":"
                        + review.getVersion()
        );

        command.setEventType(
                ReviewOutboxEventTypeConstant
                        .REVIEW_VISIBILITY_CHANGED
        );

        command.setAggregateType(
                ReviewAggregateTypeConstant.ORDER_REVIEW
        );

        command.setAggregateId(review.getId());
        command.setAggregateNo(review.getReviewNo());

        command.setMqTopic(
                reviewCreditMqProperties.getTopic()
        );

        command.setMqTag(
                reviewCreditMqProperties
                        .getReviewVisibilityChangedTag()
        );

        command.setMqKeys(
                "ORDER_REVIEW:"
                        + review.getId()
                        + ":VISIBILITY"
        );

        Map<String, Object> payload =
                new TreeMap<>();

        payload.put("reviewId", review.getId());
        payload.put("reviewNo", review.getReviewNo());
        payload.put("orderId", review.getOrderId());
        payload.put("orderNo", review.getOrderNo());
        payload.put("visibility", review.getVisibility());
        payload.put("visibilityText",
                ReviewVisibilityEnum.getDesc(
                        review.getVisibility()
                )
        );
        payload.put("operatorAdminId", adminUser.getId());
        payload.put("reason", reason);

        command.setPayload(payload);

        command.setScheduledTime(LocalDateTime.now());
        command.setMaxRetryCount(
                reviewCreditMqProperties
                        .getMaxPublishRetryCount()
        );
        command.setOperatorId(adminUser.getId());

        outboxEventCreateService.createOrGetEvent(
                command
        );
    }

    private void createReviewAppealHandledOutboxEvent(
            ReviewAppeal appeal,
            OrderReview review,
            AdminUser adminUser) {

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(appeal.getSchoolId());
        command.setCampusId(appeal.getCampusId());

        command.setEventKey(
                REVIEW_APPEAL_HANDLED_EVENT_KEY_PREFIX
                        + appeal.getId()
                        + ":"
                        + appeal.getVersion()
        );

        command.setEventType(
                ReviewOutboxEventTypeConstant
                        .REVIEW_APPEAL_HANDLED
        );

        command.setAggregateType(
                ReviewAggregateTypeConstant.REVIEW_APPEAL
        );

        command.setAggregateId(appeal.getId());
        command.setAggregateNo(appeal.getAppealNo());

        command.setMqTopic(
                reviewCreditMqProperties.getTopic()
        );

        command.setMqTag(
                reviewCreditMqProperties
                        .getReviewAppealHandledTag()
        );

        command.setMqKeys(
                "REVIEW_APPEAL:"
                        + appeal.getId()
                        + ":REVIEW:"
                        + appeal.getReviewId()
        );

        Map<String, Object> payload =
                new TreeMap<>();

        payload.put("appealId", appeal.getId());
        payload.put("appealNo", appeal.getAppealNo());
        payload.put("reviewId", appeal.getReviewId());
        payload.put("reviewNo",
                review == null ? null : review.getReviewNo());
        payload.put("orderId", appeal.getOrderId());
        payload.put("orderNo", appeal.getOrderNo());
        payload.put("appealStatus", appeal.getAppealStatus());
        payload.put("decision", appeal.getDecision());
        payload.put("creditCorrection",
                appeal.getCreditCorrection());
        payload.put("handlerAdminId", adminUser.getId());

        command.setPayload(payload);

        command.setScheduledTime(LocalDateTime.now());
        command.setMaxRetryCount(
                reviewCreditMqProperties
                        .getMaxPublishRetryCount()
        );
        command.setOperatorId(adminUser.getId());

        outboxEventCreateService.createOrGetEvent(
                command
        );
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private ReviewVO toReviewVO(
            OrderReview review,
            List<ReviewEvidence> evidences,
            boolean maskAnonymousReviewer) {

        boolean anonymous =
                Integer.valueOf(1)
                        .equals(review.getAnonymousFlag());

        String reviewerName =
                maskAnonymousReviewer && anonymous
                        ? "匿名用户"
                        : "用户" + review.getReviewerId();

        return ReviewVO.builder()
                .id(review.getId())
                .schoolId(review.getSchoolId())
                .campusId(review.getCampusId())
                .reviewNo(review.getReviewNo())
                .orderId(review.getOrderId())
                .orderNo(review.getOrderNo())
                .reviewerId(review.getReviewerId())
                .reviewerRole(review.getReviewerRole())
                .reviewerRoleText(
                        ReviewRoleEnum.getDesc(
                                review.getReviewerRole()
                        )
                )
                .reviewerName(reviewerName)
                .revieweeId(review.getRevieweeId())
                .revieweeRole(review.getRevieweeRole())
                .revieweeRoleText(
                        ReviewRoleEnum.getDesc(
                                review.getRevieweeRole()
                        )
                )
                .revieweeName(
                        "用户" + review.getRevieweeId()
                )
                .rating(review.getRating())
                .content(review.getContent())
                .tags(parseTags(review.getTagsJson()))
                .anonymousFlag(review.getAnonymousFlag())
                .anonymous(anonymous)
                .visibility(review.getVisibility())
                .visibilityText(
                        ReviewVisibilityEnum.getDesc(
                                review.getVisibility()
                        )
                )
                .reviewStatus(review.getReviewStatus())
                .reviewStatusText(
                        ReviewStatusEnum.getDesc(
                                review.getReviewStatus()
                        )
                )
                .creditImpact(review.getCreditImpact())
                .editableUntil(review.getEditableUntil())
                .appealDeadline(review.getAppealDeadline())
                .version(review.getVersion())
                .createTime(review.getCreateTime())
                .updateTime(review.getUpdateTime())
                .evidences(toEvidenceVOList(evidences))
                .build();
    }

    private ReviewPageVO toReviewPageVO(
            OrderReview review,
            boolean maskAnonymousReviewer) {

        boolean anonymous =
                Integer.valueOf(1)
                        .equals(review.getAnonymousFlag());

        String reviewerName =
                maskAnonymousReviewer && anonymous
                        ? "匿名用户"
                        : "用户" + review.getReviewerId();

        return ReviewPageVO.builder()
                .id(review.getId())
                .reviewNo(review.getReviewNo())
                .orderId(review.getOrderId())
                .orderNo(review.getOrderNo())
                .reviewerId(review.getReviewerId())
                .reviewerRole(review.getReviewerRole())
                .reviewerRoleText(
                        ReviewRoleEnum.getDesc(
                                review.getReviewerRole()
                        )
                )
                .reviewerName(reviewerName)
                .revieweeId(review.getRevieweeId())
                .revieweeRole(review.getRevieweeRole())
                .revieweeRoleText(
                        ReviewRoleEnum.getDesc(
                                review.getRevieweeRole()
                        )
                )
                .revieweeName(
                        "用户" + review.getRevieweeId()
                )
                .rating(review.getRating())
                .content(review.getContent())
                .tags(parseTags(review.getTagsJson()))
                .anonymousFlag(review.getAnonymousFlag())
                .visibility(review.getVisibility())
                .visibilityText(
                        ReviewVisibilityEnum.getDesc(
                                review.getVisibility()
                        )
                )
                .reviewStatus(review.getReviewStatus())
                .reviewStatusText(
                        ReviewStatusEnum.getDesc(
                                review.getReviewStatus()
                        )
                )
                .creditImpact(review.getCreditImpact())
                .createTime(review.getCreateTime())
                .build();
    }

    private ReviewAppealVO toReviewAppealVO(
            ReviewAppeal appeal,
            OrderReview review) {

        return ReviewAppealVO.builder()
                .id(appeal.getId())
                .schoolId(appeal.getSchoolId())
                .campusId(appeal.getCampusId())
                .appealNo(appeal.getAppealNo())
                .reviewId(appeal.getReviewId())
                .orderId(appeal.getOrderId())
                .orderNo(appeal.getOrderNo())
                .appellantId(appeal.getAppellantId())
                .appellantRole(appeal.getAppellantRole())
                .appellantRoleText(
                        ReviewRoleEnum.getDesc(
                                appeal.getAppellantRole()
                        )
                )
                .appellantName(
                        "用户" + appeal.getAppellantId()
                )
                .reasonType(appeal.getReasonType())
                .reasonTypeText(
                        ReviewAppealReasonTypeEnum.getDesc(
                                appeal.getReasonType()
                        )
                )
                .reason(appeal.getReason())
                .appealStatus(appeal.getAppealStatus())
                .appealStatusText(
                        ReviewAppealStatusEnum.getDesc(
                                appeal.getAppealStatus()
                        )
                )
                .decision(appeal.getDecision())
                .decisionText(
                        ReviewAppealDecisionEnum.getDesc(
                                appeal.getDecision()
                        )
                )
                .handleResult(appeal.getHandleResult())
                .creditCorrection(appeal.getCreditCorrection())
                .handlerAdminId(appeal.getHandlerAdminId())
                .handlerAdminName(
                        appeal.getHandlerAdminId() == null
                                ? null
                                : "管理员" + appeal.getHandlerAdminId()
                )
                .handleTime(appeal.getHandleTime())
                .version(appeal.getVersion())
                .createTime(appeal.getCreateTime())
                .updateTime(appeal.getUpdateTime())
                .review(
                        review == null
                                ? null
                                : toReviewVO(
                                review,
                                reviewEvidenceMapper
                                        .selectByReviewId(
                                                review.getId()
                                        ),
                                false
                        )
                )
                .build();
    }

    private List<ReviewEvidenceVO> toEvidenceVOList(
            List<ReviewEvidence> evidences) {

        if (evidences == null || evidences.isEmpty()) {
            return List.of();
        }

        return evidences.stream()
                .map(evidence ->
                        ReviewEvidenceVO.builder()
                                .id(evidence.getId())
                                .reviewId(evidence.getReviewId())
                                .fileId(evidence.getFileId())
                                .uploaderId(evidence.getUploaderId())
                                .evidenceType(evidence.getEvidenceType())
                                .evidenceTypeText(
                                        ReviewEvidenceTypeEnum.getDesc(
                                                evidence.getEvidenceType()
                                        )
                                )
                                .sortNo(evidence.getSortNo())
                                .fileUrl(null)
                                .fileName(null)
                                .createTime(evidence.getCreateTime())
                                .build()
                )
                .toList();
    }

    private ReviewOperationResultVO buildReviewOperationResult(
            OrderReview review,
            String message) {

        return ReviewOperationResultVO.builder()
                .reviewId(review.getId())
                .reviewNo(review.getReviewNo())
                .orderId(review.getOrderId())
                .orderNo(review.getOrderNo())
                .visibility(review.getVisibility())
                .visibilityText(
                        ReviewVisibilityEnum.getDesc(
                                review.getVisibility()
                        )
                )
                .reviewStatus(review.getReviewStatus())
                .reviewStatusText(
                        ReviewStatusEnum.getDesc(
                                review.getReviewStatus()
                        )
                )
                .version(review.getVersion())
                .operationTime(LocalDateTime.now())
                .message(message)
                .build();
    }

    // =========================================================
    // 参数处理
    // =========================================================

    private void normalizeReviewPageQuery(
            ReviewPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "评价分页参数不能为空"
            );
        }

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {

            queryDTO.setPageNo(
                    (long) DEFAULT_PAGE_NO
            );
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {

            queryDTO.setPageSize(
                    (long) DEFAULT_PAGE_SIZE
            );
        }

        if (queryDTO.getPageSize() > MAX_PAGE_SIZE) {
            queryDTO.setPageSize(
                    (long) MAX_PAGE_SIZE
            );
        }

        queryDTO.setReviewNo(
                trimToNull(queryDTO.getReviewNo())
        );

        queryDTO.setOrderNo(
                trimToNull(queryDTO.getOrderNo())
        );
    }

    private void normalizeAppealPageQuery(
            ReviewAppealPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉分页参数不能为空"
            );
        }

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {

            queryDTO.setPageNo(
                    (long) DEFAULT_PAGE_NO
            );
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {

            queryDTO.setPageSize(
                    (long) DEFAULT_PAGE_SIZE
            );
        }

        if (queryDTO.getPageSize() > MAX_PAGE_SIZE) {
            queryDTO.setPageSize(
                    (long) MAX_PAGE_SIZE
            );
        }

        queryDTO.setAppealNo(
                trimToNull(queryDTO.getAppealNo())
        );

        queryDTO.setOrderNo(
                trimToNull(queryDTO.getOrderNo())
        );
    }

    private void normalizeVisibilityRequest(
            ReviewVisibilityUpdateRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "评价可见性修改请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setReason(
                trimToNull(request.getReason())
        );
    }

    private void validateVisibilityRequest(
            ReviewVisibilityUpdateRequest request) {

        validateRequestId(request.getRequestId());

        boolean allowed =
                ReviewVisibilityEnum.VISIBLE
                        .getCode()
                        .equals(request.getVisibility())
                        || ReviewVisibilityEnum.ADMIN_HIDDEN
                        .getCode()
                        .equals(request.getVisibility());

        if (!allowed) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_VISIBILITY_NOT_ALLOWED,
                    "后台只能设置评价为可见或管理员隐藏"
            );
        }

        if (StringUtils.hasText(request.getReason())
                && request.getReason().length() > 500) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "操作原因长度不能超过500位"
            );
        }
    }

    private void normalizeAppealHandleRequest(
            ReviewAppealHandleRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉处理请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setHandleResult(
                trimToNull(request.getHandleResult())
        );

        if (request.getCreditCorrection() == null) {
            request.setCreditCorrection(0);
        }
    }

    private void validateAppealHandleRequest(
            ReviewAppealHandleRequest request) {

        validateRequestId(request.getRequestId());

        boolean appealStatusAllowed =
                ReviewAppealStatusEnum.APPROVED
                        .getCode()
                        .equals(request.getAppealStatus())
                        || ReviewAppealStatusEnum.REJECTED
                        .getCode()
                        .equals(request.getAppealStatus());

        if (!appealStatusAllowed) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_APPEAL_STATUS_NOT_ALLOWED,
                    "申诉处理状态只能是通过或驳回"
            );
        }

        if (!ReviewAppealDecisionEnum.isValid(
                request.getDecision())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉处理决定不合法"
            );
        }

        if (ReviewAppealStatusEnum.REJECTED
                .getCode()
                .equals(request.getAppealStatus())) {

            if (!ReviewAppealDecisionEnum.KEEP_REVIEW
                    .getCode()
                    .equals(request.getDecision())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "驳回申诉时处理决定只能是维持评价"
                );
            }

            if (!Integer.valueOf(0)
                    .equals(request.getCreditCorrection())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "驳回申诉时不能修正信用分"
                );
            }
        }

        if (ReviewAppealStatusEnum.APPROVED
                .getCode()
                .equals(request.getAppealStatus())) {

            if (ReviewAppealDecisionEnum.KEEP_REVIEW
                    .getCode()
                    .equals(request.getDecision())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "申诉通过时不能选择维持评价"
                );
            }

            if (ReviewAppealDecisionEnum.needCreditCorrection(
                    request.getDecision())
                    && Integer.valueOf(0)
                    .equals(request.getCreditCorrection())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "选择修正信用时，信用修正分不能为0"
                );
            }
        }

        if (request.getCreditCorrection() < -100
                || request.getCreditCorrection() > 100) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_ADJUSTMENT_INVALID,
                    "信用修正分必须在-100到100之间"
            );
        }

        if (!StringUtils.hasText(
                request.getHandleResult())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "处理结果不能为空"
            );
        }

        if (request.getHandleResult().length() > 1000) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "处理结果长度不能超过1000位"
            );
        }
    }

    private void validateRequestId(String requestId) {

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

    private void validateReviewId(Long reviewId) {
        if (reviewId == null || reviewId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "评价ID不合法"
            );
        }
    }

    private void validateAppealId(Long appealId) {
        if (appealId == null || appealId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉ID不合法"
            );
        }
    }

    // =========================================================
    // 数据权限
    // =========================================================

    private AdminUser getCurrentEnabledAdmin() {

        Object loginId;

        try {
            loginId =
                    StpKit.ADMIN.getLoginId();
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        Long adminId =
                Long.valueOf(loginId.toString());

        AdminUser adminUser =
                adminUserMapper.selectById(adminId);

        if (adminUser == null
                || isDeleted(adminUser.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员不存在"
            );
        }

        if (!ADMIN_STATUS_ENABLED.equals(
                adminUser.getAdminStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员账号已禁用"
            );
        }

        return adminUser;
    }

    private boolean isSuperAdmin(
            AdminUser adminUser) {

        return SUPER_ADMIN_FLAG.equals(
                adminUser.getSuperAdminFlag()
        );
    }

    private Long adminSchoolId(
            AdminUser adminUser) {

        return adminUser.getSchoolId() == null
                ? DEFAULT_SCHOOL_ID
                : adminUser.getSchoolId();
    }

    private Long adminCampusId(
            AdminUser adminUser) {

        return adminUser.getCampusId() == null
                ? DEFAULT_CAMPUS_ID
                : adminUser.getCampusId();
    }

    private void applyReviewDataScope(
            LambdaQueryWrapper<OrderReview> wrapper,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        wrapper.eq(
                OrderReview::getSchoolId,
                adminSchoolId(adminUser)
        );

        wrapper.eq(
                OrderReview::getCampusId,
                adminCampusId(adminUser)
        );
    }

    private void applyAppealDataScope(
            LambdaQueryWrapper<ReviewAppeal> wrapper,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        wrapper.eq(
                ReviewAppeal::getSchoolId,
                adminSchoolId(adminUser)
        );

        wrapper.eq(
                ReviewAppeal::getCampusId,
                adminCampusId(adminUser)
        );
    }

    private void checkReviewDataScope(
            OrderReview review,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        if (!adminSchoolId(adminUser)
                .equals(review.getSchoolId())
                || !adminCampusId(adminUser)
                .equals(review.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权操作该评价"
            );
        }
    }

    private void checkAppealDataScope(
            ReviewAppeal appeal,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        if (!adminSchoolId(adminUser)
                .equals(appeal.getSchoolId())
                || !adminCampusId(adminUser)
                .equals(appeal.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权操作该评价申诉"
            );
        }
    }

    private OrderReview getExistingReview(
            Long reviewId) {

        validateReviewId(reviewId);

        OrderReview review =
                orderReviewMapper.selectById(
                        reviewId
                );

        if (review == null
                || isDeleted(review.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_NOT_FOUND,
                    "评价不存在"
            );
        }

        return review;
    }

    // =========================================================
    // JSON 与工具方法
    // =========================================================

    private List<String> parseTags(
            String tagsJson) {

        if (!StringUtils.hasText(tagsJson)) {
            return List.of();
        }

        try {
            return objectMapper.readValue(
                    tagsJson,
                    objectMapper.getTypeFactory()
                            .constructCollectionType(
                                    List.class,
                                    String.class
                            )
            );
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }

    private String buildRequestHash(
            Map<String, Object> params) {

        try {
            String json =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(params)
                    );

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] hash =
                    digest.digest(
                            json.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat.of().formatHex(hash);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    private void recordOperationLogSafely(
            AdminUser adminUser,
            String operationType,
            Long bizId,
            String bizNo,
            String operationDesc) {

        try {
            adminOperationLogService.recordSuccess(
                    adminUser,
                    "REVIEW_CREDIT",
                    operationType,
                    bizId,
                    bizNo,
                    operationDesc,
                    null
            );
        } catch (Exception ignored) {
            /*
             * 操作日志失败不能影响主业务。
             */
        }
    }

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}