package com.campus.runner.modules.eta.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.category.entity.Category;
import com.campus.runner.modules.category.mapper.CategoryMapper;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.eta.dto.EtaEstimateDTO;
import com.campus.runner.modules.eta.dto.EtaHistoryQueryDTO;
import com.campus.runner.modules.eta.engine.EtaCalculateResult;
import com.campus.runner.modules.eta.engine.EtaContext;
import com.campus.runner.modules.eta.engine.EtaRuleEngine;
import com.campus.runner.modules.eta.entity.EtaConfig;
import com.campus.runner.modules.eta.entity.EtaPrediction;
import com.campus.runner.modules.eta.enums.EtaModelModeEnum;
import com.campus.runner.modules.eta.enums.EtaTriggerTypeEnum;
import com.campus.runner.modules.eta.mapper.EtaConfigMapper;
import com.campus.runner.modules.eta.mapper.EtaPredictionMapper;
import com.campus.runner.modules.eta.service.AppEtaService;
import com.campus.runner.modules.eta.support.EtaNoGenerator;
import com.campus.runner.modules.eta.vo.EtaEstimateVO;
import com.campus.runner.modules.eta.vo.EtaHistoryListVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.realtime.entity.RunnerLocationLatest;
import com.campus.runner.modules.realtime.mapper.RunnerLocationLatestMapper;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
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
import java.util.Objects;
import java.util.TreeMap;

/**
 * App 端 ETA 服务实现。
 *
 * 实现接口：
 * 1. POST /app-api/v1/eta/estimate
 *    下单前估算配送 ETA。
 *
 * 2. GET /app-api/v1/orders/{orderId}/eta
 *    查询订单最新 ETA。
 *
 * 3. GET /app-api/v1/orders/{orderId}/eta-history
 *    查询订单 ETA 变化记录。
 *
 * 企业级关键点：
 * 1. 下单前估算使用 requestId + idempotent_record 做强幂等。
 * 2. 相同输入短时间重复估算时使用 Redis 短缓存，减少重复计算。
 * 3. 查询订单最新 ETA 时先读 Redis，缓存没有再查 eta_prediction。
 * 4. 查询订单 ETA 必须校验当前用户是否是订单用户或订单跑腿员。
 * 5. ETA 计算使用 EtaRuleEngine，后续可替换成 AI 模型服务。
 */
@Service
@RequiredArgsConstructor
public class AppEtaServiceImpl implements AppEtaService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer STATUS_ENABLED = 1;

    private static final Integer NORMAL_USER_STATUS = 1;

    private static final String PRE_ORDER_ESTIMATE_KEY_PREFIX =
            "APP_ETA:PRE_ORDER_ESTIMATE:";

    private final EtaConfigMapper etaConfigMapper;

    private final EtaPredictionMapper etaPredictionMapper;

    private final CampusOrderMapper campusOrderMapper;

    private final CategoryMapper categoryMapper;

    private final CampusLocationDictMapper campusLocationDictMapper;

    private final RunnerLocationLatestMapper runnerLocationLatestMapper;

    private final SysUserMapper sysUserMapper;

    private final EtaRuleEngine etaRuleEngine;

    private final EtaCacheService etaCacheService;

    private final IdempotentService idempotentService;

    private final ObjectMapper objectMapper;

    @Value("${campus-runner.organization.default-school-id:1}")
    private Long defaultSchoolId;

    @Value("${campus-runner.organization.default-campus-id:1}")
    private Long defaultCampusId;

    /**
     * 下单前估算配送 ETA。
     *
     * 业务流程：
     * 1. 获取当前 App 登录用户。
     * 2. 标准化和校验请求参数。
     * 3. 生成 requestHash。
     * 4. 使用 idempotent_record 做强幂等。
     * 5. 在幂等业务体内，优先查 Redis 短缓存。
     * 6. 没有缓存则调用 ETA 引擎计算。
     * 7. 保存 eta_prediction。
     * 8. 写入 Redis 短缓存。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public EtaEstimateVO estimateBeforeOrder(
            EtaEstimateDTO estimateDTO) {

        Long userId = getCurrentAppUserId();

        SysUser user = getEnabledAppUser(userId);

        normalizeEstimateDTO(estimateDTO);
        validateEstimateDTO(estimateDTO);

        /*
         * 先读取 ETA 配置。
         * 因为 Redis 预估缓存 key 要带 config.version。
         */
        EtaConfig config =
                getEtaConfigWithCache(
                        user.getSchoolId(),
                        user.getCampusId()
                );

        /*
         * Redis 缓存 hash：
         * 不包含 requestId。
         * 包含 config.version。
         */
        String preEstimateCacheHash =
                buildPreEstimateCacheHash(
                        estimateDTO,
                        config
                );
        /*
         * 先查 Redis。
         * 命中就直接返回，不走幂等表。
         */
        EtaEstimateVO cached =
                etaCacheService.getPreEstimate(
                        userId,
                        preEstimateCacheHash
                );

        if (cached != null) {
            return cached;
        }


        /*
         * Redis 没命中，再走幂等。
         */
        Map<String, Object> requestParams =
                buildEstimateRequestParams(
                        userId,
                        estimateDTO
                );


        String requestHash =
                buildRequestHash(requestParams);

        String idempotentKey =
                PRE_ORDER_ESTIMATE_KEY_PREFIX
                        + userId
                        + ":"
                        + estimateDTO.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .ETA_PRE_ORDER_ESTIMATE
                        .getCode(),
                null,
                null,
                requestHash,
                null,
                userId,
                EtaEstimateVO.class,
                () -> doEstimateBeforeOrder(
                        user,
                        userId,
                        estimateDTO,
                        preEstimateCacheHash
                )
        );
    }

    /**
     * 查询订单最新 ETA。
     *
     * 业务流程：
     * 1. 校验当前用户是否能查看该订单。
     * 2. 先查 Redis：ETA:LATEST:{orderId}。
     * 3. Redis 没有，再查 eta_prediction 最新一条。
     * 4. 如果数据库也没有，就根据订单信息实时计算一条，并保存。
     * 5. 写 Redis 最新 ETA 缓存。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public EtaEstimateVO getOrderLatestEta(
            Long orderId) {

        Long userId =
                getCurrentAppUserId();

        CampusOrder order =
                getOrderOrThrow(orderId);

        checkOrderEtaVisible(
                order,
                userId
        );

        EtaEstimateVO cached =
                etaCacheService.getLatestEta(
                        order.getId()
                );

        if (cached != null) {
            return cached;
        }

        EtaPrediction latest =
                etaPredictionMapper.selectLatestByOrderId(
                        order.getId()
                );

        if (latest != null) {
            EtaEstimateVO latestVO =
                    toEtaEstimateVO(latest);

            etaCacheService.putLatestEta(
                    order.getId(),
                    latestVO
            );

            return latestVO;
        }

        /*
         * 如果订单还没有 ETA 历史，
         * 这里实时生成一条。
         *
         * 注意：
         * 这是为了保证订单详情页第一次查询时也能返回 ETA。
         */
        EtaEstimateVO generated =
                calculateAndSaveForOrder(
                        order,
                        EtaTriggerTypeEnum.MANUAL.getCode(),
                        userId
                );

        etaCacheService.putLatestEta(
                order.getId(),
                generated
        );

        return generated;
    }

    /**
     * 查询订单 ETA 变化记录。
     *
     * 业务流程：
     * 1. 校验当前用户是否能查看该订单。
     * 2. 查询 eta_prediction 历史列表。
     * 3. 按创建时间倒序返回。
     *
     * 这个接口不使用 Redis。
     * 原因：
     * ETA 历史不是高频实时数据，直接查 MySQL 更简单、更可靠。
     */
    @Override
    @Transactional(readOnly = true)
    public EtaHistoryListVO getOrderEtaHistory(
            Long orderId,
            EtaHistoryQueryDTO queryDTO) {

        Long userId =
                getCurrentAppUserId();

        CampusOrder order =
                getOrderOrThrow(orderId);

        checkOrderEtaVisible(
                order,
                userId
        );

        normalizeHistoryQuery(queryDTO);

        LambdaQueryWrapper<EtaPrediction> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                EtaPrediction::getOrderId,
                order.getId()
        );

        wrapper.eq(
                EtaPrediction::getDeleted,
                NOT_DELETED
        );

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    EtaPrediction::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    EtaPrediction::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                EtaPrediction::getCreateTime
        );

        wrapper.orderByDesc(
                EtaPrediction::getId
        );

        wrapper.last(
                "LIMIT " + queryDTO.getLimit()
        );

        List<EtaEstimateVO> records =
                etaPredictionMapper
                        .selectList(wrapper)
                        .stream()
                        .map(this::toEtaEstimateVO)
                        .toList();

        EtaHistoryListVO vo =
                new EtaHistoryListVO();

        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setTotal(records.size());
        vo.setRecords(records);

        return vo;
    }

    /**
     * 下单前估算的真正业务逻辑。
     *
     * 这里会先尝试 Redis 短缓存。
     * 如果用户短时间内用完全相同参数重复估算，
     * 可以直接返回缓存，减少重复计算。
     */
    private EtaEstimateVO doEstimateBeforeOrder(
            SysUser user,
            Long userId,
            EtaEstimateDTO estimateDTO,
            String requestHash) {

        Long schoolId =
                defaultIfNull(
                        user.getSchoolId(),
                        defaultSchoolId
                );

        Long campusId =
                defaultIfNull(
                        user.getCampusId(),
                        defaultCampusId
                );

        Category category =
                getEnabledCategory(
                        estimateDTO.getCategoryId(),
                        schoolId,
                        campusId
                );

        CampusLocationDict pickupLocation =
                getEnabledLocation(
                        estimateDTO.getPickupLocationId(),
                        schoolId,
                        campusId,
                        "取件地点不存在或已禁用"
                );

        CampusLocationDict deliveryLocation =
                getEnabledLocation(
                        estimateDTO.getDeliveryLocationId(),
                        schoolId,
                        campusId,
                        "送达地点不存在或已禁用"
                );

        EtaConfig config =
                getEtaConfigWithCache(
                        schoolId,
                        campusId
                );

        EtaContext context =
                EtaContext.builder()
                        .schoolId(schoolId)
                        .campusId(campusId)
                        .userId(userId)
                        .runnerId(null)
                        .orderId(null)
                        .orderNo(null)
                        .categoryId(category.getId())
                        .pickupLocationId(pickupLocation.getId())
                        .deliveryLocationId(deliveryLocation.getId())
                        .pickupAddressDetail(
                                estimateDTO.getPickupAddressDetail()
                        )
                        .deliveryAddressDetail(
                                estimateDTO.getDeliveryAddressDetail()
                        )
                        .itemWeightKg(
                                estimateDTO.getWeightKg()
                        )
                        .orderStatus(null)
                        .triggerType(
                                EtaTriggerTypeEnum.PRE_ORDER.getCode()
                        )
                        .pickupLongitude(
                                pickupLocation.getLongitude()
                        )
                        .pickupLatitude(
                                pickupLocation.getLatitude()
                        )
                        .deliveryLongitude(
                                deliveryLocation.getLongitude()
                        )
                        .deliveryLatitude(
                                deliveryLocation.getLatitude()
                        )
                        .runnerLongitude(null)
                        .runnerLatitude(null)
                        .runnerLocationReportTime(null)
                        .plannedStartTime(
                                estimateDTO.getExpectDeliveryTime()
                        )
                        .build();

        EtaCalculateResult calculateResult =
                etaRuleEngine.calculate(
                        config,
                        context
                );

        EtaPrediction prediction =
                buildPrediction(
                        EtaNoGenerator.predictionNo(),
                        estimateDTO.getRequestId(),
                        context,
                        calculateResult,
                        null
                );

        prediction.setCreateUser(userId);
        prediction.setUpdateUser(userId);

        insertPrediction(prediction);

        EtaEstimateVO vo =
                toEtaEstimateVO(prediction);

        etaCacheService.putPreEstimate(
                userId,
                requestHash,
                vo
        );

        return vo;
    }

    /**
     * 根据订单信息计算并保存 ETA。
     *
     * 用于：
     * 1. 订单详情第一次查询 ETA。
     * 2. 后续 MQ 消费者也可以复用类似逻辑。
     */
    private EtaEstimateVO calculateAndSaveForOrder(
            CampusOrder order,
            String triggerType,
            Long operatorId) {

        Category category =
                getEnabledCategory(
                        order.getCategoryId(),
                        order.getSchoolId(),
                        order.getCampusId()
                );

        CampusLocationDict pickupLocation =
                getEnabledLocation(
                        order.getPickupLocationId(),
                        order.getSchoolId(),
                        order.getCampusId(),
                        "取件地点不存在或已禁用"
                );

        CampusLocationDict deliveryLocation =
                getEnabledLocation(
                        order.getDeliveryLocationId(),
                        order.getSchoolId(),
                        order.getCampusId(),
                        "送达地点不存在或已禁用"
                );

        RunnerLocationLatest runnerLatest =
                null;

        if (order.getRunnerId() != null) {
            runnerLatest =
                    runnerLocationLatestMapper
                            .selectByOrderId(
                                    order.getId()
                            );
        }

        EtaConfig config =
                getEtaConfigWithCache(
                        order.getSchoolId(),
                        order.getCampusId()
                );

        EtaContext context =
                EtaContext.builder()
                        .schoolId(order.getSchoolId())
                        .campusId(order.getCampusId())
                        .userId(order.getUserId())
                        .runnerId(order.getRunnerId())
                        .orderId(order.getId())
                        .orderNo(order.getOrderNo())
                        .categoryId(category.getId())
                        .pickupLocationId(pickupLocation.getId())
                        .deliveryLocationId(deliveryLocation.getId())
                        .pickupAddressDetail(
                                order.getPickupAddressDetail()
                        )
                        .deliveryAddressDetail(
                                order.getDeliveryAddressDetail()
                        )
                        .itemWeightKg(null)
                        .orderStatus(order.getOrderStatus())
                        .triggerType(triggerType)
                        .pickupLongitude(
                                pickupLocation.getLongitude()
                        )
                        .pickupLatitude(
                                pickupLocation.getLatitude()
                        )
                        .deliveryLongitude(
                                deliveryLocation.getLongitude()
                        )
                        .deliveryLatitude(
                                deliveryLocation.getLatitude()
                        )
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
                        .plannedStartTime(
                                LocalDateTime.now()
                        )
                        .build();

        EtaCalculateResult calculateResult =
                etaRuleEngine.calculate(
                        config,
                        context
                );

        EtaPrediction prediction =
                buildPrediction(
                        EtaNoGenerator.predictionNo(),
                        null,
                        context,
                        calculateResult,
                        order
                );

        prediction.setCreateUser(operatorId);
        prediction.setUpdateUser(operatorId);

        insertPrediction(prediction);

        return toEtaEstimateVO(prediction);
    }

    /**
     * 构造 ETA 预测实体。
     */
    private EtaPrediction buildPrediction(
            String predictionNo,
            String requestId,
            EtaContext context,
            EtaCalculateResult calculateResult,
            CampusOrder order) {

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

        prediction.setItemWeightKg(
                normalizeWeight(
                        context.getItemWeightKg()
                )
        );

        prediction.setPlannedStartTime(
                context.effectiveStartTime()
        );

        prediction.setOrderStatus(
                context.getOrderStatus()
        );

        prediction.setTriggerType(
                context.getTriggerType()
        );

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

        /*
         * 如果订单已经完成，后续可以在 MQ 消费者或订单完成逻辑里
         * 回填 actualDeliveryAt 和 absoluteErrorMinutes。
         *
         * 这里 App 查询接口不主动回填。
         */
        if (order != null) {
            prediction.setActualDeliveryAt(null);
            prediction.setAbsoluteErrorMinutes(null);
        }

        prediction.setModelMode(
                calculateResult.getModelMode()
        );

        prediction.setModelVersion(
                calculateResult.getModelVersion()
        );

        prediction.setFactorsJson(
                toJson(
                        calculateResult.getFactors()
                )
        );

        prediction.setInputSnapshotJson(
                buildInputSnapshotJson(context)
        );

        prediction.setVersion(0);
        prediction.setDeleted(NOT_DELETED);

        return prediction;
    }

    /**
     * 插入 ETA 预测记录。
     *
     * 数据库有 prediction_no 唯一索引，
     * 极小概率编号冲突时重新生成可作为后续优化。
     */
    private void insertPrediction(
            EtaPrediction prediction) {

        try {
            int rows =
                    etaPredictionMapper.insert(prediction);

            if (rows != 1
                    || prediction.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.ETA_CALCULATION_FAILED,
                        "ETA预测记录保存失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_CALCULATION_FAILED,
                    "ETA预测记录重复，请重试"
            );
        }
    }

    /**
     * 查询 ETA 配置，优先读 Redis。
     *
     * Redis 用法：
     * key = ETA:CONFIG:{schoolId}:{campusId}
     */
    private EtaConfig getEtaConfigWithCache(
            Long schoolId,
            Long campusId) {

        Long actualSchoolId =
                defaultIfNull(
                        schoolId,
                        defaultSchoolId
                );

        Long actualCampusId =
                defaultIfNull(
                        campusId,
                        defaultCampusId
                );

        EtaConfig cached =
                etaCacheService.getConfig(
                        actualSchoolId,
                        actualCampusId
                );

        if (cached != null) {
            return cached;
        }

        EtaConfig config =
                etaConfigMapper.selectByCampus(
                        actualSchoolId,
                        actualCampusId
                );

        if (config == null
                || isDeleted(config.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_NOT_FOUND
            );
        }

        etaCacheService.putConfig(config);

        return config;
    }

    /**
     * 获取订单。
     */
    private CampusOrder getOrderOrThrow(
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

    /**
     * 校验当前用户是否可以查看订单 ETA。
     *
     * 规则：
     * 1. 下单用户可以看。
     * 2. 接单跑腿员可以看。
     */
    private void checkOrderEtaVisible(
            CampusOrder order,
            Long currentUserId) {

        boolean isOrderUser =
                Objects.equals(
                        order.getUserId(),
                        currentUserId
                );

        boolean isRunner =
                Objects.equals(
                        order.getRunnerId(),
                        currentUserId
                );

        if (!isOrderUser && !isRunner) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_ORDER_FORBIDDEN,
                    "无权查看该订单ETA"
            );
        }
    }

    /**
     * 查询启用分类。
     */
    private Category getEnabledCategory(
            Long categoryId,
            Long schoolId,
            Long campusId) {

        if (categoryId == null || categoryId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类ID不能为空"
            );
        }

        Category category =
                categoryMapper.selectById(categoryId);

        if (category == null
                || isDeleted(category.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类不存在"
            );
        }

        if (!STATUS_ENABLED.equals(
                category.getCategoryStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类已禁用"
            );
        }

        if (!Objects.equals(
                category.getSchoolId(),
                defaultIfNull(schoolId, defaultSchoolId))
                || !Objects.equals(
                category.getCampusId(),
                defaultIfNull(campusId, defaultCampusId))) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类不属于当前校区"
            );
        }

        return category;
    }

    /**
     * 查询启用地点。
     */
    private CampusLocationDict getEnabledLocation(
            Long locationId,
            Long schoolId,
            Long campusId,
            String notFoundMessage) {

        if (locationId == null || locationId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    notFoundMessage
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
                    notFoundMessage
            );
        }

        if (!STATUS_ENABLED.equals(
                location.getLocationStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    notFoundMessage
            );
        }

        if (!Objects.equals(
                location.getSchoolId(),
                defaultIfNull(schoolId, defaultSchoolId))
                || !Objects.equals(
                location.getCampusId(),
                defaultIfNull(campusId, defaultCampusId))) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "地点不属于当前校区"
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

    /**
     * 查询正常 App 用户。
     */
    private SysUser getEnabledAppUser(
            Long userId) {

        SysUser user =
                sysUserMapper.selectById(userId);

        if (user == null
                || isDeleted(user.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.USER_NOT_FOUND,
                    "用户不存在"
            );
        }

        if (!NORMAL_USER_STATUS.equals(
                user.getUserStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.USER_DISABLED,
                    "用户状态异常"
            );
        }

        return user;
    }

    /**
     * 标准化下单前 ETA 请求。
     */
    private void normalizeEstimateDTO(
            EtaEstimateDTO estimateDTO) {

        if (estimateDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA估算请求不能为空"
            );
        }

        estimateDTO.setRequestId(
                trimToNull(
                        estimateDTO.getRequestId()
                )
        );

        estimateDTO.setPickupAddressDetail(
                trimToNull(
                        estimateDTO.getPickupAddressDetail()
                )
        );

        estimateDTO.setDeliveryAddressDetail(
                trimToNull(
                        estimateDTO.getDeliveryAddressDetail()
                )
        );

        estimateDTO.setWeightKg(
                normalizeWeight(
                        estimateDTO.getWeightKg()
                )
        );
    }

    /**
     * 校验下单前 ETA 请求。
     */
    private void validateEstimateDTO(
            EtaEstimateDTO estimateDTO) {

        validateRequestId(
                estimateDTO.getRequestId()
        );

        if (estimateDTO.getCategoryId() == null
                || estimateDTO.getCategoryId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类ID不能为空"
            );
        }

        if (estimateDTO.getPickupLocationId() == null
                || estimateDTO.getPickupLocationId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取件地点ID不能为空"
            );
        }

        if (estimateDTO.getDeliveryLocationId() == null
                || estimateDTO.getDeliveryLocationId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "送达地点ID不能为空"
            );
        }

        if (estimateDTO.getWeightKg() != null
                && estimateDTO.getWeightKg()
                .compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "重量不能小于0"
            );
        }
    }

    /**
     * 标准化 ETA 历史查询参数。
     */
    private void normalizeHistoryQuery(
            EtaHistoryQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA历史查询参数不能为空"
            );
        }

        if (queryDTO.getLimit() == null
                || queryDTO.getLimit() < 1) {
            queryDTO.setLimit(20L);
        }

        if (queryDTO.getLimit() > 100) {
            queryDTO.setLimit(100L);
        }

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

    /**
     * 构造下单前估算 requestHash 参数。
     */
    private Map<String, Object> buildEstimateRequestParams(
            Long userId,
            EtaEstimateDTO estimateDTO) {

        Map<String, Object> params =
                new TreeMap<>();

        params.put("operation", "ETA_PRE_ORDER_ESTIMATE");
        params.put("userId", userId);
        params.put("requestId", estimateDTO.getRequestId());
        params.put("categoryId", estimateDTO.getCategoryId());
        params.put("pickupLocationId", estimateDTO.getPickupLocationId());
        params.put("deliveryLocationId", estimateDTO.getDeliveryLocationId());
        params.put("pickupAddressDetail", estimateDTO.getPickupAddressDetail());
        params.put("deliveryAddressDetail", estimateDTO.getDeliveryAddressDetail());
        params.put("weightKg", estimateDTO.getWeightKg());
        params.put("expectDeliveryTime", estimateDTO.getExpectDeliveryTime());

        return params;
    }
    private String buildPreEstimateCacheHash(
            EtaEstimateDTO estimateDTO,
            EtaConfig config) {

        Map<String, Object> params =
                new TreeMap<>();

        /*
         * 注意：
         * 这里不要放 requestId。
         *
         * requestId 是幂等用的，
         * 不是 Redis 缓存命中用的。
         */
        params.put(
                "categoryId",
                estimateDTO.getCategoryId()
        );

        params.put(
                "pickupLocationId",
                estimateDTO.getPickupLocationId()
        );

        params.put(
                "deliveryLocationId",
                estimateDTO.getDeliveryLocationId()
        );

        params.put(
                "pickupAddressDetail",
                trimToNull(
                        estimateDTO.getPickupAddressDetail()
                )
        );

        params.put(
                "deliveryAddressDetail",
                trimToNull(
                        estimateDTO.getDeliveryAddressDetail()
                )
        );

        params.put(
                "weightKg",
                normalizeWeight(
                        estimateDTO.getWeightKg()
                )
        );

        params.put(
                "expectDeliveryTime",
                estimateDTO.getExpectDeliveryTime()
        );

        /*
         * 企业级关键点：
         * 把 ETA 配置版本放进缓存 hash。
         *
         * 后台管理员修改 ETA 配置后，
         * eta_config.version 会变化。
         *
         * 这样旧缓存不会被命中，
         * 会自动按新配置重新计算。
         */
        params.put(
                "etaConfigVersion",
                config.getVersion()
        );

        params.put(
                "modelMode",
                config.getModelMode()
        );

        params.put(
                "activeModelVersion",
                config.getActiveModelVersion()
        );

        return buildRequestHash(params);
    }

    /**
     * DTO/Context 快照 JSON。
     */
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
        snapshot.put("pickupAddressDetail", context.getPickupAddressDetail());
        snapshot.put("deliveryAddressDetail", context.getDeliveryAddressDetail());
        snapshot.put("itemWeightKg", context.getItemWeightKg());
        snapshot.put("orderStatus", context.getOrderStatus());
        snapshot.put("triggerType", context.getTriggerType());
        snapshot.put("plannedStartTime", context.effectiveStartTime());
        snapshot.put("hasRunnerLocation", context.getRunnerLongitude() != null
                && context.getRunnerLatitude() != null);
        snapshot.put("runnerLocationReportTime", context.getRunnerLocationReportTime());

        return toJson(snapshot);
    }

    /**
     * 转 VO。
     */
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

    /**
     * 根据置信区间粗略返回可信度。
     */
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

    /**
     * 获取当前 App 登录用户 ID。
     */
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

    /**
     * 校验 requestId。
     */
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

    /**
     * 请求摘要。
     *
     * 和你前面订单、实时位置模块保持同一种思路：
     * TreeMap 排序 + JSON + SHA-256。
     */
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

    /**
     * 对象转 JSON 字符串。
     */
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

    private String trimToNull(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private BigDecimal normalizeWeight(
            BigDecimal value) {

        if (value == null) {
            return null;
        }

        return value.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    private Long defaultIfNull(
            Long value,
            Long defaultValue) {

        return value == null
                ? defaultValue
                : value;
    }
}