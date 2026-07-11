package com.campus.runner.modules.eta.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.eta.engine.EtaCalculateResult;
import com.campus.runner.modules.eta.engine.EtaContext;
import com.campus.runner.modules.eta.engine.EtaRuleEngine;
import com.campus.runner.modules.eta.entity.EtaBacktestJob;
import com.campus.runner.modules.eta.entity.EtaConfig;
import com.campus.runner.modules.eta.entity.EtaModelMetric;
import com.campus.runner.modules.eta.entity.EtaPrediction;
import com.campus.runner.modules.eta.enums.EtaBacktestJobStatusEnum;
import com.campus.runner.modules.eta.enums.EtaModelModeEnum;
import com.campus.runner.modules.eta.enums.EtaTriggerTypeEnum;
import com.campus.runner.modules.eta.mapper.EtaBacktestJobMapper;
import com.campus.runner.modules.eta.mapper.EtaConfigMapper;
import com.campus.runner.modules.eta.mapper.EtaModelMetricMapper;
import com.campus.runner.modules.eta.mapper.EtaPredictionMapper;
import com.campus.runner.modules.eta.mq.message.EtaBacktestStartMessage;
import com.campus.runner.modules.eta.mq.message.EtaOrderRecalculateMessage;
import com.campus.runner.modules.eta.service.EtaAsyncTaskService;
import com.campus.runner.modules.eta.support.EtaNoGenerator;
import com.campus.runner.modules.eta.vo.EtaBacktestJobVO;
import com.campus.runner.modules.eta.vo.EtaEstimateVO;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.realtime.entity.RunnerLocationLatest;
import com.campus.runner.modules.realtime.mapper.RunnerLocationLatestMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * ETA 异步任务服务实现。
 *
 * 这个类由 MQ 消费者调用，不由 Controller 直接调用。
 *
 * 主要职责：
 * 1. 消费 ETA_BACKTEST_START，执行模型指标回测。
 * 2. 消费 ETA_ORDER_RECALCULATE，重新计算订单最新 ETA。
 *
 * 企业级重点：
 * 1. 回测任务用任务状态做幂等，防止重复消费。
 * 2. 订单 ETA 重算用 message.eventId 作为 requestId，防止重复写预测记录。
 * 3. 重算完成后更新 Redis 最新 ETA 缓存。
 */
@Service
@RequiredArgsConstructor
public class EtaAsyncTaskServiceImpl implements EtaAsyncTaskService {

    private static final Long NOT_DELETED = 0L;

    private static final int DEFAULT_SAMPLE_LIMIT = 1000;

    private static final int MAX_SAMPLE_LIMIT = 10000;

    private final EtaBacktestJobMapper etaBacktestJobMapper;

    private final EtaPredictionMapper etaPredictionMapper;

    private final EtaModelMetricMapper etaModelMetricMapper;

    private final EtaConfigMapper etaConfigMapper;

    private final CampusOrderMapper campusOrderMapper;

    private final CampusLocationDictMapper campusLocationDictMapper;

    private final RunnerLocationLatestMapper runnerLocationLatestMapper;

    private final EtaRuleEngine etaRuleEngine;

    private final EtaCacheService etaCacheService;

    private final ObjectMapper objectMapper;

    @Value("${campus-runner.organization.default-school-id:1}")
    private Long defaultSchoolId;

    @Value("${campus-runner.organization.default-campus-id:1}")
    private Long defaultCampusId;

    /**
     * 执行 ETA 回测任务。
     *
     * 第一版回测逻辑：
     * 基于 eta_prediction 表中已经回填 actual_delivery_at 的预测记录计算误差。
     *
     * 后续增强：
     * 如果你想“重新扫描历史订单并重跑 ETA 引擎”，需要再把 CampusOrder 的完成时间字段、
     * 接单时间字段、取件时间字段发我，我再给你升级成完整历史订单重算版。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void executeBacktest(
            EtaBacktestStartMessage message) {

        validateBacktestMessage(message);

        EtaBacktestJob job =
                etaBacktestJobMapper.selectByIdForUpdate(
                        message.getJobId()
                );

        if (job == null || isDeleted(job.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_BACKTEST_JOB_NOT_FOUND,
                    "ETA回测任务不存在"
            );
        }

        /*
         * 消费幂等：
         * 已成功、已失败、执行中都不重复执行。
         */
        if (EtaBacktestJobStatusEnum.SUCCESS
                .getCode()
                .equals(job.getJobStatus())
                || EtaBacktestJobStatusEnum.FAILED
                .getCode()
                .equals(job.getJobStatus())
                || EtaBacktestJobStatusEnum.RUNNING
                .getCode()
                .equals(job.getJobStatus())) {

            etaCacheService.putBacktestProgress(
                    toEtaBacktestJobVO(job)
            );
            return;
        }

        if (!EtaBacktestJobStatusEnum.PENDING
                .getCode()
                .equals(job.getJobStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_BACKTEST_STATUS_NOT_ALLOWED,
                    "ETA回测任务状态不允许执行"
            );
        }

        markBacktestRunning(job, message.getAdminId());

        try {
            BacktestMetricResult metricResult =
                    calculateBacktestMetrics(
                            job,
                            normalizeSampleLimit(
                                    message.getSampleLimit()
                            )
                    );

            saveModelMetric(
                    job,
                    metricResult,
                    message.getAdminId()
            );

            markBacktestSuccess(
                    job,
                    metricResult,
                    message.getAdminId()
            );

        } catch (Exception exception) {
            markBacktestFailed(
                    job,
                    message.getAdminId(),
                    exception.getMessage()
            );

            throw exception;
        }
    }

    /**
     * 执行订单 ETA 重算。
     *
     * 使用场景：
     * 1. 订单创建后。
     * 2. 跑腿员接单后。
     * 3. 跑腿员取件后。
     * 4. 跑腿员位置变化超过阈值后。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recalculateOrderEta(
            EtaOrderRecalculateMessage message) {

        validateRecalculateMessage(message);

        CampusOrder order =
                campusOrderMapper.selectById(
                        message.getOrderId()
                );

        if (order == null || isDeleted(order.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_NOT_FOUND,
                    "订单不存在，无法重算ETA"
            );
        }

        /*
         * 消费幂等：
         * 如果同一个 eventId 已经写过 eta_prediction，
         * 直接刷新 Redis 缓存后返回。
         */
        EtaPrediction existed =
                selectPredictionByRequestId(
                        order.getId(),
                        message.getEventId()
                );

        if (existed != null) {
            etaCacheService.putLatestEta(
                    order.getId(),
                    toEtaEstimateVO(existed)
            );
            return;
        }

        CampusLocationDict pickupLocation =
                getLocationOrThrow(
                        order.getPickupLocationId(),
                        "取件地点不存在，无法重算ETA"
                );

        CampusLocationDict deliveryLocation =
                getLocationOrThrow(
                        order.getDeliveryLocationId(),
                        "送达地点不存在，无法重算ETA"
                );

        RunnerLocationLatest runnerLatest =
                null;

        if (order.getRunnerId() != null) {
            runnerLatest =
                    runnerLocationLatestMapper.selectByOrderId(
                            order.getId()
                    );
        }

        EtaConfig config =
                getEtaConfigWithCache(
                        defaultIfNull(
                                order.getSchoolId(),
                                defaultSchoolId
                        ),
                        defaultIfNull(
                                order.getCampusId(),
                                defaultCampusId
                        )
                );

        EtaContext context =
                EtaContext.builder()
                        .schoolId(
                                defaultIfNull(
                                        order.getSchoolId(),
                                        defaultSchoolId
                                )
                        )
                        .campusId(
                                defaultIfNull(
                                        order.getCampusId(),
                                        defaultCampusId
                                )
                        )
                        .userId(order.getUserId())
                        .runnerId(order.getRunnerId())
                        .orderId(order.getId())
                        .orderNo(order.getOrderNo())
                        .categoryId(order.getCategoryId())
                        .pickupLocationId(order.getPickupLocationId())
                        .deliveryLocationId(order.getDeliveryLocationId())
                        .pickupAddressDetail(order.getPickupAddressDetail())
                        .deliveryAddressDetail(order.getDeliveryAddressDetail())
                        .itemWeightKg(null)
                        .orderStatus(order.getOrderStatus())
                        .triggerType(message.getTriggerType())
                        .pickupLongitude(pickupLocation.getLongitude())
                        .pickupLatitude(pickupLocation.getLatitude())
                        .deliveryLongitude(deliveryLocation.getLongitude())
                        .deliveryLatitude(deliveryLocation.getLatitude())
                        .runnerLongitude(
                                runnerLatest == null
                                        ? null
                                        : runnerLatest.getLongitude()
                        )
                        .runnerLatitude(
                                runnerLatest == null
                                        ? null
                                        : runnerLatest.getLatitude()
                        )
                        .runnerLocationReportTime(
                                runnerLatest == null
                                        ? null
                                        : runnerLatest.getReportTime()
                        )
                        .plannedStartTime(LocalDateTime.now())
                        .build();

        EtaCalculateResult calculateResult =
                etaRuleEngine.calculate(
                        config,
                        context
                );

        EtaPrediction prediction =
                buildPrediction(
                        EtaNoGenerator.predictionNo(),
                        message.getEventId(),
                        context,
                        calculateResult
                );

        prediction.setCreateUser(
                message.getOperatorId() == null
                        ? 0L
                        : message.getOperatorId()
        );

        prediction.setUpdateUser(
                message.getOperatorId() == null
                        ? 0L
                        : message.getOperatorId()
        );

        try {
            int rows =
                    etaPredictionMapper.insert(prediction);

            if (rows != 1 || prediction.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.ETA_CALCULATION_FAILED,
                        "订单ETA重算结果保存失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            /*
             * 并发重复消费时，如果唯一索引挡住了重复插入，
             * 再查一次已有记录并刷新缓存。
             */
            EtaPrediction duplicate =
                    selectPredictionByRequestId(
                            order.getId(),
                            message.getEventId()
                    );

            if (duplicate != null) {
                etaCacheService.putLatestEta(
                        order.getId(),
                        toEtaEstimateVO(duplicate)
                );
                return;
            }

            throw exception;
        }

        EtaEstimateVO vo =
                toEtaEstimateVO(prediction);

        /*
         * Redis：刷新订单最新 ETA。
         */
        etaCacheService.putLatestEta(
                order.getId(),
                vo
        );
    }

    private BacktestMetricResult calculateBacktestMetrics(
            EtaBacktestJob job,
            Integer sampleLimit) {

        LambdaQueryWrapper<EtaPrediction> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                EtaPrediction::getSchoolId,
                job.getSchoolId()
        );

        wrapper.eq(
                EtaPrediction::getCampusId,
                job.getCampusId()
        );

        wrapper.eq(
                EtaPrediction::getModelVersion,
                job.getModelVersion()
        );

        wrapper.isNotNull(
                EtaPrediction::getPredictedDeliveryAt
        );

        wrapper.isNotNull(
                EtaPrediction::getActualDeliveryAt
        );

        wrapper.eq(
                EtaPrediction::getDeleted,
                NOT_DELETED
        );

        if (job.getStartTime() != null) {
            wrapper.ge(
                    EtaPrediction::getCreateTime,
                    job.getStartTime()
            );
        }

        if (job.getEndTime() != null) {
            wrapper.le(
                    EtaPrediction::getCreateTime,
                    job.getEndTime()
            );
        }

        wrapper.orderByAsc(
                EtaPrediction::getCreateTime
        );

        wrapper.last(
                "LIMIT " + sampleLimit
        );

        List<EtaPrediction> samples =
                etaPredictionMapper.selectList(wrapper);

        List<BigDecimal> errors =
                new ArrayList<>();

        for (EtaPrediction sample : samples) {
            BigDecimal error =
                    calculateAbsoluteErrorMinutes(
                            sample.getPredictedDeliveryAt(),
                            sample.getActualDeliveryAt()
                    );

            errors.add(error);

            /*
             * 顺手把误差回填到 eta_prediction。
             */
            LambdaUpdateWrapper<EtaPrediction> updateWrapper =
                    new LambdaUpdateWrapper<>();

            updateWrapper.eq(
                    EtaPrediction::getId,
                    sample.getId()
            );

            updateWrapper.eq(
                    EtaPrediction::getDeleted,
                    NOT_DELETED
            );

            updateWrapper.set(
                    EtaPrediction::getAbsoluteErrorMinutes,
                    error
            );

            updateWrapper.setSql(
                    "version = version + 1"
            );

            etaPredictionMapper.update(
                    null,
                    updateWrapper
            );
        }

        return buildMetricResult(errors);
    }

    private BacktestMetricResult buildMetricResult(
            List<BigDecimal> errors) {

        int sampleCount =
                errors == null ? 0 : errors.size();

        if (sampleCount == 0) {
            return new BacktestMetricResult(
                    0L,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO
            );
        }

        List<BigDecimal> sortedErrors =
                errors.stream()
                        .sorted()
                        .toList();

        BigDecimal sum =
                BigDecimal.ZERO;

        BigDecimal squareSum =
                BigDecimal.ZERO;

        long within10Count = 0;

        for (BigDecimal error : errors) {
            sum = sum.add(error);

            squareSum =
                    squareSum.add(
                            error.multiply(error)
                    );

            if (error.compareTo(
                    BigDecimal.TEN) <= 0) {
                within10Count++;
            }
        }

        BigDecimal mae =
                sum.divide(
                        BigDecimal.valueOf(sampleCount),
                        2,
                        RoundingMode.HALF_UP
                );

        BigDecimal mse =
                squareSum.divide(
                        BigDecimal.valueOf(sampleCount),
                        4,
                        RoundingMode.HALF_UP
                );

        BigDecimal rmse =
                BigDecimal.valueOf(
                        Math.sqrt(mse.doubleValue())
                ).setScale(
                        2,
                        RoundingMode.HALF_UP
                );

        BigDecimal within10Rate =
                BigDecimal.valueOf(within10Count)
                        .divide(
                                BigDecimal.valueOf(sampleCount),
                                4,
                                RoundingMode.HALF_UP
                        );

        BigDecimal p50 =
                percentile(
                        sortedErrors,
                        50
                );

        BigDecimal p90 =
                percentile(
                        sortedErrors,
                        90
                );

        return new BacktestMetricResult(
                (long) sampleCount,
                mae,
                rmse,
                within10Rate,
                p50,
                p90
        );
    }

    private void saveModelMetric(
            EtaBacktestJob job,
            BacktestMetricResult metricResult,
            Long adminId) {

        EtaModelMetric metric =
                new EtaModelMetric();

        metric.setSchoolId(job.getSchoolId());
        metric.setCampusId(job.getCampusId());
        metric.setModelVersion(job.getModelVersion());

        metric.setSampleCount(
                metricResult.sampleCount()
        );

        metric.setMaeMinutes(
                metricResult.maeMinutes()
        );

        metric.setRmseMinutes(
                metricResult.rmseMinutes()
        );

        metric.setWithin10MinutesRate(
                metricResult.within10MinutesRate()
        );

        metric.setP50ErrorMinutes(
                metricResult.p50ErrorMinutes()
        );

        metric.setP90ErrorMinutes(
                metricResult.p90ErrorMinutes()
        );

        metric.setPeriodStart(job.getStartTime());
        metric.setPeriodEnd(job.getEndTime());
        metric.setSourceJobId(job.getId());

        metric.setCreateUser(
                adminId == null ? 0L : adminId
        );

        metric.setUpdateUser(
                adminId == null ? 0L : adminId
        );

        metric.setDeleted(NOT_DELETED);

        etaModelMetricMapper.insert(metric);
    }

    private void markBacktestRunning(
            EtaBacktestJob job,
            Long adminId) {

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<EtaBacktestJob> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                EtaBacktestJob::getId,
                job.getId()
        );

        wrapper.eq(
                EtaBacktestJob::getVersion,
                safeVersion(job.getVersion())
        );

        wrapper.eq(
                EtaBacktestJob::getJobStatus,
                EtaBacktestJobStatusEnum.PENDING.getCode()
        );

        wrapper.eq(
                EtaBacktestJob::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                EtaBacktestJob::getJobStatus,
                EtaBacktestJobStatusEnum.RUNNING.getCode()
        );

        wrapper.set(
                EtaBacktestJob::getStartedAt,
                now
        );

        wrapper.set(
                EtaBacktestJob::getUpdateUser,
                adminId == null ? 0L : adminId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                etaBacktestJobMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_BACKTEST_STATUS_NOT_ALLOWED,
                    "ETA回测任务启动失败，任务状态已变化"
            );
        }

        EtaBacktestJob updated =
                etaBacktestJobMapper.selectById(
                        job.getId()
                );

        etaCacheService.putBacktestProgress(
                toEtaBacktestJobVO(updated)
        );
    }

    private void markBacktestSuccess(
            EtaBacktestJob job,
            BacktestMetricResult metricResult,
            Long adminId) {

        LocalDateTime now =
                LocalDateTime.now();

        EtaBacktestJob latest =
                etaBacktestJobMapper.selectById(
                        job.getId()
                );

        LambdaUpdateWrapper<EtaBacktestJob> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                EtaBacktestJob::getId,
                job.getId()
        );

        wrapper.eq(
                EtaBacktestJob::getVersion,
                safeVersion(latest.getVersion())
        );

        wrapper.eq(
                EtaBacktestJob::getJobStatus,
                EtaBacktestJobStatusEnum.RUNNING.getCode()
        );

        wrapper.eq(
                EtaBacktestJob::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                EtaBacktestJob::getJobStatus,
                EtaBacktestJobStatusEnum.SUCCESS.getCode()
        );

        wrapper.set(
                EtaBacktestJob::getSampleCount,
                metricResult.sampleCount()
        );

        wrapper.set(
                EtaBacktestJob::getMaeMinutes,
                metricResult.maeMinutes()
        );

        wrapper.set(
                EtaBacktestJob::getRmseMinutes,
                metricResult.rmseMinutes()
        );

        wrapper.set(
                EtaBacktestJob::getWithin10MinutesRate,
                metricResult.within10MinutesRate()
        );

        wrapper.set(
                EtaBacktestJob::getP50ErrorMinutes,
                metricResult.p50ErrorMinutes()
        );

        wrapper.set(
                EtaBacktestJob::getP90ErrorMinutes,
                metricResult.p90ErrorMinutes()
        );

        wrapper.set(
                EtaBacktestJob::getFinishedAt,
                now
        );

        wrapper.set(
                EtaBacktestJob::getFailReason,
                null
        );

        wrapper.set(
                EtaBacktestJob::getUpdateUser,
                adminId == null ? 0L : adminId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                etaBacktestJobMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_BACKTEST_STATUS_NOT_ALLOWED,
                    "ETA回测任务完成状态更新失败"
            );
        }

        EtaBacktestJob updated =
                etaBacktestJobMapper.selectById(
                        job.getId()
                );

        etaCacheService.putBacktestProgress(
                toEtaBacktestJobVO(updated)
        );
    }

    private void markBacktestFailed(
            EtaBacktestJob job,
            Long adminId,
            String failReason) {

        LocalDateTime now =
                LocalDateTime.now();

        EtaBacktestJob latest =
                etaBacktestJobMapper.selectById(
                        job.getId()
                );

        if (latest == null) {
            return;
        }

        LambdaUpdateWrapper<EtaBacktestJob> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                EtaBacktestJob::getId,
                job.getId()
        );

        wrapper.eq(
                EtaBacktestJob::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                EtaBacktestJob::getJobStatus,
                EtaBacktestJobStatusEnum.FAILED.getCode()
        );

        wrapper.set(
                EtaBacktestJob::getFinishedAt,
                now
        );

        wrapper.set(
                EtaBacktestJob::getFailReason,
                truncate(
                        failReason,
                        512
                )
        );

        wrapper.set(
                EtaBacktestJob::getUpdateUser,
                adminId == null ? 0L : adminId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        etaBacktestJobMapper.update(
                null,
                wrapper
        );

        EtaBacktestJob updated =
                etaBacktestJobMapper.selectById(
                        job.getId()
                );

        if (updated != null) {
            etaCacheService.putBacktestProgress(
                    toEtaBacktestJobVO(updated)
            );
        }
    }

    private EtaPrediction buildPrediction(
            String predictionNo,
            String requestId,
            EtaContext context,
            EtaCalculateResult calculateResult) {

        EtaPrediction prediction =
                new EtaPrediction();

        prediction.setPredictionNo(predictionNo);
        prediction.setRequestId(requestId);

        prediction.setSchoolId(context.getSchoolId());
        prediction.setCampusId(context.getCampusId());

        prediction.setUserId(context.getUserId());
        prediction.setRunnerId(context.getRunnerId());

        prediction.setOrderId(context.getOrderId());
        prediction.setOrderNo(context.getOrderNo());

        prediction.setCategoryId(context.getCategoryId());
        prediction.setPickupLocationId(context.getPickupLocationId());
        prediction.setDeliveryLocationId(context.getDeliveryLocationId());

        prediction.setPickupAddressDetail(
                context.getPickupAddressDetail()
        );

        prediction.setDeliveryAddressDetail(
                context.getDeliveryAddressDetail()
        );

        prediction.setItemWeightKg(context.getItemWeightKg());
        prediction.setPlannedStartTime(
                context.effectiveStartTime()
        );

        prediction.setOrderStatus(context.getOrderStatus());
        prediction.setTriggerType(context.getTriggerType());

        prediction.setDistanceMeters(
                calculateResult.getDistanceMeters()
        );

        prediction.setPickupMinutes(
                calculateResult.getPickupMinutes()
        );

        prediction.setDeliveryMinutes(
                calculateResult.getDeliveryMinutes()
        );

        prediction.setTotalMinutes(
                calculateResult.getTotalMinutes()
        );

        prediction.setConfidenceLowMinutes(
                calculateResult.getConfidenceLowMinutes()
        );

        prediction.setConfidenceHighMinutes(
                calculateResult.getConfidenceHighMinutes()
        );

        prediction.setPredictedPickupAt(
                calculateResult.getPredictedPickupAt()
        );

        prediction.setPredictedDeliveryAt(
                calculateResult.getPredictedDeliveryAt()
        );

        prediction.setActualDeliveryAt(null);
        prediction.setAbsoluteErrorMinutes(null);

        prediction.setModelMode(
                calculateResult.getModelMode()
        );

        prediction.setModelVersion(
                calculateResult.getModelVersion()
        );

        prediction.setFactorsJson(
                toJson(calculateResult.getFactors())
        );

        prediction.setInputSnapshotJson(
                buildInputSnapshotJson(context)
        );

        prediction.setVersion(0);
        prediction.setDeleted(NOT_DELETED);

        return prediction;
    }

    private EtaPrediction selectPredictionByRequestId(
            Long orderId,
            String requestId) {

        if (!StringUtils.hasText(requestId)) {
            return null;
        }

        LambdaQueryWrapper<EtaPrediction> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                EtaPrediction::getOrderId,
                orderId
        );

        wrapper.eq(
                EtaPrediction::getRequestId,
                requestId
        );

        wrapper.eq(
                EtaPrediction::getDeleted,
                NOT_DELETED
        );

        wrapper.last("LIMIT 1");

        return etaPredictionMapper.selectOne(wrapper);
    }

    private EtaConfig getEtaConfigWithCache(
            Long schoolId,
            Long campusId) {

        EtaConfig cached =
                etaCacheService.getConfig(
                        schoolId,
                        campusId
                );

        if (cached != null) {
            return cached;
        }

        EtaConfig config =
                etaConfigMapper.selectByCampus(
                        schoolId,
                        campusId
                );

        if (config == null
                || isDeleted(config.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_NOT_FOUND,
                    "ETA配置不存在"
            );
        }

        etaCacheService.putConfig(config);

        return config;
    }

    private CampusLocationDict getLocationOrThrow(
            Long locationId,
            String message) {

        if (locationId == null || locationId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    message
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
                    message
            );
        }

        if (location.getLongitude() == null
                || location.getLatitude() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_LOCATION_COORDINATE_MISSING,
                    "地点经纬度未配置，无法计算ETA"
            );
        }

        return location;
    }

    private BigDecimal calculateAbsoluteErrorMinutes(
            LocalDateTime predictedDeliveryAt,
            LocalDateTime actualDeliveryAt) {

        if (predictedDeliveryAt == null
                || actualDeliveryAt == null) {
            return BigDecimal.ZERO;
        }

        long millis =
                Math.abs(
                        Duration.between(
                                predictedDeliveryAt,
                                actualDeliveryAt
                        ).toMillis()
                );

        return BigDecimal.valueOf(millis)
                .divide(
                        BigDecimal.valueOf(60_000),
                        2,
                        RoundingMode.HALF_UP
                );
    }

    private BigDecimal percentile(
            List<BigDecimal> sortedErrors,
            int percentile) {

        if (sortedErrors == null
                || sortedErrors.isEmpty()) {
            return BigDecimal.ZERO;
        }

        int size =
                sortedErrors.size();

        int index =
                (int) Math.ceil(
                        percentile / 100.0 * size
                ) - 1;

        index =
                Math.max(
                        0,
                        Math.min(
                                index,
                                size - 1
                        )
                );

        return sortedErrors.get(index)
                .setScale(
                        2,
                        RoundingMode.HALF_UP
                );
    }

    private EtaEstimateVO toEtaEstimateVO(
            EtaPrediction prediction) {

        EtaEstimateVO vo =
                new EtaEstimateVO();

        vo.setPredictionId(prediction.getId());
        vo.setPredictionNo(prediction.getPredictionNo());

        vo.setOrderId(prediction.getOrderId());
        vo.setOrderNo(prediction.getOrderNo());

        vo.setUserId(prediction.getUserId());
        vo.setRunnerId(prediction.getRunnerId());

        vo.setCategoryId(prediction.getCategoryId());
        vo.setPickupLocationId(prediction.getPickupLocationId());
        vo.setDeliveryLocationId(prediction.getDeliveryLocationId());

        vo.setDistanceMeters(prediction.getDistanceMeters());
        vo.setPickupMinutes(prediction.getPickupMinutes());
        vo.setDeliveryMinutes(prediction.getDeliveryMinutes());

        vo.setEstimatedMinutes(prediction.getTotalMinutes());
        vo.setMinMinutes(prediction.getConfidenceLowMinutes());
        vo.setMaxMinutes(prediction.getConfidenceHighMinutes());

        vo.setPredictedPickupAt(prediction.getPredictedPickupAt());
        vo.setPredictedDeliveryAt(prediction.getPredictedDeliveryAt());

        vo.setModelMode(prediction.getModelMode());
        vo.setModelModeName(
                EtaModelModeEnum.getDescByCode(
                        prediction.getModelMode()
                )
        );

        vo.setModelVersion(prediction.getModelVersion());

        vo.setTriggerType(prediction.getTriggerType());
        vo.setTriggerTypeName(
                EtaTriggerTypeEnum.getDescByCode(
                        prediction.getTriggerType()
                )
        );

        vo.setFactorsJson(prediction.getFactorsJson());
        vo.setConfidenceLevel(
                calculateConfidenceLevel(
                        prediction.getConfidenceLowMinutes(),
                        prediction.getConfidenceHighMinutes(),
                        prediction.getTotalMinutes()
                )
        );

        vo.setAbsoluteErrorMinutes(
                prediction.getAbsoluteErrorMinutes()
        );

        vo.setCreateTime(prediction.getCreateTime());

        return vo;
    }

    private EtaBacktestJobVO toEtaBacktestJobVO(
            EtaBacktestJob job) {

        if (job == null) {
            return null;
        }

        EtaBacktestJobVO vo =
                new EtaBacktestJobVO();

        vo.setId(job.getId());
        vo.setJobNo(job.getJobNo());
        vo.setRequestId(job.getRequestId());

        vo.setSchoolId(job.getSchoolId());
        vo.setCampusId(job.getCampusId());

        vo.setModelVersion(job.getModelVersion());
        vo.setStartTime(job.getStartTime());
        vo.setEndTime(job.getEndTime());

        vo.setJobStatus(job.getJobStatus());
        vo.setJobStatusName(
                EtaBacktestJobStatusEnum.getDescByCode(
                        job.getJobStatus()
                )
        );

        vo.setSampleCount(job.getSampleCount());
        vo.setMaeMinutes(job.getMaeMinutes());
        vo.setRmseMinutes(job.getRmseMinutes());
        vo.setWithin10MinutesRate(
                job.getWithin10MinutesRate()
        );
        vo.setP50ErrorMinutes(job.getP50ErrorMinutes());
        vo.setP90ErrorMinutes(job.getP90ErrorMinutes());

        vo.setStartedAt(job.getStartedAt());
        vo.setFinishedAt(job.getFinishedAt());
        vo.setFailReason(job.getFailReason());

        vo.setVersion(job.getVersion());
        vo.setCreateTime(job.getCreateTime());
        vo.setUpdateTime(job.getUpdateTime());

        return vo;
    }

    private String calculateConfidenceLevel(
            Integer low,
            Integer high,
            Integer total) {

        if (low == null || high == null || total == null
                || total <= 0) {
            return "LOW";
        }

        int range =
                high - low;

        if (range <= 10) {
            return "HIGH";
        }

        if (range <= 20) {
            return "MEDIUM";
        }

        return "LOW";
    }

    private String buildInputSnapshotJson(
            EtaContext context) {

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put("schoolId", context.getSchoolId());
        snapshot.put("campusId", context.getCampusId());
        snapshot.put("userId", context.getUserId());
        snapshot.put("runnerId", context.getRunnerId());
        snapshot.put("orderId", context.getOrderId());
        snapshot.put("orderNo", context.getOrderNo());
        snapshot.put("categoryId", context.getCategoryId());
        snapshot.put("pickupLocationId", context.getPickupLocationId());
        snapshot.put("deliveryLocationId", context.getDeliveryLocationId());
        snapshot.put("orderStatus", context.getOrderStatus());
        snapshot.put("triggerType", context.getTriggerType());
        snapshot.put("plannedStartTime", context.effectiveStartTime());
        snapshot.put(
                "hasRunnerLocation",
                context.getRunnerLongitude() != null
                        && context.getRunnerLatitude() != null
        );
        snapshot.put(
                "runnerLocationReportTime",
                context.getRunnerLocationReportTime()
        );

        return toJson(snapshot);
    }

    private String toJson(
            Object value) {

        if (value == null) {
            return null;
        }

        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "JSON序列化失败"
            );
        }
    }

    private void validateBacktestMessage(
            EtaBacktestStartMessage message) {

        if (message == null || message.getJobId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA回测消息不能为空"
            );
        }
    }

    private void validateRecalculateMessage(
            EtaOrderRecalculateMessage message) {

        if (message == null
                || message.getOrderId() == null
                || message.getOrderId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA重算消息订单ID不能为空"
            );
        }

        if (!StringUtils.hasText(message.getEventId())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA重算消息eventId不能为空"
            );
        }

        if (!StringUtils.hasText(message.getTriggerType())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA重算触发类型不能为空"
            );
        }
    }

    private Integer normalizeSampleLimit(
            Long sampleLimit) {

        if (sampleLimit == null || sampleLimit <= 0) {
            return DEFAULT_SAMPLE_LIMIT;
        }

        return Math.min(
                sampleLimit.intValue(),
                MAX_SAMPLE_LIMIT
        );
    }

    private Integer safeVersion(
            Integer version) {

        return version == null ? 0 : version;
    }

    private Long defaultIfNull(
            Long value,
            Long defaultValue) {

        return value == null
                ? defaultValue
                : value;
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    private String truncate(
            String value,
            int maxLength) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(0, maxLength);
    }

    /**
     * 回测指标计算结果。
     */
    private record BacktestMetricResult(
            Long sampleCount,
            BigDecimal maeMinutes,
            BigDecimal rmseMinutes,
            BigDecimal within10MinutesRate,
            BigDecimal p50ErrorMinutes,
            BigDecimal p90ErrorMinutes
    ) {
    }
}