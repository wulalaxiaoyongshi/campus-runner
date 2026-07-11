package com.campus.runner.modules.eta.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.eta.dto.EtaBacktestStartDTO;
import com.campus.runner.modules.eta.dto.EtaConfigUpdateDTO;
import com.campus.runner.modules.eta.dto.EtaModelMetricQueryDTO;
import com.campus.runner.modules.eta.entity.EtaBacktestJob;
import com.campus.runner.modules.eta.entity.EtaConfig;
import com.campus.runner.modules.eta.entity.EtaModelMetric;
import com.campus.runner.modules.eta.enums.EtaBacktestJobStatusEnum;
import com.campus.runner.modules.eta.enums.EtaEnabledStatusEnum;
import com.campus.runner.modules.eta.enums.EtaModelModeEnum;
import com.campus.runner.modules.eta.mapper.EtaBacktestJobMapper;
import com.campus.runner.modules.eta.mapper.EtaConfigMapper;
import com.campus.runner.modules.eta.mapper.EtaModelMetricMapper;
import com.campus.runner.modules.eta.outbox.EtaOutboxEventWriter;
import com.campus.runner.modules.eta.service.AdminEtaService;
import com.campus.runner.modules.eta.support.EtaNoGenerator;
import com.campus.runner.modules.eta.vo.EtaBacktestJobVO;
import com.campus.runner.modules.eta.vo.EtaConfigVO;
import com.campus.runner.modules.eta.vo.EtaModelMetricListVO;
import com.campus.runner.modules.eta.vo.EtaModelMetricVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 后台 ETA 管理服务实现。
 *
 * 对应 4 个后台接口：
 * 1. POST /admin-api/v1/eta/backtests
 *    启动 ETA 回测任务。
 *
 * 2. GET /admin-api/v1/eta/config
 *    查询 ETA 配置。
 *
 * 3. PUT /admin-api/v1/eta/config
 *    修改 ETA 配置。
 *
 * 4. GET /admin-api/v1/eta/model-metrics
 *    查询 ETA 模型指标。
 *
 * 企业级关键点：
 * 1. ETA 配置低频修改、高频读取，所以查询配置使用 Redis 缓存。
 * 2. 修改 ETA 配置使用 version 乐观锁，防止两个管理员互相覆盖。
 * 3. 修改 ETA 配置成功后删除 Redis 缓存，避免继续使用旧配置。
 * 4. 启动回测任务使用 requestId + idempotent_record 做幂等。
 * 5. 启动回测不直接发 RocketMQ，而是同事务写 outbox_event。
 * 6. 由 outbox 扫描器可靠投递 MQ，避免 MQ 发送失败导致任务丢失。
 */
@Service
@RequiredArgsConstructor
public class AdminEtaServiceImpl implements AdminEtaService {

    private static final Long NOT_DELETED = 0L;

    private static final String ETA_CONFIG_UPDATE_KEY_PREFIX =
            "ADMIN_ETA:CONFIG_UPDATE:";

    private static final String ETA_BACKTEST_START_KEY_PREFIX =
            "ADMIN_ETA:BACKTEST_START:";

    private final EtaConfigMapper etaConfigMapper;

    private final EtaBacktestJobMapper etaBacktestJobMapper;

    private final EtaModelMetricMapper etaModelMetricMapper;

    private final EtaCacheService etaCacheService;

    /**
     * ETA Outbox 事件写入器。
     *
     * 启动 ETA 回测时，不直接发 MQ，
     * 而是先写 outbox_event。
     */
    private final EtaOutboxEventWriter etaOutboxEventWriter;

    private final IdempotentService idempotentService;

    private final ObjectMapper objectMapper;

    @Value("${campus-runner.organization.default-school-id:1}")
    private Long defaultSchoolId;

    @Value("${campus-runner.organization.default-campus-id:1}")
    private Long defaultCampusId;

    /**
     * 启动 ETA 回测任务。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public EtaBacktestJobVO startBacktest(
            EtaBacktestStartDTO startDTO) {

        Long adminId =
                getCurrentAdminId();

        normalizeBacktestStartDTO(startDTO);
        validateBacktestStartDTO(startDTO);

        Map<String, Object> requestParams =
                buildBacktestStartRequestParams(
                        adminId,
                        startDTO
                );

        String requestHash =
                buildRequestHash(requestParams);

        String idempotentKey =
                ETA_BACKTEST_START_KEY_PREFIX
                        + adminId
                        + ":"
                        + startDTO.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .ETA_BACKTEST_START
                        .getCode(),
                null,
                null,
                requestHash,
                null,
                adminId,
                EtaBacktestJobVO.class,
                () -> doStartBacktest(
                        startDTO,
                        adminId
                )
        );
    }

    /**
     * 查询 ETA 配置。
     */
    @Override
    @Transactional(readOnly = true)
    public EtaConfigVO getConfig() {

        EtaConfig config =
                getEtaConfigWithCache(
                        defaultSchoolId,
                        defaultCampusId
                );

        return toEtaConfigVO(config);
    }

    /**
     * 修改 ETA 配置。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public EtaConfigVO updateConfig(
            EtaConfigUpdateDTO updateDTO) {

        Long adminId =
                getCurrentAdminId();

        normalizeConfigUpdateDTO(updateDTO);
        validateConfigUpdateDTO(updateDTO);

        EtaConfig current =
                getEtaConfigFromDbOrThrow(
                        defaultSchoolId,
                        defaultCampusId
                );

        Map<String, Object> requestParams =
                buildConfigUpdateRequestParams(
                        adminId,
                        current.getId(),
                        updateDTO
                );

        String requestHash =
                buildRequestHash(requestParams);

        String idempotentKey =
                ETA_CONFIG_UPDATE_KEY_PREFIX
                        + adminId
                        + ":"
                        + updateDTO.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .ETA_CONFIG_UPDATE
                        .getCode(),
                current.getId(),
                String.valueOf(current.getId()),
                requestHash,
                null,
                adminId,
                EtaConfigVO.class,
                () -> doUpdateConfig(
                        current,
                        updateDTO,
                        adminId
                )
        );
    }

    /**
     * 查询 ETA 模型指标。
     */
    @Override
    @Transactional(readOnly = true)
    public EtaModelMetricListVO getModelMetrics(
            EtaModelMetricQueryDTO queryDTO) {

        normalizeModelMetricQuery(queryDTO);
        validateModelMetricQuery(queryDTO);

        EtaConfig config =
                getEtaConfigWithCache(
                        defaultSchoolId,
                        defaultCampusId
                );

        String modelVersion =
                StringUtils.hasText(queryDTO.getModelVersion())
                        ? queryDTO.getModelVersion()
                        : config.getActiveModelVersion();

        LambdaQueryWrapper<EtaModelMetric> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                EtaModelMetric::getSchoolId,
                defaultSchoolId
        );

        wrapper.eq(
                EtaModelMetric::getCampusId,
                defaultCampusId
        );

        wrapper.eq(
                EtaModelMetric::getModelVersion,
                modelVersion
        );

        wrapper.eq(
                EtaModelMetric::getDeleted,
                NOT_DELETED
        );

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    EtaModelMetric::getPeriodStart,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    EtaModelMetric::getPeriodEnd,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                EtaModelMetric::getPeriodEnd
        );

        wrapper.orderByDesc(
                EtaModelMetric::getId
        );

        wrapper.last(
                "LIMIT " + queryDTO.getLimit()
        );

        List<EtaModelMetricVO> records =
                etaModelMetricMapper
                        .selectList(wrapper)
                        .stream()
                        .map(this::toEtaModelMetricVO)
                        .toList();

        EtaModelMetricListVO vo =
                new EtaModelMetricListVO();

        vo.setModelVersion(modelVersion);
        vo.setTotal(records.size());
        vo.setRecords(records);

        return vo;
    }

    /**
     * 真正创建回测任务。
     *
     * 这里会同事务写入：
     * 1. eta_backtest_job
     * 2. outbox_event
     */
    private EtaBacktestJobVO doStartBacktest(
            EtaBacktestStartDTO startDTO,
            Long adminId) {

        EtaBacktestJob job =
                new EtaBacktestJob();

        job.setJobNo(
                EtaNoGenerator.backtestJobNo()
        );

        job.setRequestId(
                startDTO.getRequestId()
        );

        job.setSchoolId(defaultSchoolId);
        job.setCampusId(defaultCampusId);

        job.setModelVersion(
                startDTO.getModelVersion()
        );

        job.setStartTime(
                startDTO.getStartTime()
        );

        job.setEndTime(
                startDTO.getEndTime()
        );

        job.setJobStatus(
                EtaBacktestJobStatusEnum
                        .PENDING
                        .getCode()
        );

        job.setSampleCount(0L);
        job.setVersion(0);
        job.setDeleted(NOT_DELETED);
        job.setCreateUser(adminId);
        job.setUpdateUser(adminId);

        try {
            int rows =
                    etaBacktestJobMapper.insert(job);

            if (rows != 1 || job.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.ETA_BACKTEST_STATUS_NOT_ALLOWED,
                        "ETA回测任务创建失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_BACKTEST_JOB_DUPLICATED
            );
        }

        EtaBacktestJobVO jobVO =
                toEtaBacktestJobVO(job);

        /*
         * Redis：缓存回测任务进度。
         */
        etaCacheService.putBacktestProgress(jobVO);

        /*
         * Outbox：写本地消息表。
         *
         * 不直接发送 MQ。
         *
         * 这样可以保证：
         * eta_backtest_job 写成功时，outbox_event 也一定写成功。
         */
        etaOutboxEventWriter.saveBacktestStartEvent(
                job,
                startDTO,
                adminId
        );

        return jobVO;
    }

    /**
     * 真正修改 ETA 配置。
     */
    private EtaConfigVO doUpdateConfig(
            EtaConfig current,
            EtaConfigUpdateDTO updateDTO,
            Long adminId) {

        if (!current.getVersion()
                .equals(updateDTO.getVersion())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_CONCURRENT_CHANGED,
                    "ETA配置已被修改，请刷新后重试"
            );
        }

        LambdaUpdateWrapper<EtaConfig> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                EtaConfig::getId,
                current.getId()
        );

        wrapper.eq(
                EtaConfig::getVersion,
                updateDTO.getVersion()
        );

        wrapper.eq(
                EtaConfig::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                EtaConfig::getEnabled,
                updateDTO.getEnabled()
        );

        wrapper.set(
                EtaConfig::getRecalculateIntervalSeconds,
                updateDTO.getRecalculateIntervalSeconds()
        );

        wrapper.set(
                EtaConfig::getLocationChangeThresholdMeters,
                updateDTO.getLocationChangeThresholdMeters()
        );

        wrapper.set(
                EtaConfig::getFallbackPickupMinutes,
                updateDTO.getFallbackPickupMinutes()
        );

        wrapper.set(
                EtaConfig::getFallbackDeliveryMinutesPerKm,
                updateDTO.getFallbackDeliveryMinutesPerKm()
        );

        wrapper.set(
                EtaConfig::getModelMode,
                updateDTO.getModelMode()
        );

        wrapper.set(
                EtaConfig::getActiveModelVersion,
                updateDTO.getActiveModelVersion()
        );

        wrapper.set(
                EtaConfig::getUpdateUser,
                adminId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                etaConfigMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_CONCURRENT_CHANGED,
                    "ETA配置已被修改，请刷新后重试"
            );
        }

        EtaConfig updated =
                etaConfigMapper.selectById(
                        current.getId()
                );

        if (updated == null
                || isDeleted(updated.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_NOT_FOUND
            );
        }

        /*
         * Redis：删除旧配置缓存。
         */
        etaCacheService.evictConfig(
                updated.getSchoolId(),
                updated.getCampusId()
        );

        /*
         * Redis：写入新配置缓存。
         */
        etaCacheService.putConfig(updated);

        return toEtaConfigVO(updated);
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
                getEtaConfigFromDbOrThrow(
                        schoolId,
                        campusId
                );

        etaCacheService.putConfig(config);

        return config;
    }

    private EtaConfig getEtaConfigFromDbOrThrow(
            Long schoolId,
            Long campusId) {

        EtaConfig config =
                etaConfigMapper.selectByCampus(
                        schoolId,
                        campusId
                );

        if (config == null
                || isDeleted(config.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_NOT_FOUND
            );
        }

        return config;
    }

    private void normalizeBacktestStartDTO(
            EtaBacktestStartDTO startDTO) {

        if (startDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "回测请求不能为空"
            );
        }

        startDTO.setRequestId(
                trimToNull(startDTO.getRequestId())
        );

        startDTO.setModelVersion(
                trimToNull(startDTO.getModelVersion())
        );

        if (startDTO.getSampleLimit() == null
                || startDTO.getSampleLimit() < 1) {
            startDTO.setSampleLimit(1000L);
        }

        if (startDTO.getSampleLimit() > 10000) {
            startDTO.setSampleLimit(10000L);
        }
    }

    private void validateBacktestStartDTO(
            EtaBacktestStartDTO startDTO) {

        validateRequestId(
                startDTO.getRequestId()
        );

        if (!StringUtils.hasText(
                startDTO.getModelVersion())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "模型版本不能为空"
            );
        }

        if (startDTO.getStartTime() == null
                || startDTO.getEndTime() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_BACKTEST_TIME_RANGE_INVALID,
                    "回测开始时间和结束时间不能为空"
            );
        }

        if (!startDTO.getStartTime()
                .isBefore(startDTO.getEndTime())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_BACKTEST_TIME_RANGE_INVALID,
                    "回测开始时间必须早于结束时间"
            );
        }

        if (startDTO.getEndTime()
                .isAfter(LocalDateTime.now())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_BACKTEST_TIME_RANGE_INVALID,
                    "回测结束时间不能晚于当前时间"
            );
        }
    }

    private void normalizeConfigUpdateDTO(
            EtaConfigUpdateDTO updateDTO) {

        if (updateDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA配置请求不能为空"
            );
        }

        updateDTO.setRequestId(
                trimToNull(updateDTO.getRequestId())
        );

        updateDTO.setModelMode(
                trimToNull(updateDTO.getModelMode())
        );

        updateDTO.setActiveModelVersion(
                trimToNull(updateDTO.getActiveModelVersion())
        );

        if (updateDTO.getFallbackDeliveryMinutesPerKm() != null) {
            updateDTO.setFallbackDeliveryMinutesPerKm(
                    updateDTO.getFallbackDeliveryMinutesPerKm()
                            .setScale(
                                    2,
                                    RoundingMode.HALF_UP
                            )
            );
        }
    }

    private void validateConfigUpdateDTO(
            EtaConfigUpdateDTO updateDTO) {

        validateRequestId(
                updateDTO.getRequestId()
        );

        if (!EtaEnabledStatusEnum.isValid(
                updateDTO.getEnabled())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_INVALID,
                    "启用状态不合法"
            );
        }

        if (updateDTO.getRecalculateIntervalSeconds() == null
                || updateDTO.getRecalculateIntervalSeconds() < 10
                || updateDTO.getRecalculateIntervalSeconds() > 3600) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_INVALID,
                    "重新计算间隔必须在10到3600秒之间"
            );
        }

        if (updateDTO.getLocationChangeThresholdMeters() == null
                || updateDTO.getLocationChangeThresholdMeters() < 10
                || updateDTO.getLocationChangeThresholdMeters() > 5000) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_INVALID,
                    "位置变化阈值必须在10到5000米之间"
            );
        }

        if (updateDTO.getFallbackPickupMinutes() == null
                || updateDTO.getFallbackPickupMinutes() < 0
                || updateDTO.getFallbackPickupMinutes() > 180) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_INVALID,
                    "兜底取件分钟数必须在0到180之间"
            );
        }

        if (updateDTO.getFallbackDeliveryMinutesPerKm() == null
                || updateDTO.getFallbackDeliveryMinutesPerKm()
                .compareTo(BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_INVALID,
                    "兜底每公里配送分钟数必须大于0"
            );
        }

        if (!EtaModelModeEnum.isValid(
                updateDTO.getModelMode())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_INVALID,
                    "模型模式不合法"
            );
        }

        if (!StringUtils.hasText(
                updateDTO.getActiveModelVersion())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_INVALID,
                    "模型版本不能为空"
            );
        }

        if (updateDTO.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_CONCURRENT_CHANGED,
                    "缺少配置版本号，请刷新后重试"
            );
        }
    }

    private void normalizeModelMetricQuery(
            EtaModelMetricQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "模型指标查询参数不能为空"
            );
        }

        queryDTO.setModelVersion(
                trimToNull(queryDTO.getModelVersion())
        );

        if (queryDTO.getLimit() == null
                || queryDTO.getLimit() < 1) {
            queryDTO.setLimit(20L);
        }

        if (queryDTO.getLimit() > 100) {
            queryDTO.setLimit(100L);
        }
    }

    private void validateModelMetricQuery(
            EtaModelMetricQueryDTO queryDTO) {

        if (queryDTO.getBeginTime() != null
                && queryDTO.getEndTime() != null
                && queryDTO.getBeginTime()
                .isAfter(queryDTO.getEndTime())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "开始时间不能晚于结束时间"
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

    private Map<String, Object> buildBacktestStartRequestParams(
            Long adminId,
            EtaBacktestStartDTO startDTO) {

        Map<String, Object> params =
                new TreeMap<>();

        params.put("operation", "ETA_BACKTEST_START");
        params.put("adminId", adminId);
        params.put("requestId", startDTO.getRequestId());
        params.put("modelVersion", startDTO.getModelVersion());
        params.put("startTime", startDTO.getStartTime());
        params.put("endTime", startDTO.getEndTime());
        params.put("sampleLimit", startDTO.getSampleLimit());

        return params;
    }

    private Map<String, Object> buildConfigUpdateRequestParams(
            Long adminId,
            Long configId,
            EtaConfigUpdateDTO updateDTO) {

        Map<String, Object> params =
                new TreeMap<>();

        params.put("operation", "ETA_CONFIG_UPDATE");
        params.put("adminId", adminId);
        params.put("configId", configId);
        params.put("requestId", updateDTO.getRequestId());
        params.put("enabled", updateDTO.getEnabled());

        params.put(
                "recalculateIntervalSeconds",
                updateDTO.getRecalculateIntervalSeconds()
        );

        params.put(
                "locationChangeThresholdMeters",
                updateDTO.getLocationChangeThresholdMeters()
        );

        params.put(
                "fallbackPickupMinutes",
                updateDTO.getFallbackPickupMinutes()
        );

        params.put(
                "fallbackDeliveryMinutesPerKm",
                updateDTO.getFallbackDeliveryMinutesPerKm()
        );

        params.put("modelMode", updateDTO.getModelMode());

        params.put(
                "activeModelVersion",
                updateDTO.getActiveModelVersion()
        );

        params.put("version", updateDTO.getVersion());

        return params;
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

    private EtaConfigVO toEtaConfigVO(
            EtaConfig config) {

        EtaConfigVO vo =
                new EtaConfigVO();

        vo.setId(config.getId());
        vo.setSchoolId(config.getSchoolId());
        vo.setCampusId(config.getCampusId());

        vo.setEnabled(config.getEnabled());
        vo.setEnabledName(
                EtaEnabledStatusEnum.getDescByCode(
                        config.getEnabled()
                )
        );

        vo.setRecalculateIntervalSeconds(
                config.getRecalculateIntervalSeconds()
        );

        vo.setLocationChangeThresholdMeters(
                config.getLocationChangeThresholdMeters()
        );

        vo.setFallbackPickupMinutes(
                config.getFallbackPickupMinutes()
        );

        vo.setFallbackDeliveryMinutesPerKm(
                config.getFallbackDeliveryMinutesPerKm()
        );

        vo.setModelMode(config.getModelMode());
        vo.setModelModeName(
                EtaModelModeEnum.getDescByCode(
                        config.getModelMode()
                )
        );

        vo.setActiveModelVersion(
                config.getActiveModelVersion()
        );

        vo.setVersion(config.getVersion());
        vo.setCreateTime(config.getCreateTime());
        vo.setUpdateTime(config.getUpdateTime());

        return vo;
    }

    private EtaBacktestJobVO toEtaBacktestJobVO(
            EtaBacktestJob job) {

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

        vo.setP50ErrorMinutes(
                job.getP50ErrorMinutes()
        );

        vo.setP90ErrorMinutes(
                job.getP90ErrorMinutes()
        );

        vo.setStartedAt(job.getStartedAt());
        vo.setFinishedAt(job.getFinishedAt());
        vo.setFailReason(job.getFailReason());

        vo.setVersion(job.getVersion());
        vo.setCreateTime(job.getCreateTime());
        vo.setUpdateTime(job.getUpdateTime());

        return vo;
    }

    private EtaModelMetricVO toEtaModelMetricVO(
            EtaModelMetric metric) {

        EtaModelMetricVO vo =
                new EtaModelMetricVO();

        vo.setId(metric.getId());

        vo.setSchoolId(metric.getSchoolId());
        vo.setCampusId(metric.getCampusId());

        vo.setModelVersion(metric.getModelVersion());
        vo.setSampleCount(metric.getSampleCount());

        vo.setMaeMinutes(metric.getMaeMinutes());
        vo.setRmseMinutes(metric.getRmseMinutes());

        vo.setWithin10MinutesRate(
                metric.getWithin10MinutesRate()
        );

        vo.setP50ErrorMinutes(
                metric.getP50ErrorMinutes()
        );

        vo.setP90ErrorMinutes(
                metric.getP90ErrorMinutes()
        );

        vo.setPeriodStart(metric.getPeriodStart());
        vo.setPeriodEnd(metric.getPeriodEnd());
        vo.setSourceJobId(metric.getSourceJobId());

        vo.setCreateTime(metric.getCreateTime());

        return vo;
    }

    private Long getCurrentAdminId() {

        Object loginId;

        try {
            loginId =
                    StpKit.ADMIN.getLoginId();
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员未登录或登录已失效"
            );
        }

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员未登录或登录已失效"
            );
        }

        try {
            return Long.valueOf(
                    loginId.toString()
            );
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员登录ID不合法"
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

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}