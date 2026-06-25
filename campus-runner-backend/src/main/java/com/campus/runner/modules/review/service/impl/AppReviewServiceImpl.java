package com.campus.runner.modules.review.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.review.config.ReviewCreditMqProperties;
import com.campus.runner.modules.review.dto.CreditChangeCommand;
import com.campus.runner.modules.review.dto.ReviewAppealRequest;
import com.campus.runner.modules.review.dto.ReviewCreateRequest;
import com.campus.runner.modules.review.dto.ReviewPageQueryDTO;
import com.campus.runner.modules.review.entity.CreditRule;
import com.campus.runner.modules.review.entity.OrderReview;
import com.campus.runner.modules.review.entity.ReviewAppeal;
import com.campus.runner.modules.review.entity.ReviewEvidence;
import com.campus.runner.modules.review.enums.*;
import com.campus.runner.modules.review.mapper.OrderReviewMapper;
import com.campus.runner.modules.review.mapper.ReviewAppealMapper;
import com.campus.runner.modules.review.mapper.ReviewEvidenceMapper;
import com.campus.runner.modules.review.service.AppReviewService;
import com.campus.runner.modules.review.service.CreditCoreService;
import com.campus.runner.modules.review.support.ReviewCreditNoGenerator;
import com.campus.runner.modules.review.vo.*;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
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
 * App 端评价服务实现。
 *
 * 企业级关键点：
 * 1. 订单完成后才允许评价。
 * 2. 订单用户和接单跑腿员才允许评价。
 * 3. 同一订单同一角色只能评价一次。
 * 4. 提交评价使用 requestId + idempotent_record 幂等。
 * 5. order_review 唯一索引再次兜底防重复。
 * 6. 评价影响信用分统一调用 CreditCoreService。
 * 7. 评价证据单独落 review_evidence。
 * 8. 评价创建和申诉创建写 Outbox 事件。
 */
@Service
@RequiredArgsConstructor
public class AppReviewServiceImpl
        implements AppReviewService {

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long NOT_DELETED = 0L;

    private static final int DEFAULT_PAGE_NO = 1;

    private static final int DEFAULT_PAGE_SIZE = 10;

    private static final int MAX_PAGE_SIZE = 100;

    /**
     * 订单完成后 30 天内可评价和申诉。
     *
     * 当前用 order.updateTime 作为完成时间基准。
     * 如果你的 CampusOrder 有 completeTime/finishTime 字段，可以替换成更准确的字段。
     */
    private static final int REVIEW_DEADLINE_DAYS = 30;

    private static final String REVIEW_CREATE_KEY_PREFIX =
            "APP:REVIEW:CREATE:";

    private static final String REVIEW_APPEAL_KEY_PREFIX =
            "APP:REVIEW:APPEAL:";

    private static final String OP_REVIEW_CREATE =
            "APP_REVIEW_CREATE";

    private static final String OP_REVIEW_APPEAL_CREATE =
            "APP_REVIEW_APPEAL_CREATE";

    private static final String REVIEW_CREATED_EVENT_KEY_PREFIX =
            "ORDER_REVIEW_CREATED:";

    private static final String REVIEW_APPEAL_CREATED_EVENT_KEY_PREFIX =
            "REVIEW_APPEAL_CREATED:";

    private final CampusOrderMapper campusOrderMapper;

    private final OrderReviewMapper orderReviewMapper;

    private final ReviewEvidenceMapper reviewEvidenceMapper;

    private final ReviewAppealMapper reviewAppealMapper;

    private final CreditCoreService creditCoreService;

    private final OutboxEventCreateService outboxEventCreateService;

    private final IdempotentService idempotentService;

    private final ReviewCreditNoGenerator reviewCreditNoGenerator;

    private final ReviewCreditMqProperties reviewCreditMqProperties;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 查询订单评价状态
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public ReviewStatusVO getOrderReviewStatus(
            Long orderId) {

        Long currentUserId =
                getCurrentAppUserId();

        CampusOrder order =
                getExistingOrder(orderId);

        Integer currentRole =
                resolveCurrentRole(
                        order,
                        currentUserId
                );

        OrderReview currentReview =
                orderReviewMapper
                        .selectByOrderIdAndReviewerRole(
                                order.getId(),
                                currentRole
                        );

        OrderReview userReview =
                orderReviewMapper
                        .selectByOrderIdAndReviewerRole(
                                order.getId(),
                                ReviewRoleEnum.USER.getCode()
                        );

        OrderReview runnerReview =
                orderReviewMapper
                        .selectByOrderIdAndReviewerRole(
                                order.getId(),
                                ReviewRoleEnum.RUNNER.getCode()
                        );

        LocalDateTime deadline =
                calculateReviewDeadline(order);

        boolean completed =
                OrderStatusEnum.COMPLETED
                        .getCode()
                        .equals(order.getOrderStatus());

        boolean reviewed =
                currentReview != null
                        && !isDeleted(currentReview.getDeleted());

        String cannotReason = null;

        if (!completed) {
            cannotReason = "订单未完成，暂不能评价";
        } else if (reviewed) {
            cannotReason = "当前角色已评价，请勿重复评价";
        } else if (order.getRunnerId() == null) {
            cannotReason = "订单无跑腿员，不能评价";
        } else if (deadline != null
                && deadline.isBefore(LocalDateTime.now())) {
            cannotReason = "已超过评价期限";
        }

        return ReviewStatusVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .orderStatus(order.getOrderStatus())
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .currentRole(currentRole)
                .currentRoleText(
                        ReviewRoleEnum.getDesc(currentRole)
                )
                .reviewed(reviewed)
                .reviewId(
                        currentReview == null
                                ? null
                                : currentReview.getId()
                )
                .canReview(cannotReason == null)
                .cannotReviewReason(cannotReason)
                .reviewDeadline(deadline)
                .userReviewed(userReview != null)
                .userReviewId(
                        userReview == null
                                ? null
                                : userReview.getId()
                )
                .runnerReviewed(runnerReview != null)
                .runnerReviewId(
                        runnerReview == null
                                ? null
                                : runnerReview.getId()
                )
                .build();
    }

    // =========================================================
    // 2. 提交订单评价
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewVO createOrderReview(
            Long orderId,
            ReviewCreateRequest request) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeReviewCreateRequest(request);
        validateReviewCreateRequest(request);

        String idempotentKey =
                REVIEW_CREATE_KEY_PREFIX
                        + currentUserId
                        + ":"
                        + orderId
                        + ":"
                        + request.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                OP_REVIEW_CREATE,

                                "userId",
                                currentUserId,

                                "orderId",
                                orderId,

                                "requestId",
                                request.getRequestId(),

                                "rating",
                                request.getRating(),

                                "content",
                                defaultString(request.getContent()),

                                "tags",
                                request.getTags() == null
                                        ? List.of()
                                        : request.getTags(),

                                "anonymous",
                                Boolean.TRUE.equals(
                                        request.getAnonymous()
                                ),

                                "evidenceFileIds",
                                request.getEvidenceFileIds() == null
                                        ? List.of()
                                        : request.getEvidenceFileIds()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .REVIEW_CREATE
                        .getCode(),
                orderId,
                String.valueOf(orderId),
                requestHash,
                null,
                currentUserId,
                ReviewVO.class,
                () -> doCreateOrderReview(
                        orderId,
                        request,
                        currentUserId
                )
        );
    }

    private ReviewVO doCreateOrderReview(
            Long orderId,
            ReviewCreateRequest request,
            Long currentUserId) {

        CampusOrder order =
                getExistingOrder(orderId);

        Integer reviewerRole =
                resolveCurrentRole(
                        order,
                        currentUserId
                );

        validateCanCreateReview(
                order,
                reviewerRole
        );

        /*
         * 同一订单 + 同一评价角色只能评价一次。
         */
        OrderReview existing =
                orderReviewMapper
                        .selectByOrderIdAndReviewerRoleForUpdate(
                                order.getId(),
                                reviewerRole
                        );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_ALREADY_EXISTS,
                    "该订单当前角色已评价，请勿重复提交"
            );
        }

        Long revieweeId =
                resolveRevieweeId(
                        order,
                        reviewerRole
                );

        Integer revieweeRole =
                resolveRevieweeRole(
                        reviewerRole
                );

        CreditRule rule =
                creditCoreService
                        .resolveOrderReviewRule(
                                request.getRating()
                        );

        Integer creditImpact =
                rule.getChangeScore() == null
                        ? 0
                        : rule.getChangeScore();

        LocalDateTime now =
                LocalDateTime.now();

        OrderReview review =
                new OrderReview();

        review.setSchoolId(
                normalizeSchoolId(order.getSchoolId())
        );
        review.setCampusId(
                normalizeCampusId(order.getCampusId())
        );

        review.setReviewNo(
                reviewCreditNoGenerator.reviewNo()
        );

        review.setOrderId(order.getId());
        review.setOrderNo(order.getOrderNo());

        review.setReviewerId(currentUserId);
        review.setReviewerRole(reviewerRole);

        review.setRevieweeId(revieweeId);
        review.setRevieweeRole(revieweeRole);

        review.setRating(request.getRating());
        review.setContent(request.getContent());
        review.setTagsJson(
                serializeTags(request.getTags())
        );

        review.setAnonymousFlag(
                Boolean.TRUE.equals(request.getAnonymous())
                        ? 1
                        : 0
        );

        review.setVisibility(
                ReviewVisibilityEnum.VISIBLE.getCode()
        );

        review.setReviewStatus(
                ReviewStatusEnum.NORMAL.getCode()
        );

        review.setCreditImpact(creditImpact);

        LocalDateTime deadline =
                calculateReviewDeadline(order);

        review.setEditableUntil(deadline);
        review.setAppealDeadline(deadline);

        review.setVersion(0);
        review.setRequestId(request.getRequestId());

        review.setCreateTime(now);
        review.setUpdateTime(now);
        review.setCreateUser(currentUserId);
        review.setUpdateUser(currentUserId);
        review.setDeleted(0L);

        try {
            int rows =
                    orderReviewMapper.insert(review);

            if (rows != 1 || review.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单评价创建失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_ALREADY_EXISTS,
                    "该订单当前角色已评价，请勿重复提交"
            );
        }

        saveReviewEvidences(
                review,
                request.getEvidenceFileIds(),
                currentUserId
        );

        applyReviewCreditImpact(
                review,
                rule,
                currentUserId
        );

        createReviewCreatedOutboxEvent(review);

        return toReviewVO(
                review,
                reviewEvidenceMapper.selectByReviewId(
                        review.getId()
                ),
                false
        );
    }

    // =========================================================
    // 3. 查询我发出的评价
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<ReviewPageVO> pageGivenReviews(
            ReviewPageQueryDTO queryDTO) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeReviewPageQuery(queryDTO);

        LambdaQueryWrapper<OrderReview> wrapper =
                buildBaseReviewPageWrapper(queryDTO);

        wrapper.eq(
                OrderReview::getReviewerId,
                currentUserId
        );

        return pageReviews(
                wrapper,
                queryDTO,
                false
        );
    }

    // =========================================================
    // 4. 查询我收到的评价
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<ReviewPageVO> pageReceivedReviews(
            ReviewPageQueryDTO queryDTO) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeReviewPageQuery(queryDTO);

        LambdaQueryWrapper<OrderReview> wrapper =
                buildBaseReviewPageWrapper(queryDTO);

        wrapper.eq(
                OrderReview::getRevieweeId,
                currentUserId
        );

        return pageReviews(
                wrapper,
                queryDTO,
                true
        );
    }

    // =========================================================
    // 5. 查询跑腿员公开评价
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<ReviewPageVO> pageRunnerPublicReviews(
            Long runnerId,
            ReviewPageQueryDTO queryDTO) {

        if (runnerId == null || runnerId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "跑腿员ID不合法"
            );
        }

        normalizeReviewPageQuery(queryDTO);

        LambdaQueryWrapper<OrderReview> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OrderReview::getRevieweeId,
                runnerId
        );

        wrapper.eq(
                OrderReview::getRevieweeRole,
                ReviewRoleEnum.RUNNER.getCode()
        );

        wrapper.eq(
                OrderReview::getVisibility,
                ReviewVisibilityEnum.VISIBLE.getCode()
        );

        wrapper.eq(
                OrderReview::getReviewStatus,
                ReviewStatusEnum.NORMAL.getCode()
        );

        if (queryDTO.getRating() != null) {
            wrapper.eq(
                    OrderReview::getRating,
                    queryDTO.getRating()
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

        return pageReviews(
                wrapper,
                queryDTO,
                true
        );
    }

    // =========================================================
    // 6. 发起评价申诉
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReviewAppealVO createReviewAppeal(
            Long reviewId,
            ReviewAppealRequest request) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeReviewAppealRequest(request);
        validateReviewAppealRequest(request);

        String idempotentKey =
                REVIEW_APPEAL_KEY_PREFIX
                        + currentUserId
                        + ":"
                        + reviewId
                        + ":"
                        + request.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                OP_REVIEW_APPEAL_CREATE,

                                "userId",
                                currentUserId,

                                "reviewId",
                                reviewId,

                                "requestId",
                                request.getRequestId(),

                                "reasonType",
                                request.getReasonType(),

                                "reason",
                                request.getReason(),

                                "evidenceFileIds",
                                request.getEvidenceFileIds() == null
                                        ? List.of()
                                        : request.getEvidenceFileIds()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .REVIEW_APPEAL_CREATE
                        .getCode(),
                reviewId,
                String.valueOf(reviewId),
                requestHash,
                null,
                currentUserId,
                ReviewAppealVO.class,
                () -> doCreateReviewAppeal(
                        reviewId,
                        request,
                        currentUserId
                )
        );
    }

    private ReviewAppealVO doCreateReviewAppeal(
            Long reviewId,
            ReviewAppealRequest request,
            Long currentUserId) {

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

        /*
         * 只能被评价方申诉。
         */
        if (!currentUserId.equals(
                review.getRevieweeId())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_APPEAL_FORBIDDEN,
                    "只能被评价方发起评价申诉"
            );
        }

        if (!ReviewVisibilityEnum.VISIBLE
                .getCode()
                .equals(review.getVisibility())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_VISIBILITY_NOT_ALLOWED,
                    "当前评价不可见，不能申诉"
            );
        }

        if (review.getAppealDeadline() != null
                && review.getAppealDeadline()
                .isBefore(LocalDateTime.now())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_DEADLINE_EXPIRED,
                    "已超过评价申诉期限"
            );
        }

        ReviewAppeal processingAppeal =
                reviewAppealMapper
                        .selectProcessingByReviewId(
                                review.getId()
                        );

        if (processingAppeal != null) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_APPEAL_PROCESSING_EXISTS,
                    "该评价存在处理中申诉"
            );
        }

        String activeKey =
                buildAppealActiveKey(review.getId());

        ReviewAppeal activeAppeal =
                reviewAppealMapper
                        .selectByActiveKeyForUpdate(
                                activeKey
                        );

        if (activeAppeal != null
                && !isDeleted(activeAppeal.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_APPEAL_PROCESSING_EXISTS,
                    "该评价存在处理中申诉"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        ReviewAppeal appeal =
                new ReviewAppeal();

        appeal.setSchoolId(review.getSchoolId());
        appeal.setCampusId(review.getCampusId());

        appeal.setAppealNo(
                reviewCreditNoGenerator.reviewAppealNo()
        );

        appeal.setActiveKey(activeKey);

        appeal.setReviewId(review.getId());
        appeal.setOrderId(review.getOrderId());
        appeal.setOrderNo(review.getOrderNo());

        appeal.setAppellantId(currentUserId);
        appeal.setAppellantRole(
                review.getRevieweeRole()
        );

        appeal.setReasonType(request.getReasonType());
        appeal.setReason(request.getReason());

        appeal.setAppealStatus(
                ReviewAppealStatusEnum.PENDING.getCode()
        );

        appeal.setDecision(null);
        appeal.setHandleResult(null);
        appeal.setCreditCorrection(0);
        appeal.setHandlerAdminId(null);
        appeal.setHandleTime(null);

        appeal.setVersion(0);
        appeal.setRequestId(request.getRequestId());

        appeal.setCreateTime(now);
        appeal.setUpdateTime(now);
        appeal.setCreateUser(currentUserId);
        appeal.setUpdateUser(currentUserId);
        appeal.setDeleted(0L);

        try {
            int rows =
                    reviewAppealMapper.insert(appeal);

            if (rows != 1 || appeal.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "评价申诉创建失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_APPEAL_PROCESSING_EXISTS,
                    "该评价存在处理中申诉"
            );
        }

        markReviewAppealProcessing(
                review,
                currentUserId
        );

        /*
         * 申诉创建时给申诉人信用账户累计 appeal_count。
         * changeScore = 0，只记录事实，不改变分数。
         */
        applyAppealCreateCreditRecord(
                appeal,
                currentUserId
        );

        createReviewAppealCreatedOutboxEvent(appeal);

        return toReviewAppealVO(
                appeal,
                review
        );
    }

    // =========================================================
    // 信用分影响
    // =========================================================

    private void applyReviewCreditImpact(
            OrderReview review,
            CreditRule rule,
            Long operatorId) {

        int changeScore =
                rule.getChangeScore() == null
                        ? 0
                        : rule.getChangeScore();

        Integer changeType;

        if (changeScore > 0) {
            changeType =
                    CreditChangeTypeEnum
                            .REVIEW_POSITIVE
                            .getCode();
        } else if (changeScore < 0) {
            changeType =
                    CreditChangeTypeEnum
                            .REVIEW_NEGATIVE
                            .getCode();
        } else {
            changeType =
                    CreditChangeTypeEnum
                            .REVIEW_NEUTRAL
                            .getCode();
        }

        CreditChangeCommand command =
                new CreditChangeCommand();

        command.setSchoolId(review.getSchoolId());
        command.setCampusId(review.getCampusId());

        command.setUserId(review.getRevieweeId());
        command.setSubjectRole(review.getRevieweeRole());

        command.setRuleCode(rule.getRuleCode());
        command.setChangeType(changeType);
        command.setChangeScore(changeScore);

        command.setBizType(
                CreditBizTypeConstant.ORDER_REVIEW
        );
        command.setBizId(review.getId());
        command.setBizNo(review.getReviewNo());

        command.setIdempotentKey(
                CreditBizTypeConstant.ORDER_REVIEW
                        + ":"
                        + review.getId()
        );

        command.setRequestId(review.getRequestId());

        command.setReason(
                "订单评价影响信用分，订单号："
                        + review.getOrderNo()
        );

        command.setOperatorType(
                review.getReviewerRole()
        );
        command.setOperatorId(operatorId);

        command.setExtra(
                Map.of(
                        "orderId",
                        review.getOrderId(),
                        "orderNo",
                        review.getOrderNo(),
                        "reviewId",
                        review.getId(),
                        "reviewNo",
                        review.getReviewNo(),
                        "rating",
                        review.getRating()
                )
        );

        command.setIncreaseTotalReviewCount(true);
        command.setIncreasePositiveCount(changeScore > 0);
        command.setIncreaseNegativeCount(changeScore < 0);

        creditCoreService.applyCreditChange(command);
    }

    private void applyAppealCreateCreditRecord(
            ReviewAppeal appeal,
            Long operatorId) {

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

        command.setChangeScore(0);

        command.setBizType(
                CreditBizTypeConstant.REVIEW_APPEAL
        );
        command.setBizId(appeal.getId());
        command.setBizNo(appeal.getAppealNo());

        command.setIdempotentKey(
                CreditBizTypeConstant.REVIEW_APPEAL
                        + ":CREATE:"
                        + appeal.getId()
        );

        command.setRequestId(appeal.getRequestId());

        command.setReason(
                "发起评价申诉，累计申诉次数"
        );

        command.setOperatorType(
                appeal.getAppellantRole()
        );
        command.setOperatorId(operatorId);

        command.setExtra(
                Map.of(
                        "appealId",
                        appeal.getId(),
                        "appealNo",
                        appeal.getAppealNo(),
                        "reviewId",
                        appeal.getReviewId(),
                        "orderNo",
                        appeal.getOrderNo()
                )
        );

        command.setIncreaseAppealCount(true);

        creditCoreService.applyCreditChange(command);
    }

    // =========================================================
    // Outbox 事件
    // =========================================================

    private void createReviewCreatedOutboxEvent(
            OrderReview review) {

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(review.getSchoolId());
        command.setCampusId(review.getCampusId());

        command.setEventKey(
                REVIEW_CREATED_EVENT_KEY_PREFIX
                        + review.getId()
        );

        command.setEventType(
                ReviewOutboxEventTypeConstant.REVIEW_CREATED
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
                        .getReviewCreatedTag()
        );

        command.setMqKeys(
                "ORDER_REVIEW:"
                        + review.getId()
                        + ":ORDER:"
                        + review.getOrderId()
        );

        command.setPayload(
                Map.of(
                        "reviewId",
                        review.getId(),
                        "reviewNo",
                        review.getReviewNo(),
                        "orderId",
                        review.getOrderId(),
                        "orderNo",
                        review.getOrderNo(),
                        "reviewerId",
                        review.getReviewerId(),
                        "reviewerRole",
                        review.getReviewerRole(),
                        "revieweeId",
                        review.getRevieweeId(),
                        "revieweeRole",
                        review.getRevieweeRole(),
                        "rating",
                        review.getRating(),
                        "creditImpact",
                        review.getCreditImpact()
                )
        );

        command.setScheduledTime(LocalDateTime.now());
        command.setMaxRetryCount(
                reviewCreditMqProperties
                        .getMaxPublishRetryCount()
        );
        command.setOperatorId(review.getReviewerId());

        outboxEventCreateService.createOrGetEvent(command);
    }

    private void createReviewAppealCreatedOutboxEvent(
            ReviewAppeal appeal) {

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(appeal.getSchoolId());
        command.setCampusId(appeal.getCampusId());

        command.setEventKey(
                REVIEW_APPEAL_CREATED_EVENT_KEY_PREFIX
                        + appeal.getId()
        );

        command.setEventType(
                ReviewOutboxEventTypeConstant
                        .REVIEW_APPEAL_CREATED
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
                        .getReviewAppealCreatedTag()
        );

        command.setMqKeys(
                "REVIEW_APPEAL:"
                        + appeal.getId()
                        + ":REVIEW:"
                        + appeal.getReviewId()
        );

        command.setPayload(
                Map.of(
                        "appealId",
                        appeal.getId(),
                        "appealNo",
                        appeal.getAppealNo(),
                        "reviewId",
                        appeal.getReviewId(),
                        "orderId",
                        appeal.getOrderId(),
                        "orderNo",
                        appeal.getOrderNo(),
                        "appellantId",
                        appeal.getAppellantId(),
                        "appellantRole",
                        appeal.getAppellantRole(),
                        "reasonType",
                        appeal.getReasonType()
                )
        );

        command.setScheduledTime(LocalDateTime.now());
        command.setMaxRetryCount(
                reviewCreditMqProperties
                        .getMaxPublishRetryCount()
        );
        command.setOperatorId(appeal.getAppellantId());

        outboxEventCreateService.createOrGetEvent(command);
    }

    // =========================================================
    // 评价证据
    // =========================================================

    private void saveReviewEvidences(
            OrderReview review,
            List<Long> evidenceFileIds,
            Long uploaderId) {

        if (evidenceFileIds == null
                || evidenceFileIds.isEmpty()) {
            return;
        }

        int sortNo = 1;
        LocalDateTime now =
                LocalDateTime.now();

        for (Long fileId : evidenceFileIds) {
            if (fileId == null || fileId <= 0) {
                throw new BusinessException(
                        ErrorCodeEnum.REVIEW_EVIDENCE_INVALID,
                        "评价证据文件ID不合法"
                );
            }

            ReviewEvidence evidence =
                    new ReviewEvidence();

            evidence.setSchoolId(review.getSchoolId());
            evidence.setCampusId(review.getCampusId());

            evidence.setReviewId(review.getId());
            evidence.setFileId(fileId);
            evidence.setUploaderId(uploaderId);
            evidence.setEvidenceType(
                    ReviewEvidenceTypeEnum.IMAGE.getCode()
            );
            evidence.setSortNo(sortNo++);

            evidence.setCreateTime(now);
            evidence.setUpdateTime(now);
            evidence.setCreateUser(uploaderId);
            evidence.setUpdateUser(uploaderId);
            evidence.setDeleted(0L);

            reviewEvidenceMapper.insert(evidence);
        }
    }

    // =========================================================
    // 状态更新
    // =========================================================

    private void markReviewAppealProcessing(
            OrderReview review,
            Long operatorId) {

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

        wrapper.eq(
                OrderReview::getReviewStatus,
                ReviewStatusEnum.NORMAL.getCode()
        );

        wrapper.set(
                OrderReview::getReviewStatus,
                ReviewStatusEnum.APPEAL_PROCESSING.getCode()
        );

        wrapper.set(
                OrderReview::getUpdateTime,
                now
        );

        wrapper.set(
                OrderReview::getUpdateUser,
                operatorId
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
                    "评价状态已变化，无法发起申诉"
            );
        }
    }

    // =========================================================
    // 分页通用
    // =========================================================

    private LambdaQueryWrapper<OrderReview> buildBaseReviewPageWrapper(
            ReviewPageQueryDTO queryDTO) {

        LambdaQueryWrapper<OrderReview> wrapper =
                new LambdaQueryWrapper<>();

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

        if (queryDTO.getRating() != null) {
            wrapper.eq(
                    OrderReview::getRating,
                    queryDTO.getRating()
            );
        }

        if (queryDTO.getVisibility() != null) {
            wrapper.eq(
                    OrderReview::getVisibility,
                    queryDTO.getVisibility()
            );
        }

        if (queryDTO.getReviewStatus() != null) {
            wrapper.eq(
                    OrderReview::getReviewStatus,
                    queryDTO.getReviewStatus()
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

        return wrapper;
    }

    private PageResult<ReviewPageVO> pageReviews(
            LambdaQueryWrapper<OrderReview> wrapper,
            ReviewPageQueryDTO queryDTO,
            boolean maskAnonymousReviewer) {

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
                                        maskAnonymousReviewer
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
                .decisionText(null)
                .handleResult(appeal.getHandleResult())
                .creditCorrection(appeal.getCreditCorrection())
                .handlerAdminId(appeal.getHandlerAdminId())
                .handlerAdminName(null)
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

    // =========================================================
    // 校验
    // =========================================================

    private void validateCanCreateReview(
            CampusOrder order,
            Integer reviewerRole) {

        if (!OrderStatusEnum.COMPLETED
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_ORDER_NOT_COMPLETED,
                    "订单未完成，不能评价"
            );
        }

        if (order.getRunnerId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_STATUS_NOT_ALLOWED,
                    "订单无跑腿员，不能评价"
            );
        }

        LocalDateTime deadline =
                calculateReviewDeadline(order);

        if (deadline != null
                && deadline.isBefore(LocalDateTime.now())) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_DEADLINE_EXPIRED,
                    "已超过评价期限"
            );
        }

        if (!ReviewRoleEnum.isValid(reviewerRole)) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_STATUS_NOT_ALLOWED,
                    "当前角色不允许评价"
            );
        }
    }

    private void validateReviewCreateRequest(
            ReviewCreateRequest request) {

        validateRequestId(request.getRequestId());

        if (request.getRating() == null
                || request.getRating() < 1
                || request.getRating() > 5) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_RATING_INVALID,
                    "评分必须在1到5之间"
            );
        }

        if (StringUtils.hasText(request.getContent())
                && request.getContent().length() > 1000) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "评价内容长度不能超过1000位"
            );
        }

        if (request.getTags() != null
                && request.getTags().size() > 10) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "评价标签不能超过10个"
            );
        }

        if (request.getEvidenceFileIds() != null
                && request.getEvidenceFileIds().size() > 9) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_EVIDENCE_INVALID,
                    "评价证据不能超过9个"
            );
        }
    }

    private void validateReviewAppealRequest(
            ReviewAppealRequest request) {

        validateRequestId(request.getRequestId());

        if (!ReviewAppealReasonTypeEnum.isValid(
                request.getReasonType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉原因类型不合法"
            );
        }

        if (!StringUtils.hasText(request.getReason())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉原因不能为空"
            );
        }

        if (request.getReason().length() > 1000) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉原因长度不能超过1000位"
            );
        }

        if (request.getEvidenceFileIds() != null
                && request.getEvidenceFileIds().size() > 9) {

            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_EVIDENCE_INVALID,
                    "申诉证据不能超过9个"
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

    // =========================================================
    // 参数标准化
    // =========================================================

    private void normalizeReviewCreateRequest(
            ReviewCreateRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "评价请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setContent(
                trimToNull(request.getContent())
        );

        if (request.getTags() == null) {
            request.setTags(List.of());
        }

        List<String> normalizedTags =
                request.getTags()
                        .stream()
                        .filter(StringUtils::hasText)
                        .map(String::trim)
                        .distinct()
                        .toList();

        request.setTags(normalizedTags);

        if (request.getEvidenceFileIds() == null) {
            request.setEvidenceFileIds(List.of());
        }
    }

    private void normalizeReviewAppealRequest(
            ReviewAppealRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "评价申诉请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setReason(
                trimToNull(request.getReason())
        );

        if (request.getEvidenceFileIds() == null) {
            request.setEvidenceFileIds(List.of());
        }
    }

    private void normalizeReviewPageQuery(
            ReviewPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分页查询参数不能为空"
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

    // =========================================================
    // 订单与角色
    // =========================================================

    private CampusOrder getExistingOrder(
            Long orderId) {

        if (orderId == null || orderId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单ID不合法"
            );
        }

        CampusOrder order =
                campusOrderMapper.selectById(orderId);

        if (order == null
                || isDeleted(order.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_NOT_FOUND,
                    "订单不存在"
            );
        }

        return order;
    }

    private Integer resolveCurrentRole(
            CampusOrder order,
            Long currentUserId) {

        if (currentUserId.equals(order.getUserId())) {
            return ReviewRoleEnum.USER.getCode();
        }

        if (order.getRunnerId() != null
                && currentUserId.equals(
                order.getRunnerId())) {

            return ReviewRoleEnum.RUNNER.getCode();
        }

        throw new BusinessException(
                ErrorCodeEnum.FORBIDDEN,
                "无权查看或评价该订单"
        );
    }

    private Long resolveRevieweeId(
            CampusOrder order,
            Integer reviewerRole) {

        if (ReviewRoleEnum.USER
                .getCode()
                .equals(reviewerRole)) {

            if (order.getRunnerId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.REVIEW_STATUS_NOT_ALLOWED,
                        "订单无跑腿员，不能评价"
                );
            }

            return order.getRunnerId();
        }

        if (ReviewRoleEnum.RUNNER
                .getCode()
                .equals(reviewerRole)) {

            return order.getUserId();
        }

        throw new BusinessException(
                ErrorCodeEnum.REVIEW_STATUS_NOT_ALLOWED,
                "评价角色不合法"
        );
    }

    private Integer resolveRevieweeRole(
            Integer reviewerRole) {

        if (ReviewRoleEnum.USER
                .getCode()
                .equals(reviewerRole)) {
            return ReviewRoleEnum.RUNNER.getCode();
        }

        if (ReviewRoleEnum.RUNNER
                .getCode()
                .equals(reviewerRole)) {
            return ReviewRoleEnum.USER.getCode();
        }

        throw new BusinessException(
                ErrorCodeEnum.REVIEW_STATUS_NOT_ALLOWED,
                "评价角色不合法"
        );
    }

    private LocalDateTime calculateReviewDeadline(
            CampusOrder order) {

        LocalDateTime baseTime =
                order.getUpdateTime() == null
                        ? order.getCreateTime()
                        : order.getUpdateTime();

        if (baseTime == null) {
            return null;
        }

        return baseTime.plusDays(
                REVIEW_DEADLINE_DAYS
        );
    }

    // =========================================================
    // JSON
    // =========================================================

    private String serializeTags(
            List<String> tags) {

        if (tags == null || tags.isEmpty()) {
            return null;
        }

        try {
            return objectMapper.writeValueAsString(tags);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "评价标签序列化失败"
            );
        }
    }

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

    // =========================================================
    // 工具方法
    // =========================================================

    private Long getCurrentAppUserId() {

        Object loginId;

        try {
            loginId =
                    StpKit.APP.getLoginId();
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

        try {
            return Long.valueOf(
                    loginId.toString()
            );
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "登录用户ID不合法"
            );
        }
    }

    private String buildAppealActiveKey(
            Long reviewId) {

        return "REVIEW:" + reviewId;
    }

    private Long normalizeSchoolId(Long schoolId) {
        return schoolId == null || schoolId <= 0
                ? DEFAULT_SCHOOL_ID
                : schoolId;
    }

    private Long normalizeCampusId(Long campusId) {
        return campusId == null || campusId <= 0
                ? DEFAULT_CAMPUS_ID
                : campusId;
    }

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }

    private String orderStatusText(Integer code) {
        if (code == null) {
            return "";
        }

        for (OrderStatusEnum item : OrderStatusEnum.values()) {
            if (item.getCode().equals(code)) {
                return item.getDesc();
            }
        }

        return "";
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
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
}