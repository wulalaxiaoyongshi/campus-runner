package com.campus.runner.modules.realtime.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.eta.service.EtaRecalculateEventService;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.realtime.config.RealtimeProperties;
import com.campus.runner.modules.realtime.dto.LocationTrackQueryDTO;
import com.campus.runner.modules.realtime.dto.RunnerLocationReportRequest;
import com.campus.runner.modules.realtime.entity.RunnerLocationLatest;
import com.campus.runner.modules.realtime.entity.RunnerLocationTrack;
import com.campus.runner.modules.realtime.enums.RealtimeLocationSourceTypeEnum;
import com.campus.runner.modules.realtime.enums.RealtimeParticipantTypeEnum;
import com.campus.runner.modules.realtime.enums.RealtimeWsEventTypeConstant;
import com.campus.runner.modules.realtime.mapper.RunnerLocationLatestMapper;
import com.campus.runner.modules.realtime.mapper.RunnerLocationTrackMapper;
import com.campus.runner.modules.realtime.service.AppRealtimeLocationService;
import com.campus.runner.modules.realtime.support.RealtimeRedisKeyBuilder;
import com.campus.runner.modules.realtime.vo.RunnerLocationTrackListVO;
import com.campus.runner.modules.realtime.vo.RunnerLocationTrackVO;
import com.campus.runner.modules.realtime.vo.RunnerLocationVO;
import com.campus.runner.modules.realtime.websocket.RealtimeSessionManager;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import com.campus.runner.modules.runner.mapper.RunnerProfileMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * App 端实时位置服务实现。
 *
 * 企业级关键点：
 * 1. 只有订单 runnerId 才能上报该订单位置。
 * 2. 用户和跑腿员都可以查看该订单最新位置和轨迹。
 * 3. 位置上报使用 requestId 幂等。
 * 4. Redis 做上报限频和最新位置缓存。
 * 5. MySQL 保存完整轨迹和最新位置快照。
 * 6. 异常跳点会落轨迹表，但不会覆盖最新有效位置。
 */
@Service
@RequiredArgsConstructor
public class AppRealtimeLocationServiceImpl
        implements AppRealtimeLocationService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer NORMAL_RUNNER_STATUS = 1;

    private static final Integer CAN_ACCEPT_ORDER = 1;

    private static final Integer NORMAL_POINT = 0;

    private static final Integer ABNORMAL_POINT = 1;

    private static final String IDEMPOTENT_LOCATION_REPORT_PREFIX =
            "REALTIME:LOCATION:REPORT:";

    private final CampusOrderMapper campusOrderMapper;

    private final RunnerProfileMapper runnerProfileMapper;

    private final RunnerLocationLatestMapper runnerLocationLatestMapper;

    private final RunnerLocationTrackMapper runnerLocationTrackMapper;

    private final IdempotentService idempotentService;

    private final RedisTemplate<String, Object> redisTemplate;

    private final RealtimeRedisKeyBuilder redisKeyBuilder;

    private final RealtimeProperties realtimeProperties;

    private final RealtimeSessionManager realtimeSessionManager;
    /**
     * ETA 重算事件服务。
     *
     * 跑腿员上报有效位置后，
     * 写 outbox_event 触发异步 ETA 重算。
     */
    private final EtaRecalculateEventService etaRecalculateEventService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RunnerLocationVO reportRunnerLocation(
            RunnerLocationReportRequest request) {

        Long currentUserId =
                getCurrentAppUserId();

        return reportRunnerLocationByUserId(
                currentUserId,
                request
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RunnerLocationVO reportRunnerLocationByUserId(
            Long currentUserId,
            RunnerLocationReportRequest request) {

        normalizeReportRequest(request);
        validateReportRequest(request);

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("operation", "REPORT_RUNNER_LOCATION");
        hashParams.put("runnerId", currentUserId);
        hashParams.put("orderId", request.getOrderId());
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("clientSeq", request.getClientSeq());
        hashParams.put("longitude", request.getLongitude());
        hashParams.put("latitude", request.getLatitude());
        hashParams.put("accuracy", request.getAccuracy());
        hashParams.put("speed", request.getSpeed());
        hashParams.put("direction", request.getDirection());
        hashParams.put("altitude", request.getAltitude());
        hashParams.put("reportTime", request.getReportTime());
        hashParams.put("sourceType", request.getSourceType());

        String idempotentKey =
                IDEMPOTENT_LOCATION_REPORT_PREFIX
                        + currentUserId
                        + ":"
                        + request.getOrderId()
                        + ":"
                        + request.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RUNNER_LOCATION_REPORT
                        .getCode(),
                request.getOrderId(),
                String.valueOf(request.getOrderId()),
                buildRequestHash(hashParams),
                null,
                currentUserId,
                RunnerLocationVO.class,
                () -> doReportRunnerLocation(
                        currentUserId,
                        request
                )
        );
    }

    private RunnerLocationVO doReportRunnerLocation(
            Long currentUserId,
            RunnerLocationReportRequest request) {

        CampusOrder order =
                getOrderOrThrow(request.getOrderId());

        checkRunnerCanReportLocation(
                order,
                currentUserId
        );

        checkReportRateLimit(
                currentUserId,
                order.getId()
        );

        RunnerLocationTrack latestNormal =
                runnerLocationTrackMapper
                        .selectLatestNormalPoint(
                                order.getId(),
                                currentUserId
                        );

        LocationAbnormalResult abnormalResult =
                detectAbnormal(
                        latestNormal,
                        request
                );

        RunnerLocationTrack track =
                new RunnerLocationTrack();

        track.setSchoolId(order.getSchoolId());
        track.setCampusId(order.getCampusId());
        track.setOrderId(order.getId());
        track.setOrderNo(order.getOrderNo());
        track.setRunnerId(currentUserId);
        track.setRequestId(request.getRequestId());
        track.setClientSeq(request.getClientSeq());
        track.setLongitude(request.getLongitude());
        track.setLatitude(request.getLatitude());
        track.setAccuracy(request.getAccuracy());
        track.setSpeed(request.getSpeed());
        track.setDirection(request.getDirection());
        track.setAltitude(request.getAltitude());
        track.setReportTime(request.getReportTime());
        track.setReceiveTime(LocalDateTime.now());
        track.setAbnormalFlag(
                abnormalResult.abnormal()
                        ? ABNORMAL_POINT
                        : NORMAL_POINT
        );
        track.setAbnormalReason(
                abnormalResult.reason()
        );
        track.setSourceType(request.getSourceType());
        track.setRawJson(request.getRawJson());
        track.setCreateUser(currentUserId);
        track.setUpdateUser(currentUserId);

        try {
            runnerLocationTrackMapper.insert(track);
        } catch (DuplicateKeyException exception) {
            RunnerLocationTrack existing =
                    runnerLocationTrackMapper
                            .selectByRunnerRequestId(
                                    currentUserId,
                                    request.getRequestId()
                            );

            if (existing == null) {
                throw exception;
            }

            return toLocationVO(
                    existing,
                    order,
                    existing.getId(),
                    existing.getAbnormalFlag(),
                    existing.getAbnormalReason()
            );
        }

        /*
         * 异常点只记录轨迹，不覆盖最新有效位置。
         */
        if (!abnormalResult.abnormal()) {
            upsertLatestLocation(
                    order,
                    currentUserId,
                    track
            );
        }

        RunnerLocationVO result =
                toLocationVO(
                        track,
                        order,
                        track.getId(),
                        track.getAbnormalFlag(),
                        track.getAbnormalReason()
                );

        if (!abnormalResult.abnormal()) {
            cacheLatestLocation(
                    order.getId(),
                    result
            );
            /*
             * P07 ETA：
             * 跑腿员上报有效位置后，触发订单 ETA 重算。
             *
             * 注意：
             * 1. 异常点不触发 ETA 重算。
             * 2. 方法内部会用 Redis 锁限频。
             * 3. 不会每次位置上报都发 MQ。
             */
            etaRecalculateEventService.publishLocationUpdatedEventIfNecessary(
                    order,
                    currentUserId
            );
        }

        sendLocationChangedAfterCommit(
                order,
                result
        );

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public RunnerLocationVO getRunnerLatestLocation(
            Long orderId) {

        Long currentUserId =
                getCurrentAppUserId();

        CampusOrder order =
                getOrderOrThrow(orderId);

        checkLocationVisible(
                order,
                currentUserId
        );

        Object cached =
                redisTemplate.opsForValue()
                        .get(
                                redisKeyBuilder
                                        .latestLocationKey(orderId)
                        );

        RunnerLocationVO cachedVO =
                convertCachedLocation(cached);

        if (cachedVO != null) {
            return cachedVO;
        }

        RunnerLocationLatest latest =
                runnerLocationLatestMapper
                        .selectByOrderId(orderId);

        if (latest == null
                || isDeleted(latest.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_LOCATION_NOT_FOUND,
                    "暂未获取到跑腿员位置"
            );
        }

        RunnerLocationVO vo =
                toLocationVO(latest);

        cacheLatestLocation(
                orderId,
                vo
        );

        return vo;
    }

    @Override
    @Transactional(readOnly = true)
    public RunnerLocationTrackListVO getOrderLocationTracks(
            Long orderId,
            LocationTrackQueryDTO queryDTO) {

        Long currentUserId =
                getCurrentAppUserId();

        CampusOrder order =
                getOrderOrThrow(orderId);

        checkLocationVisible(
                order,
                currentUserId
        );

        normalizeTrackQuery(queryDTO);

        LambdaQueryWrapper<RunnerLocationTrack> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RunnerLocationTrack::getOrderId,
                order.getId()
        );

        wrapper.eq(
                RunnerLocationTrack::getRunnerId,
                order.getRunnerId()
        );

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    RunnerLocationTrack::getReportTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    RunnerLocationTrack::getReportTime,
                    queryDTO.getEndTime()
            );
        }

        if (!Boolean.TRUE.equals(
                queryDTO.getIncludeAbnormal())) {
            wrapper.eq(
                    RunnerLocationTrack::getAbnormalFlag,
                    NORMAL_POINT
            );
        }

        wrapper.orderByAsc(
                RunnerLocationTrack::getReportTime
        );

        wrapper.orderByAsc(
                RunnerLocationTrack::getId
        );

        wrapper.last(
                "LIMIT " + queryDTO.getLimit()
        );

        List<RunnerLocationTrackVO> tracks =
                runnerLocationTrackMapper
                        .selectList(wrapper)
                        .stream()
                        .map(this::toTrackVO)
                        .toList();

        RunnerProfile runnerProfile =
                getRunnerProfile(order.getRunnerId());

        return RunnerLocationTrackListVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .runnerId(order.getRunnerId())
                .runnerName(
                        runnerProfile == null
                                ? "跑腿员" + order.getRunnerId()
                                : runnerProfile.getRealName()
                )
                .totalPoints(tracks.size())
                .tracks(tracks)
                .build();
    }

    private void upsertLatestLocation(
            CampusOrder order,
            Long runnerId,
            RunnerLocationTrack track) {

        RunnerLocationLatest existing =
                runnerLocationLatestMapper
                        .selectByOrderIdForUpdate(
                                order.getId()
                        );

        if (existing == null) {
            RunnerLocationLatest latest =
                    new RunnerLocationLatest();

            latest.setSchoolId(order.getSchoolId());
            latest.setCampusId(order.getCampusId());
            latest.setOrderId(order.getId());
            latest.setOrderNo(order.getOrderNo());
            latest.setRunnerId(runnerId);
            latest.setLongitude(track.getLongitude());
            latest.setLatitude(track.getLatitude());
            latest.setAccuracy(track.getAccuracy());
            latest.setSpeed(track.getSpeed());
            latest.setDirection(track.getDirection());
            latest.setAltitude(track.getAltitude());
            latest.setReportTime(track.getReportTime());
            latest.setTrackId(track.getId());
            latest.setSourceType(track.getSourceType());
            latest.setVersion(0);
            latest.setCreateUser(runnerId);
            latest.setUpdateUser(runnerId);

            try {
                runnerLocationLatestMapper.insert(latest);
                return;
            } catch (DuplicateKeyException ignored) {
                existing =
                        runnerLocationLatestMapper
                                .selectByOrderIdForUpdate(
                                        order.getId()
                                );
            }
        }

        if (existing == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "最新位置更新失败"
            );
        }

        LambdaUpdateWrapper<RunnerLocationLatest> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RunnerLocationLatest::getId,
                existing.getId()
        );
        wrapper.eq(
                RunnerLocationLatest::getVersion,
                safeVersion(existing.getVersion())
        );
        wrapper.eq(
                RunnerLocationLatest::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RunnerLocationLatest::getLongitude,
                track.getLongitude()
        );
        wrapper.set(
                RunnerLocationLatest::getLatitude,
                track.getLatitude()
        );
        wrapper.set(
                RunnerLocationLatest::getAccuracy,
                track.getAccuracy()
        );
        wrapper.set(
                RunnerLocationLatest::getSpeed,
                track.getSpeed()
        );
        wrapper.set(
                RunnerLocationLatest::getDirection,
                track.getDirection()
        );
        wrapper.set(
                RunnerLocationLatest::getAltitude,
                track.getAltitude()
        );
        wrapper.set(
                RunnerLocationLatest::getReportTime,
                track.getReportTime()
        );
        wrapper.set(
                RunnerLocationLatest::getTrackId,
                track.getId()
        );
        wrapper.set(
                RunnerLocationLatest::getSourceType,
                track.getSourceType()
        );
        wrapper.set(
                RunnerLocationLatest::getUpdateUser,
                runnerId
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                runnerLocationLatestMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "最新位置并发更新失败，请重试"
            );
        }
    }

    private void checkRunnerCanReportLocation(
            CampusOrder order,
            Long currentUserId) {

        if (order.getRunnerId() == null
                || !currentUserId.equals(order.getRunnerId())) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_LOCATION_FORBIDDEN,
                    "无权上报该订单位置"
            );
        }

        RunnerProfile runnerProfile =
                getRunnerProfile(currentUserId);

        if (runnerProfile == null
                || isDeleted(runnerProfile.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.RUNNER_NOT_CERTIFIED,
                    "跑腿员档案不存在"
            );
        }

        if (!NORMAL_RUNNER_STATUS.equals(
                runnerProfile.getRunnerStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.RUNNER_FROZEN,
                    "跑腿员状态不允许上报位置"
            );
        }

        if (!CAN_ACCEPT_ORDER.equals(
                runnerProfile.getCanAcceptOrder())) {
            throw new BusinessException(
                    ErrorCodeEnum.RUNNER_FROZEN,
                    "跑腿员当前不允许接单或配送"
            );
        }

        boolean allowed =
                OrderStatusEnum.ACCEPTED.getCode()
                        .equals(order.getOrderStatus())
                        || OrderStatusEnum.PICKED_UP.getCode()
                        .equals(order.getOrderStatus())
                        || OrderStatusEnum.DELIVERING.getCode()
                        .equals(order.getOrderStatus())
                        || OrderStatusEnum.WAIT_CONFIRM.getCode()
                        .equals(order.getOrderStatus());

        if (!allowed) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_ORDER_STATUS_NOT_ALLOWED,
                    "订单当前状态不允许上报位置"
            );
        }
    }

    private void checkLocationVisible(
            CampusOrder order,
            Long currentUserId) {

        boolean isUser =
                currentUserId.equals(order.getUserId());

        boolean isRunner =
                currentUserId.equals(order.getRunnerId());

        if (!isUser && !isRunner) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_LOCATION_FORBIDDEN,
                    "无权查看该订单位置"
            );
        }
    }

    private void checkReportRateLimit(
            Long runnerId,
            Long orderId) {

        String key =
                redisKeyBuilder
                        .locationReportRateLimitKey(
                                runnerId,
                                orderId
                        );

        Integer seconds =
                realtimeProperties
                        .getLocation()
                        .getMinReportIntervalSeconds();

        Boolean success =
                redisTemplate.opsForValue()
                        .setIfAbsent(
                                key,
                                "1",
                                Duration.ofSeconds(seconds)
                        );

        if (!Boolean.TRUE.equals(success)) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_LOCATION_TOO_FREQUENT,
                    "位置上报过于频繁"
            );
        }
    }

    private LocationAbnormalResult detectAbnormal(
            RunnerLocationTrack previous,
            RunnerLocationReportRequest request) {

        if (previous == null) {
            return LocationAbnormalResult.normal();
        }

        if (previous.getReportTime() == null
                || request.getReportTime() == null) {
            return LocationAbnormalResult.normal();
        }

        long seconds =
                Duration.between(
                        previous.getReportTime(),
                        request.getReportTime()
                ).getSeconds();

        if (seconds <= 0) {
            return LocationAbnormalResult.abnormal(
                    "上报时间早于或等于上一轨迹点"
            );
        }

        double distance =
                distanceMeters(
                        previous.getLatitude(),
                        previous.getLongitude(),
                        request.getLatitude(),
                        request.getLongitude()
                );

        double speed =
                distance / seconds;

        Integer maxSpeed =
                realtimeProperties
                        .getLocation()
                        .getMaxSpeedMeterPerSecond();

        if (speed > maxSpeed) {
            return LocationAbnormalResult.abnormal(
                    "疑似异常跳点，计算速度 "
                            + BigDecimal.valueOf(speed)
                            .setScale(2, RoundingMode.HALF_UP)
                            + " m/s"
            );
        }

        return LocationAbnormalResult.normal();
    }

    private double distanceMeters(
            BigDecimal lat1,
            BigDecimal lon1,
            BigDecimal lat2,
            BigDecimal lon2) {

        double earthRadius =
                6371000D;

        double lat1Rad =
                Math.toRadians(lat1.doubleValue());

        double lat2Rad =
                Math.toRadians(lat2.doubleValue());

        double deltaLat =
                Math.toRadians(
                        lat2.subtract(lat1).doubleValue()
                );

        double deltaLon =
                Math.toRadians(
                        lon2.subtract(lon1).doubleValue()
                );

        double a =
                Math.sin(deltaLat / 2)
                        * Math.sin(deltaLat / 2)
                        + Math.cos(lat1Rad)
                        * Math.cos(lat2Rad)
                        * Math.sin(deltaLon / 2)
                        * Math.sin(deltaLon / 2);

        double c =
                2 * Math.atan2(
                        Math.sqrt(a),
                        Math.sqrt(1 - a)
                );

        return earthRadius * c;
    }

    private void normalizeReportRequest(
            RunnerLocationReportRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "位置上报请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setSourceType(
                trimToNull(request.getSourceType())
        );

        request.setRawJson(
                trimToNull(request.getRawJson())
        );

        if (!StringUtils.hasText(request.getSourceType())) {
            request.setSourceType(
                    RealtimeLocationSourceTypeEnum.REST.getCode()
            );
        }

        if (request.getReportTime() == null) {
            request.setReportTime(
                    LocalDateTime.now()
            );
        }
    }

    private void validateReportRequest(
            RunnerLocationReportRequest request) {

        validateRequestId(request.getRequestId());

        if (request.getOrderId() == null
                || request.getOrderId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单ID不能为空"
            );
        }

        validateLongitudeLatitude(
                request.getLongitude(),
                request.getLatitude()
        );
    }

    private void normalizeTrackQuery(
            LocationTrackQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "轨迹查询参数不能为空"
            );
        }

        if (queryDTO.getLimit() == null
                || queryDTO.getLimit() < 1) {
            queryDTO.setLimit(
                    Long.valueOf(
                            realtimeProperties
                                    .getLocation()
                                    .getMaxTrackPoints()
                    )
            );
        }

        Long max =
                Long.valueOf(
                        realtimeProperties
                                .getLocation()
                                .getMaxTrackPoints()
                );

        if (queryDTO.getLimit() > max) {
            queryDTO.setLimit(max);
        }
    }

    private CampusOrder getOrderOrThrow(Long orderId) {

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

    private RunnerProfile getRunnerProfile(Long runnerId) {

        if (runnerId == null) {
            return null;
        }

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

        return runnerProfileMapper.selectOne(wrapper);
    }

    private RunnerLocationVO toLocationVO(
            RunnerLocationTrack track,
            CampusOrder order,
            Long trackId,
            Integer abnormalFlag,
            String abnormalReason) {

        RunnerProfile runnerProfile =
                getRunnerProfile(track.getRunnerId());

        return RunnerLocationVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .runnerId(track.getRunnerId())
                .runnerName(
                        runnerProfile == null
                                ? "跑腿员" + track.getRunnerId()
                                : runnerProfile.getRealName()
                )
                .longitude(track.getLongitude())
                .latitude(track.getLatitude())
                .accuracy(track.getAccuracy())
                .speed(track.getSpeed())
                .direction(track.getDirection())
                .altitude(track.getAltitude())
                .reportTime(track.getReportTime())
                .trackId(trackId)
                .sourceType(track.getSourceType())
                .abnormal(
                        ABNORMAL_POINT.equals(abnormalFlag)
                )
                .abnormalReason(abnormalReason)
                .build();
    }

    private RunnerLocationVO toLocationVO(
            RunnerLocationLatest latest) {

        RunnerProfile runnerProfile =
                getRunnerProfile(latest.getRunnerId());

        return RunnerLocationVO.builder()
                .orderId(latest.getOrderId())
                .orderNo(latest.getOrderNo())
                .runnerId(latest.getRunnerId())
                .runnerName(
                        runnerProfile == null
                                ? "跑腿员" + latest.getRunnerId()
                                : runnerProfile.getRealName()
                )
                .longitude(latest.getLongitude())
                .latitude(latest.getLatitude())
                .accuracy(latest.getAccuracy())
                .speed(latest.getSpeed())
                .direction(latest.getDirection())
                .altitude(latest.getAltitude())
                .reportTime(latest.getReportTime())
                .trackId(latest.getTrackId())
                .sourceType(latest.getSourceType())
                .abnormal(false)
                .build();
    }

    private RunnerLocationTrackVO toTrackVO(
            RunnerLocationTrack track) {

        return RunnerLocationTrackVO.builder()
                .id(track.getId())
                .orderId(track.getOrderId())
                .orderNo(track.getOrderNo())
                .runnerId(track.getRunnerId())
                .requestId(track.getRequestId())
                .clientSeq(track.getClientSeq())
                .longitude(track.getLongitude())
                .latitude(track.getLatitude())
                .accuracy(track.getAccuracy())
                .speed(track.getSpeed())
                .direction(track.getDirection())
                .altitude(track.getAltitude())
                .reportTime(track.getReportTime())
                .receiveTime(track.getReceiveTime())
                .abnormalFlag(track.getAbnormalFlag())
                .abnormal(
                        ABNORMAL_POINT.equals(
                                track.getAbnormalFlag()
                        )
                )
                .abnormalReason(track.getAbnormalReason())
                .sourceType(track.getSourceType())
                .build();
    }

    private void cacheLatestLocation(
            Long orderId,
            RunnerLocationVO vo) {

        redisTemplate.opsForValue()
                .set(
                        redisKeyBuilder.latestLocationKey(orderId),
                        vo,
                        Duration.ofSeconds(
                                realtimeProperties
                                        .getLocation()
                                        .getLatestLocationTtlSeconds()
                        )
                );
    }

    private RunnerLocationVO convertCachedLocation(Object cached) {

        if (cached == null) {
            return null;
        }

        if (cached instanceof RunnerLocationVO vo) {
            return vo;
        }

        return objectMapper.convertValue(
                cached,
                RunnerLocationVO.class
        );
    }

    private void sendLocationChangedAfterCommit(
            CampusOrder order,
            RunnerLocationVO vo) {

        runAfterCommit(() -> {
            realtimeSessionManager.sendToOrderSubscribers(
                    order.getId(),
                    RealtimeWsEventTypeConstant
                            .RUNNER_LOCATION_CHANGED,
                    vo
            );

            realtimeSessionManager.sendToUser(
                    RealtimeParticipantTypeEnum.USER.getCode(),
                    order.getUserId(),
                    RealtimeWsEventTypeConstant
                            .RUNNER_LOCATION_CHANGED,
                    vo
            );

            if (order.getRunnerId() != null) {
                realtimeSessionManager.sendToUser(
                        RealtimeParticipantTypeEnum.USER.getCode(),
                        order.getRunnerId(),
                        RealtimeWsEventTypeConstant
                                .RUNNER_LOCATION_CHANGED,
                        vo
                );
            }
        });
    }

    private void runAfterCommit(Runnable runnable) {

        if (!TransactionSynchronizationManager
                .isActualTransactionActive()) {
            runnable.run();
            return;
        }

        TransactionSynchronizationManager
                .registerSynchronization(
                        new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                runnable.run();
                            }
                        }
                );
    }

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
            return Long.valueOf(loginId.toString());
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "登录用户ID不合法"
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

    private void validateLongitudeLatitude(
            BigDecimal longitude,
            BigDecimal latitude) {

        if (longitude == null || latitude == null) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_LOCATION_INVALID,
                    "经纬度不能为空"
            );
        }

        if (longitude.compareTo(BigDecimal.valueOf(-180)) < 0
                || longitude.compareTo(BigDecimal.valueOf(180)) > 0) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_LOCATION_INVALID,
                    "经度不合法"
            );
        }

        if (latitude.compareTo(BigDecimal.valueOf(-90)) < 0
                || latitude.compareTo(BigDecimal.valueOf(90)) > 0) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_LOCATION_INVALID,
                    "纬度不合法"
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

            return HexFormat.of().formatHex(hash);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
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

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }

    private record LocationAbnormalResult(
            boolean abnormal,
            String reason) {

        static LocationAbnormalResult normal() {
            return new LocationAbnormalResult(false, null);
        }

        static LocationAbnormalResult abnormal(String reason) {
            return new LocationAbnormalResult(true, reason);
        }
    }
}