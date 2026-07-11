package com.campus.runner.modules.dispatch.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.dispatch.dto.RunnerRecommendationFeedbackDTO;
import com.campus.runner.modules.dispatch.dto.RunnerRecommendationQueryDTO;
import com.campus.runner.modules.dispatch.engine.DispatchCandidateScoreContext;
import com.campus.runner.modules.dispatch.engine.DispatchCandidateScoreEngine;
import com.campus.runner.modules.dispatch.engine.DispatchCandidateScoreResult;
import com.campus.runner.modules.dispatch.entity.DispatchConfig;
import com.campus.runner.modules.dispatch.entity.RunnerOrderRecommendation;
import com.campus.runner.modules.dispatch.entity.RunnerRecommendationFeedback;
import com.campus.runner.modules.dispatch.enums.DispatchEnabledStatusEnum;
import com.campus.runner.modules.dispatch.enums.RecommendationFeedbackTypeEnum;
import com.campus.runner.modules.dispatch.enums.RecommendationStatusEnum;
import com.campus.runner.modules.dispatch.mapper.DispatchConfigMapper;
import com.campus.runner.modules.dispatch.mapper.RunnerOrderRecommendationMapper;
import com.campus.runner.modules.dispatch.mapper.RunnerRecommendationFeedbackMapper;
import com.campus.runner.modules.dispatch.service.AppDispatchService;
import com.campus.runner.modules.dispatch.support.DispatchNoGenerator;
import com.campus.runner.modules.dispatch.vo.RecommendationFeedbackVO;
import com.campus.runner.modules.dispatch.vo.RunnerOrderRecommendationListVO;
import com.campus.runner.modules.dispatch.vo.RunnerOrderRecommendationVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.enums.OrderFundStatusEnum;
import com.campus.runner.modules.order.enums.OrderPayStatusEnum;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.realtime.entity.RunnerLocationLatest;
import com.campus.runner.modules.realtime.mapper.RunnerLocationLatestMapper;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import com.campus.runner.modules.runner.mapper.RunnerProfileMapper;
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
import java.util.*;

/**
 * 小程序端智能派单与订单推荐 Service 实现。
 *
 * 覆盖 AppDispatch 2 个接口：
 * 1. 查询个性化订单推荐。
 * 2. 反馈订单推荐行为。
 *
 * 企业级关键点：
 * 1. 推荐列表使用 Redis 缓存，降低小程序首页高频查询压力。
 * 2. 推荐结果落库，后续可以做推荐效果分析。
 * 3. 推荐反馈使用 requestId 幂等，防止按钮重复点击。
 * 4. 推荐反馈使用 Redis 短锁，防止极短时间重复提交。
 * 5. 推荐算法第一版复用规则评分引擎，后续可替换为 ML 模型。
 */
@Service
@RequiredArgsConstructor
public class AppDispatchServiceImpl
        implements AppDispatchService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer RUNNER_STATUS_NORMAL = 1;

    private static final Integer CAN_ACCEPT_ORDER = 1;

    private static final String FEEDBACK_KEY_PREFIX =
            "APP_DISPATCH:RECOMMENDATION_FEEDBACK:";

    private final CampusOrderMapper campusOrderMapper;

    private final RunnerProfileMapper runnerProfileMapper;

    private final CampusLocationDictMapper campusLocationDictMapper;

    private final RunnerLocationLatestMapper runnerLocationLatestMapper;

    private final DispatchConfigMapper dispatchConfigMapper;

    private final RunnerOrderRecommendationMapper recommendationMapper;

    private final RunnerRecommendationFeedbackMapper feedbackMapper;

    private final DispatchCacheService dispatchCacheService;

    private final DispatchCandidateScoreEngine scoreEngine;

    private final IdempotentService idempotentService;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 查询个性化订单推荐
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RunnerOrderRecommendationListVO listRecommendations(
            RunnerRecommendationQueryDTO queryDTO) {

        Long runnerId =
                getCurrentAppUserId();

        RunnerProfile runner =
                getAvailableRunnerOrThrow(runnerId);

        normalizeRecommendationQuery(queryDTO);

        Integer limit =
                queryDTO.getLimit();

        if (!Boolean.TRUE.equals(queryDTO.getRefresh())) {
            RunnerOrderRecommendationListVO cached =
                    dispatchCacheService.getRecommendationList(
                            runnerId,
                            limit
                    );

            if (cached != null) {
                cached.setFromCache(true);
                return cached;
            }
        }

        /*
         * 如果跑腿员当前已经有进行中的订单，
         * 第一版不再给他推荐新单，避免并发接太多单。
         */
        if (isRunnerBusy(runnerId)) {
            RunnerOrderRecommendationListVO empty =
                    new RunnerOrderRecommendationListVO();

            empty.setRunnerId(runnerId);
            empty.setTotal(0);
            empty.setFromCache(false);
            empty.setRecords(List.of());

            dispatchCacheService.putRecommendationList(
                    runnerId,
                    limit,
                    empty
            );

            return empty;
        }

        DispatchConfig config =
                getDispatchConfigWithCache(
                        runner.getSchoolId(),
                        runner.getCampusId()
                );

        if (!DispatchEnabledStatusEnum.ENABLED
                .getCode()
                .equals(config.getEnabled())
                || !DispatchEnabledStatusEnum.ENABLED
                .getCode()
                .equals(config.getRecommendEnabled())) {

            RunnerOrderRecommendationListVO empty =
                    new RunnerOrderRecommendationListVO();

            empty.setRunnerId(runnerId);
            empty.setTotal(0);
            empty.setFromCache(false);
            empty.setRecords(List.of());

            return empty;
        }

        List<RunnerOrderRecommendationVO> records =
                calculateAndPersistRecommendations(
                        runner,
                        config,
                        limit
                );

        RunnerOrderRecommendationListVO vo =
                new RunnerOrderRecommendationListVO();

        vo.setRunnerId(runnerId);
        vo.setTotal(records.size());
        vo.setFromCache(false);
        vo.setRecords(records);

        dispatchCacheService.putRecommendationList(
                runnerId,
                limit,
                vo
        );

        return vo;
    }

    // =========================================================
    // 2. 推荐行为反馈
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RecommendationFeedbackVO feedbackRecommendation(
            Long recommendationId,
            RunnerRecommendationFeedbackDTO feedbackDTO) {

        Long runnerId =
                getCurrentAppUserId();

        normalizeFeedbackDTO(feedbackDTO);
        validateFeedbackDTO(feedbackDTO);

        /*
         * Redis 短锁：
         * 防止用户极短时间连续点击同一个按钮。
         *
         * 注意：
         * 真正长期幂等仍然依赖 idempotent_record。
         */
        boolean locked =
                dispatchCacheService.tryAcquireFeedbackLock(
                        runnerId,
                        recommendationId
                );

        if (!locked) {
            throw new BusinessException(
                    ErrorCodeEnum.TOO_MANY_REQUESTS,
                    "推荐反馈提交过于频繁"
            );
        }

        String idempotentKey =
                FEEDBACK_KEY_PREFIX
                        + runnerId
                        + ":"
                        + recommendationId
                        + ":"
                        + feedbackDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operation", "RECOMMENDATION_FEEDBACK",
                                "runnerId", runnerId,
                                "recommendationId", recommendationId,
                                "requestId", feedbackDTO.getRequestId(),
                                "feedbackType", feedbackDTO.getFeedbackType(),
                                "feedbackRemark", defaultString(feedbackDTO.getFeedbackRemark())
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .DISPATCH_RECOMMENDATION_FEEDBACK
                        .getCode(),
                recommendationId,
                String.valueOf(recommendationId),
                requestHash,
                null,
                runnerId,
                RecommendationFeedbackVO.class,
                () -> doFeedbackRecommendation(
                        recommendationId,
                        runnerId,
                        feedbackDTO
                )
        );
    }

    private RecommendationFeedbackVO doFeedbackRecommendation(
            Long recommendationId,
            Long runnerId,
            RunnerRecommendationFeedbackDTO feedbackDTO) {

        if (recommendationId == null || recommendationId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "推荐记录ID不合法"
            );
        }

        RunnerOrderRecommendation recommendation =
                recommendationMapper.selectByIdForUpdate(
                        recommendationId
                );

        if (recommendation == null
                || isDeleted(recommendation.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RECOMMENDATION_NOT_FOUND
            );
        }

        if (!runnerId.equals(
                recommendation.getRunnerId())) {

            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RECOMMENDATION_FORBIDDEN
            );
        }

        if (recommendation.getExpireTime() != null
                && recommendation.getExpireTime()
                .isBefore(LocalDateTime.now())) {

            markRecommendationExpired(
                    recommendation,
                    runnerId
            );

            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RECOMMENDATION_EXPIRED
            );
        }

        RunnerRecommendationFeedback feedback =
                new RunnerRecommendationFeedback();

        feedback.setSchoolId(recommendation.getSchoolId());
        feedback.setCampusId(recommendation.getCampusId());
        feedback.setFeedbackNo(
                DispatchNoGenerator.feedbackNo()
        );
        feedback.setRequestId(feedbackDTO.getRequestId());
        feedback.setRecommendationId(recommendation.getId());
        feedback.setRecommendationNo(recommendation.getRecommendationNo());
        feedback.setRunnerId(runnerId);
        feedback.setOrderId(recommendation.getOrderId());
        feedback.setOrderNo(recommendation.getOrderNo());
        feedback.setFeedbackType(feedbackDTO.getFeedbackType());
        feedback.setFeedbackRemark(feedbackDTO.getFeedbackRemark());
        feedback.setCreateUser(runnerId);
        feedback.setUpdateUser(runnerId);
        feedback.setDeleted(NOT_DELETED);

        try {
            int rows =
                    feedbackMapper.insert(feedback);

            if (rows != 1 || feedback.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "推荐反馈保存失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            RunnerRecommendationFeedback existing =
                    feedbackMapper.selectByRunnerRequestId(
                            runnerId,
                            feedbackDTO.getRequestId()
                    );

            if (existing == null) {
                throw exception;
            }

            return toFeedbackVO(existing);
        }

        updateRecommendationStatusByFeedback(
                recommendation,
                feedbackDTO.getFeedbackType(),
                runnerId
        );

        /*
         * 推荐状态变化后，清理推荐列表缓存。
         */
        dispatchCacheService.evictRecommendationList(
                runnerId,
                10
        );

        return toFeedbackVO(feedback);
    }

    // =========================================================
    // 推荐计算
    // =========================================================

    private List<RunnerOrderRecommendationVO> calculateAndPersistRecommendations(
            RunnerProfile runner,
            DispatchConfig config,
            Integer limit) {

        List<CampusOrder> orders =
                listRecommendableOrders(
                        runner,
                        limit * 5
                );

        if (orders.isEmpty()) {
            return List.of();
        }

        RunnerLocationLatest latestLocation =
                runnerLocationLatestMapper
                        .selectLatestByRunnerId(
                                runner.getUserId()
                        );

        final CampusLocationDict dormLocation =
                runner.getDormLocationId() == null
                        ? null
                        : campusLocationDictMapper.selectById(
                        runner.getDormLocationId()
                );

        /*
         * 不使用 Stream + Comparator.comparing。
         * 原因：
         * 有些 Java 版本或 IDE 泛型推断会把 item 推断成 Object，
         * 导致无法解析 item.score()。
         */
        List<RecommendationScoreHolder> holders =
                new ArrayList<>();

        for (CampusOrder order : orders) {
            RecommendationScoreHolder holder =
                    calculateRecommendation(
                            runner,
                            config,
                            order,
                            latestLocation,
                            dormLocation
                    );

            if (holder != null) {
                holders.add(holder);
            }
        }

        /*
         * 按推荐分倒序排序。
         * 分数越高，越靠前。
         */
        holders.sort((left, right) ->
                right.score()
                        .getTotalScore()
                        .compareTo(
                                left.score()
                                        .getTotalScore()
                        )
        );

        List<RunnerOrderRecommendationVO> result =
                new ArrayList<>();

        for (RecommendationScoreHolder holder : holders) {
            if (result.size() >= limit) {
                break;
            }

            RunnerOrderRecommendationVO vo =
                    persistRecommendation(
                            runner,
                            config,
                            holder
                    );

            if (vo != null) {
                result.add(vo);
            }
        }

        return result;
    }

    private RecommendationScoreHolder calculateRecommendation(
            RunnerProfile runner,
            DispatchConfig config,
            CampusOrder order,
            RunnerLocationLatest latestLocation,
            CampusLocationDict dormLocation) {

        CampusLocationDict targetLocation =
                getDispatchTargetLocation(order);

        DispatchCandidateScoreContext context =
                DispatchCandidateScoreContext
                        .builder()
                        .config(config)
                        .order(order)
                        .pickupLocation(targetLocation)
                        .runnerProfile(runner)
                        .runnerLatestLocation(latestLocation)
                        .runnerDormLocation(dormLocation)
                        .build();

        DispatchCandidateScoreResult score =
                scoreEngine.calculate(context);

        if (!Boolean.TRUE.equals(
                score.getWithinDispatchDistance())) {
            return null;
        }

        return new RecommendationScoreHolder(
                order,
                score
        );
    }

    private RunnerOrderRecommendationVO persistRecommendation(
            RunnerProfile runner,
            DispatchConfig config,
            RecommendationScoreHolder holder) {

        CampusOrder order =
                holder.order();

        DispatchCandidateScoreResult score =
                holder.score();

        RunnerOrderRecommendation existing =
                recommendationMapper.selectByRunnerOrder(
                        runner.getUserId(),
                        order.getId()
                );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {

            /*
             * 已忽略、已接单的推荐，不再反复推给跑腿员。
             */
            if (RecommendationStatusEnum.IGNORED
                    .getCode()
                    .equals(existing.getRecommendStatus())
                    || RecommendationStatusEnum.ACCEPTED
                    .getCode()
                    .equals(existing.getRecommendStatus())) {
                return null;
            }

            updateExistingRecommendation(
                    existing,
                    config,
                    score,
                    runner.getUserId()
            );

            RunnerOrderRecommendation updated =
                    recommendationMapper.selectById(
                            existing.getId()
                    );

            return toRecommendationVO(
                    updated,
                    order
            );
        }

        RunnerOrderRecommendation recommendation =
                new RunnerOrderRecommendation();

        recommendation.setSchoolId(order.getSchoolId());
        recommendation.setCampusId(order.getCampusId());
        recommendation.setRecommendationNo(
                DispatchNoGenerator.recommendationNo()
        );
        recommendation.setRunnerId(runner.getUserId());
        recommendation.setOrderId(order.getId());
        recommendation.setOrderNo(order.getOrderNo());
        recommendation.setRecommendScore(score.getTotalScore());
        recommendation.setDistanceMeters(score.getDistanceMeters());
        recommendation.setReasonText(score.getReasonText());
        recommendation.setModelVersion(
                config.getActiveModelVersion()
        );
        recommendation.setRecommendStatus(
                RecommendationStatusEnum
                        .VALID
                        .getCode()
        );
        recommendation.setExpireTime(
                LocalDateTime.now()
                        .plusSeconds(
                                safeSeconds(
                                        config.getRecommendCacheSeconds(),
                                        60
                                )
                        )
        );
        recommendation.setVersion(0);
        recommendation.setCreateUser(runner.getUserId());
        recommendation.setUpdateUser(runner.getUserId());
        recommendation.setDeleted(NOT_DELETED);

        try {
            int rows =
                    recommendationMapper.insert(
                            recommendation
                    );

            if (rows != 1
                    || recommendation.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单推荐保存失败"
                );
            }

            return toRecommendationVO(
                    recommendation,
                    order
            );

        } catch (DuplicateKeyException exception) {
            RunnerOrderRecommendation duplicated =
                    recommendationMapper.selectByRunnerOrder(
                            runner.getUserId(),
                            order.getId()
                    );

            if (duplicated == null) {
                throw exception;
            }

            return toRecommendationVO(
                    duplicated,
                    order
            );
        }
    }

    private void updateExistingRecommendation(
            RunnerOrderRecommendation existing,
            DispatchConfig config,
            DispatchCandidateScoreResult score,
            Long runnerId) {

        LambdaUpdateWrapper<RunnerOrderRecommendation> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RunnerOrderRecommendation::getId,
                existing.getId()
        );

        wrapper.eq(
                RunnerOrderRecommendation::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RunnerOrderRecommendation::getRecommendScore,
                score.getTotalScore()
        );

        wrapper.set(
                RunnerOrderRecommendation::getDistanceMeters,
                score.getDistanceMeters()
        );

        wrapper.set(
                RunnerOrderRecommendation::getReasonText,
                score.getReasonText()
        );

        wrapper.set(
                RunnerOrderRecommendation::getModelVersion,
                config.getActiveModelVersion()
        );

        /*
         * 过期或点击过的推荐，在重新计算后恢复为有效推荐。
         * 忽略和已接单的推荐在上层已经过滤掉。
         */
        wrapper.set(
                RunnerOrderRecommendation::getRecommendStatus,
                RecommendationStatusEnum.VALID.getCode()
        );

        wrapper.set(
                RunnerOrderRecommendation::getExpireTime,
                LocalDateTime.now()
                        .plusSeconds(
                                safeSeconds(
                                        config.getRecommendCacheSeconds(),
                                        60
                                )
                        )
        );

        wrapper.set(
                RunnerOrderRecommendation::getUpdateUser,
                runnerId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        recommendationMapper.update(
                null,
                wrapper
        );
    }

    private List<CampusOrder> listRecommendableOrders(
            RunnerProfile runner,
            Integer limit) {

        LambdaQueryWrapper<CampusOrder> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                CampusOrder::getSchoolId,
                runner.getSchoolId()
        );

        wrapper.eq(
                CampusOrder::getCampusId,
                runner.getCampusId()
        );

        wrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_ACCEPT.getCode()
        );

        wrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );

        wrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        wrapper.isNull(
                CampusOrder::getRunnerId
        );

        wrapper.ne(
                CampusOrder::getUserId,
                runner.getUserId()
        );

        wrapper.eq(
                CampusOrder::getDeleted,
                NOT_DELETED
        );

        wrapper.orderByAsc(
                CampusOrder::getExpectDeliveryTime
        );

        wrapper.orderByDesc(
                CampusOrder::getCreateTime
        );

        wrapper.last(
                "LIMIT " + Math.max(10, limit)
        );

        return campusOrderMapper.selectList(wrapper);
    }

    private CampusLocationDict getDispatchTargetLocation(
            CampusOrder order) {

        Long locationId =
                order.getPickupLocationId() != null
                        ? order.getPickupLocationId()
                        : order.getDeliveryLocationId();

        if (locationId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单缺少派单目标地点"
            );
        }

        CampusLocationDict location =
                campusLocationDictMapper.selectById(
                        locationId
                );

        if (location == null
                || isDeleted(location.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "派单目标地点不存在"
            );
        }

        if (location.getLongitude() == null
                || location.getLatitude() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_LOCATION_COORDINATE_MISSING,
                    "派单目标地点未配置经纬度"
            );
        }

        return location;
    }

    // =========================================================
    // 推荐状态更新
    // =========================================================

    private void updateRecommendationStatusByFeedback(
            RunnerOrderRecommendation recommendation,
            String feedbackType,
            Long runnerId) {

        Integer newStatus =
                null;

        if (RecommendationFeedbackTypeEnum.CLICK
                .getCode()
                .equals(feedbackType)) {
            newStatus =
                    RecommendationStatusEnum.CLICKED.getCode();
        }

        if (RecommendationFeedbackTypeEnum.IGNORE
                .getCode()
                .equals(feedbackType)
                || RecommendationFeedbackTypeEnum.DISLIKE
                .getCode()
                .equals(feedbackType)) {
            newStatus =
                    RecommendationStatusEnum.IGNORED.getCode();
        }

        /*
         * 注意：
         * ACCEPT 反馈不代表真正接单成功。
         *
         * 推荐卡片上的“去接单”按钮，可以先上报 ACCEPT 反馈，
         * 然后前端再调用你已有的跑腿员接单接口。
         *
         * 真正把推荐状态改成 ACCEPTED 的地方，
         * 是 DispatchRecommendationLifecycleService.afterOrderAssigned(...)
         */
        if (RecommendationFeedbackTypeEnum.ACCEPT
                .getCode()
                .equals(feedbackType)) {
            newStatus =
                    RecommendationStatusEnum.CLICKED.getCode();
        }

        /*
         * VIEW 只记录曝光反馈，不改变推荐状态。
         */
        if (newStatus == null) {
            return;
        }

        LambdaUpdateWrapper<RunnerOrderRecommendation> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RunnerOrderRecommendation::getId,
                recommendation.getId()
        );

        wrapper.eq(
                RunnerOrderRecommendation::getVersion,
                safeVersion(recommendation.getVersion())
        );

        wrapper.eq(
                RunnerOrderRecommendation::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RunnerOrderRecommendation::getRecommendStatus,
                newStatus
        );

        wrapper.set(
                RunnerOrderRecommendation::getUpdateUser,
                runnerId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                recommendationMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RECOMMENDATION_FEEDBACK_INVALID,
                    "推荐记录状态已变化，请刷新后重试"
            );
        }
    }

    private void markRecommendationExpired(
            RunnerOrderRecommendation recommendation,
            Long runnerId) {

        LambdaUpdateWrapper<RunnerOrderRecommendation> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RunnerOrderRecommendation::getId,
                recommendation.getId()
        );

        wrapper.eq(
                RunnerOrderRecommendation::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RunnerOrderRecommendation::getRecommendStatus,
                RecommendationStatusEnum.EXPIRED.getCode()
        );

        wrapper.set(
                RunnerOrderRecommendation::getUpdateUser,
                runnerId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        recommendationMapper.update(
                null,
                wrapper
        );
    }

    // =========================================================
    // 查询配置、跑腿员、订单状态
    // =========================================================

    private DispatchConfig getDispatchConfigWithCache(
            Long schoolId,
            Long campusId) {

        DispatchConfig cached =
                dispatchCacheService.getConfig(
                        schoolId,
                        campusId
                );

        if (cached != null) {
            return cached;
        }

        DispatchConfig config =
                dispatchConfigMapper.selectByCampus(
                        schoolId,
                        campusId
                );

        if (config == null
                || isDeleted(config.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_NOT_FOUND
            );
        }

        dispatchCacheService.putConfig(config);

        return config;
    }

    private RunnerProfile getAvailableRunnerOrThrow(
            Long runnerId) {

        LambdaQueryWrapper<RunnerProfile> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RunnerProfile::getUserId,
                runnerId
        );

        wrapper.eq(
                RunnerProfile::getDeleted,
                NOT_DELETED
        );

        wrapper.last("LIMIT 1");

        RunnerProfile runner =
                runnerProfileMapper.selectOne(wrapper);

        if (runner == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_NOT_FOUND,
                    "跑腿员档案不存在"
            );
        }

        if (!RUNNER_STATUS_NORMAL.equals(
                runner.getRunnerStatus())
                || !CAN_ACCEPT_ORDER.equals(
                runner.getCanAcceptOrder())) {

            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_STATUS_NOT_ALLOWED,
                    "跑腿员当前状态不允许接单"
            );
        }

        return runner;
    }

    private boolean isRunnerBusy(
            Long runnerId) {

        if (runnerId == null) {
            return true;
        }

        LambdaQueryWrapper<CampusOrder> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                CampusOrder::getRunnerId,
                runnerId
        );

        wrapper.in(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.ACCEPTED.getCode(),
                OrderStatusEnum.PICKED_UP.getCode(),
                OrderStatusEnum.DELIVERING.getCode(),
                OrderStatusEnum.WAIT_CONFIRM.getCode()
        );

        wrapper.eq(
                CampusOrder::getDeleted,
                NOT_DELETED
        );

        return campusOrderMapper.selectCount(wrapper) > 0;
    }

    // =========================================================
    // DTO 标准化和校验
    // =========================================================

    private void normalizeRecommendationQuery(
            RunnerRecommendationQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "推荐查询参数不能为空"
            );
        }

        if (queryDTO.getLimit() == null
                || queryDTO.getLimit() <= 0) {
            queryDTO.setLimit(10);
        }

        if (queryDTO.getLimit() > 50) {
            queryDTO.setLimit(50);
        }

        if (queryDTO.getRefresh() == null) {
            queryDTO.setRefresh(false);
        }
    }

    private void normalizeFeedbackDTO(
            RunnerRecommendationFeedbackDTO dto) {

        if (dto == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "推荐反馈请求不能为空"
            );
        }

        dto.setRequestId(
                trimToNull(dto.getRequestId())
        );

        dto.setFeedbackType(
                trimToNull(dto.getFeedbackType())
        );

        dto.setFeedbackRemark(
                trimToNull(dto.getFeedbackRemark())
        );
    }

    private void validateFeedbackDTO(
            RunnerRecommendationFeedbackDTO dto) {

        validateRequestId(dto.getRequestId());

        if (!RecommendationFeedbackTypeEnum.isValid(
                dto.getFeedbackType())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RECOMMENDATION_FEEDBACK_INVALID,
                    "推荐反馈类型不合法"
            );
        }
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

    // =========================================================
    // VO 转换
    // =========================================================

    private RunnerOrderRecommendationVO toRecommendationVO(
            RunnerOrderRecommendation recommendation,
            CampusOrder order) {

        RunnerOrderRecommendationVO vo =
                new RunnerOrderRecommendationVO();

        vo.setRecommendationId(recommendation.getId());
        vo.setRecommendationNo(recommendation.getRecommendationNo());
        vo.setRunnerId(recommendation.getRunnerId());

        vo.setOrderId(recommendation.getOrderId());
        vo.setOrderNo(recommendation.getOrderNo());

        if (order != null) {
            vo.setCategoryId(order.getCategoryId());
            vo.setCategoryName(order.getCategoryName());
            vo.setPickupLocationName(order.getPickupLocationName());
            vo.setPickupAddressDetail(order.getPickupAddressDetail());
            vo.setDeliveryLocationName(order.getDeliveryLocationName());
            vo.setDeliveryAddressDetail(order.getDeliveryAddressDetail());
            vo.setOrderAmount(order.getOrderAmount());
            vo.setRunnerIncomeAmount(order.getRunnerIncomeAmount());
            vo.setExpectDeliveryTime(order.getExpectDeliveryTime());
        }

        vo.setRecommendScore(recommendation.getRecommendScore());
        vo.setDistanceMeters(recommendation.getDistanceMeters());
        vo.setReasonText(recommendation.getReasonText());
        vo.setModelVersion(recommendation.getModelVersion());

        vo.setRecommendStatus(recommendation.getRecommendStatus());
        vo.setRecommendStatusName(
                RecommendationStatusEnum.getDescByCode(
                        recommendation.getRecommendStatus()
                )
        );

        vo.setExpireTime(recommendation.getExpireTime());
        vo.setCreateTime(recommendation.getCreateTime());

        return vo;
    }

    private RecommendationFeedbackVO toFeedbackVO(
            RunnerRecommendationFeedback feedback) {

        RecommendationFeedbackVO vo =
                new RecommendationFeedbackVO();

        vo.setFeedbackId(feedback.getId());
        vo.setFeedbackNo(feedback.getFeedbackNo());
        vo.setRecommendationId(feedback.getRecommendationId());
        vo.setRecommendationNo(feedback.getRecommendationNo());
        vo.setRunnerId(feedback.getRunnerId());
        vo.setOrderId(feedback.getOrderId());
        vo.setOrderNo(feedback.getOrderNo());
        vo.setFeedbackType(feedback.getFeedbackType());
        vo.setFeedbackTypeName(
                RecommendationFeedbackTypeEnum.getDescByCode(
                        feedback.getFeedbackType()
                )
        );
        vo.setFeedbackRemark(feedback.getFeedbackRemark());
        vo.setCreateTime(feedback.getCreateTime());

        return vo;
    }

    // =========================================================
    // 通用工具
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

    private String buildRequestHash(
            Map<String, Object> params) {

        try {
            String json =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(params)
                    );

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash =
                    digest.digest(
                            json.getBytes(StandardCharsets.UTF_8)
                    );

            return HexFormat.of()
                    .formatHex(hash);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    private String trimToNull(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private String defaultString(
            String value) {

        return value == null ? "" : value;
    }

    private Integer safeVersion(
            Integer version) {

        return version == null ? 0 : version;
    }

    private int safeSeconds(
            Integer seconds,
            int defaultValue) {

        if (seconds == null || seconds <= 0) {
            return defaultValue;
        }

        return seconds;
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    private record RecommendationScoreHolder(
            CampusOrder order,
            DispatchCandidateScoreResult score
    ) {
    }
}