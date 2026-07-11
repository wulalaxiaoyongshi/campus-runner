package com.campus.runner.modules.pricing.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.category.entity.Category;
import com.campus.runner.modules.category.mapper.CategoryMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.pricing.config.PricingProperties;
import com.campus.runner.modules.pricing.dto.PriceSimulationDTO;
import com.campus.runner.modules.pricing.dto.PricingRulePageQueryDTO;
import com.campus.runner.modules.pricing.dto.PricingRuleSaveDTO;
import com.campus.runner.modules.pricing.dto.PricingRuleStatusDTO;
import com.campus.runner.modules.pricing.engine.DistanceCalculator;
import com.campus.runner.modules.pricing.engine.PricingCalculateResult;
import com.campus.runner.modules.pricing.engine.PricingComponentResult;
import com.campus.runner.modules.pricing.engine.PricingContext;
import com.campus.runner.modules.pricing.engine.PricingEngine;
import com.campus.runner.modules.pricing.engine.PricingRuleConditionEvaluator;
import com.campus.runner.modules.pricing.entity.PricingRule;
import com.campus.runner.modules.pricing.enums.PriceComponentTypeEnum;
import com.campus.runner.modules.pricing.enums.PricingCalculationTypeEnum;
import com.campus.runner.modules.pricing.enums.PricingRuleStatusEnum;
import com.campus.runner.modules.pricing.enums.PricingRuleTypeEnum;
import com.campus.runner.modules.pricing.mapper.PricingRuleMapper;
import com.campus.runner.modules.pricing.service.AdminPricingService;
import com.campus.runner.modules.pricing.vo.PriceQuoteComponentVO;
import com.campus.runner.modules.pricing.vo.PriceSimulationVO;
import com.campus.runner.modules.pricing.vo.PricingRuleVO;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 后台智能定价服务实现。
 *
 * 当前实现后台 7 个接口：
 * 1. 分页查询定价规则
 * 2. 新增定价规则
 * 3. 查询定价规则详情
 * 4. 修改定价规则
 * 5. 删除未生效或禁用规则
 * 6. 启用或禁用规则
 * 7. 模拟计算订单价格
 *
 * 企业级重点：
 * 1. 金额使用 BigDecimal，不能使用 double。
 * 2. 新增规则使用 requestId + idempotent_record 做幂等。
 * 3. 修改和启禁使用 version 乐观锁。
 * 4. conditionJson 只允许受控 JSON 规则树。
 * 5. 模拟计价只计算，不落 price_quote 表。
 */
@Service
@RequiredArgsConstructor
public class AdminPricingServiceImpl implements AdminPricingService {

    private static final int STATUS_ENABLED = 1;

    private static final String PRICING_RULE_CREATE_KEY_PREFIX =
            "ADMIN_PRICING:RULE_CREATE:";

    private static final String ADMIN_PRICING_RULE_CREATE_OPERATION =
            "ADMIN_PRICING_RULE_CREATE";

    private final PricingRuleMapper pricingRuleMapper;
    private final CategoryMapper categoryMapper;
    private final CampusLocationDictMapper campusLocationDictMapper;

    private final IdempotentService idempotentService;
    private final ObjectMapper objectMapper;

    private final PricingProperties pricingProperties;
    private final DistanceCalculator distanceCalculator;
    private final PricingEngine pricingEngine;
    private final PricingRuleConditionEvaluator conditionEvaluator;

    /**
     * 当前项目默认学校 ID。
     */
    @Value("${campus-runner.organization.default-school-id:1}")
    private Long defaultSchoolId;

    /**
     * 当前项目默认校区 ID。
     */
    @Value("${campus-runner.organization.default-campus-id:1}")
    private Long defaultCampusId;

    // =========================================================
    // P06-01 分页查询定价规则
    // =========================================================

    @Override
    public PageResult<PricingRuleVO> pagePricingRules(
            PricingRulePageQueryDTO queryDTO) {

        normalizePageQuery(queryDTO);

        LambdaQueryWrapper<PricingRule> wrapper =
                new LambdaQueryWrapper<>();

        if (StringUtils.hasText(queryDTO.getRuleCode())) {
            wrapper.like(
                    PricingRule::getRuleCode,
                    queryDTO.getRuleCode().trim()
            );
        }

        if (StringUtils.hasText(queryDTO.getRuleName())) {
            wrapper.like(
                    PricingRule::getRuleName,
                    queryDTO.getRuleName().trim()
            );
        }

        if (queryDTO.getRuleType() != null) {
            if (!PricingRuleTypeEnum.isValid(
                    queryDTO.getRuleType())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "规则类型不合法"
                );
            }

            wrapper.eq(
                    PricingRule::getRuleType,
                    queryDTO.getRuleType()
            );
        }

        if (queryDTO.getEnabled() != null) {
            if (!PricingRuleStatusEnum.isValid(
                    queryDTO.getEnabled())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "启用状态不合法"
                );
            }

            wrapper.eq(
                    PricingRule::getEnabled,
                    queryDTO.getEnabled()
            );
        }

        wrapper.orderByAsc(
                PricingRule::getPriority
        );

        wrapper.orderByDesc(
                PricingRule::getId
        );

        IPage<PricingRule> page =
                pricingRuleMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<PricingRuleVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toPricingRuleVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // P06-02 新增定价规则
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PricingRuleVO createPricingRule(
            PricingRuleSaveDTO saveDTO) {

        Long adminId =
                getCurrentAdminId();

        normalizeSaveDTO(saveDTO);
        validateCreateDTO(saveDTO);

        String idempotentKey =
                PRICING_RULE_CREATE_KEY_PREFIX
                        + adminId
                        + ":"
                        + saveDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRuleSaveRequestParams(
                                ADMIN_PRICING_RULE_CREATE_OPERATION,
                                adminId,
                                null,
                                saveDTO
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .PRICING_RULE_CREATE
                        .getCode(),
                null,
                saveDTO.getRuleCode(),
                requestHash,
                null,
                adminId,
                PricingRuleVO.class,
                () -> doCreatePricingRule(
                        saveDTO,
                        adminId
                )
        );
    }

    private PricingRuleVO doCreatePricingRule(
            PricingRuleSaveDTO saveDTO,
            Long adminId) {

        checkRuleCodeNotExists(
                saveDTO.getRuleCode(),
                null
        );

        LocalDateTime now =
                LocalDateTime.now();

        PricingRule rule =
                new PricingRule();

        rule.setSchoolId(
                defaultIfNull(
                        defaultSchoolId,
                        1L
                )
        );

        rule.setCampusId(
                defaultIfNull(
                        defaultCampusId,
                        1L
                )
        );

        rule.setRuleCode(
                saveDTO.getRuleCode()
        );

        rule.setRuleName(
                saveDTO.getRuleName()
        );

        rule.setRuleType(
                saveDTO.getRuleType()
        );

        rule.setPriority(
                saveDTO.getPriority()
        );

        rule.setConditionJson(
                saveDTO.getConditionJson()
        );

        rule.setCalculationType(
                saveDTO.getCalculationType()
        );

        rule.setCalculationValue(
                normalizeCalculateValue(
                        saveDTO.getCalculationValue()
                )
        );

        rule.setMinAmount(
                normalizeNullableMoney(
                        saveDTO.getMinAmount()
                )
        );

        rule.setMaxAmount(
                normalizeNullableMoney(
                        saveDTO.getMaxAmount()
                )
        );

        rule.setEnabled(
                saveDTO.getEnabled()
        );

        rule.setEffectiveStartTime(
                saveDTO.getEffectiveStartTime()
        );

        rule.setEffectiveEndTime(
                saveDTO.getEffectiveEndTime()
        );

        rule.setDescription(
                saveDTO.getDescription()
        );

        rule.setVersion(0);

        rule.setCreateTime(now);
        rule.setUpdateTime(now);
        rule.setCreateUser(adminId);
        rule.setUpdateUser(adminId);
        rule.setDeleted(0L);

        try {
            int rows =
                    pricingRuleMapper.insert(rule);

            if (rows != 1
                    || rule.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "定价规则保存失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CODE_DUPLICATED
            );
        }

        return toPricingRuleVO(rule);
    }

    // =========================================================
    // P06-03 查询定价规则详情
    // =========================================================

    @Override
    public PricingRuleVO getPricingRule(
            Long ruleId) {

        PricingRule rule =
                getRequiredPricingRule(ruleId);

        return toPricingRuleVO(rule);
    }

    // =========================================================
    // P06-04 修改定价规则
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PricingRuleVO updatePricingRule(
            Long ruleId,
            PricingRuleSaveDTO saveDTO) {

        Long adminId =
                getCurrentAdminId();

        normalizeSaveDTO(saveDTO);
        validateUpdateDTO(saveDTO);

        PricingRule existing =
                getRequiredPricingRule(ruleId);

        checkRuleCodeNotExists(
                saveDTO.getRuleCode(),
                ruleId
        );

        Integer currentVersion =
                requireVersion(
                        existing
                );

        if (!Objects.equals(
                currentVersion,
                saveDTO.getVersion())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONCURRENT_CHANGED
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<PricingRule> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                PricingRule::getId,
                ruleId
        );

        wrapper.eq(
                PricingRule::getVersion,
                saveDTO.getVersion()
        );

        wrapper.set(
                PricingRule::getRuleCode,
                saveDTO.getRuleCode()
        );

        wrapper.set(
                PricingRule::getRuleName,
                saveDTO.getRuleName()
        );

        wrapper.set(
                PricingRule::getRuleType,
                saveDTO.getRuleType()
        );

        wrapper.set(
                PricingRule::getPriority,
                saveDTO.getPriority()
        );

        wrapper.set(
                PricingRule::getConditionJson,
                saveDTO.getConditionJson()
        );

        wrapper.set(
                PricingRule::getCalculationType,
                saveDTO.getCalculationType()
        );

        wrapper.set(
                PricingRule::getCalculationValue,
                normalizeCalculateValue(
                        saveDTO.getCalculationValue()
                )
        );

        wrapper.set(
                PricingRule::getMinAmount,
                normalizeNullableMoney(
                        saveDTO.getMinAmount()
                )
        );

        wrapper.set(
                PricingRule::getMaxAmount,
                normalizeNullableMoney(
                        saveDTO.getMaxAmount()
                )
        );

        wrapper.set(
                PricingRule::getEnabled,
                saveDTO.getEnabled()
        );

        wrapper.set(
                PricingRule::getEffectiveStartTime,
                saveDTO.getEffectiveStartTime()
        );

        wrapper.set(
                PricingRule::getEffectiveEndTime,
                saveDTO.getEffectiveEndTime()
        );

        wrapper.set(
                PricingRule::getDescription,
                saveDTO.getDescription()
        );

        wrapper.set(
                PricingRule::getUpdateTime,
                now
        );

        wrapper.set(
                PricingRule::getUpdateUser,
                adminId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        try {
            int rows =
                    pricingRuleMapper.update(
                            null,
                            wrapper
                    );

            if (rows != 1) {
                throw new BusinessException(
                        ErrorCodeEnum.PRICING_RULE_CONCURRENT_CHANGED
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CODE_DUPLICATED
            );
        }

        return toPricingRuleVO(
                getRequiredPricingRule(ruleId)
        );
    }

    // =========================================================
    // P06-06 删除未生效或禁用规则
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deletePricingRule(
            Long ruleId) {

        Long adminId =
                getCurrentAdminId();

        PricingRule rule =
                getRequiredPricingRule(ruleId);

        /*
         * 企业级约束：
         * 已启用且已经生效的规则，不建议物理删除或逻辑删除。
         * 因为历史报价和价格争议排查可能需要规则。
         *
         * 第一版允许删除两类：
         * 1. 已禁用规则。
         * 2. 启用但还没到生效时间的规则。
         */
        boolean disabled =
                PricingRuleStatusEnum.DISABLED
                        .getCode()
                        .equals(rule.getEnabled());

        boolean notEffectiveYet =
                rule.getEffectiveStartTime() != null
                        && rule.getEffectiveStartTime()
                        .isAfter(
                                LocalDateTime.now()
                        );

        if (!disabled && !notEffectiveYet) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_STATUS_NOT_ALLOWED,
                    "只能删除已禁用或未生效的定价规则"
            );
        }

        LambdaUpdateWrapper<PricingRule> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                PricingRule::getId,
                ruleId
        );

        wrapper.eq(
                PricingRule::getVersion,
                rule.getVersion()
        );

        wrapper.and(
                item -> item
                        .eq(
                                PricingRule::getEnabled,
                                PricingRuleStatusEnum.DISABLED
                                        .getCode()
                        )
                        .or()
                        .gt(
                                PricingRule::getEffectiveStartTime,
                                LocalDateTime.now()
                        )
        );

        wrapper.set(
                PricingRule::getUpdateTime,
                LocalDateTime.now()
        );

        wrapper.set(
                PricingRule::getUpdateUser,
                adminId
        );

        wrapper.setSql(
                "deleted = UNIX_TIMESTAMP()"
        );

        int rows =
                pricingRuleMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONCURRENT_CHANGED
            );
        }

        return Boolean.TRUE;
    }

    // =========================================================
    // P06-05 启用或禁用规则
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PricingRuleVO updatePricingRuleStatus(
            Long ruleId,
            PricingRuleStatusDTO statusDTO) {

        Long adminId =
                getCurrentAdminId();

        if (statusDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        if (!PricingRuleStatusEnum.isValid(
                statusDTO.getEnabled())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "启用状态不合法"
            );
        }

        PricingRule rule =
                getRequiredPricingRule(ruleId);

        Integer currentVersion =
                requireVersion(rule);

        if (!Objects.equals(
                currentVersion,
                statusDTO.getVersion())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONCURRENT_CHANGED
            );
        }

        if (Objects.equals(
                rule.getEnabled(),
                statusDTO.getEnabled())) {

            return toPricingRuleVO(rule);
        }

        LambdaUpdateWrapper<PricingRule> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                PricingRule::getId,
                ruleId
        );

        wrapper.eq(
                PricingRule::getVersion,
                statusDTO.getVersion()
        );

        wrapper.set(
                PricingRule::getEnabled,
                statusDTO.getEnabled()
        );

        wrapper.set(
                PricingRule::getUpdateTime,
                LocalDateTime.now()
        );

        wrapper.set(
                PricingRule::getUpdateUser,
                adminId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                pricingRuleMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CONCURRENT_CHANGED
            );
        }

        return toPricingRuleVO(
                getRequiredPricingRule(ruleId)
        );
    }

    // =========================================================
    // P06-07 模拟计算订单价格
    // =========================================================

    @Override
    public PriceSimulationVO simulateOrderPricing(
            PriceSimulationDTO simulationDTO) {

        if (simulationDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        Long schoolId =
                defaultIfNull(
                        defaultSchoolId,
                        1L
                );

        Long campusId =
                defaultIfNull(
                        defaultCampusId,
                        1L
                );

        Category category =
                getEnabledCategory(
                        simulationDTO.getCategoryId(),
                        schoolId,
                        campusId
                );

        CampusLocationDict pickupLocation = null;

        if (simulationDTO.getPickupLocationId() != null) {
            pickupLocation =
                    getEnabledLocation(
                            simulationDTO.getPickupLocationId(),
                            schoolId,
                            campusId,
                            "取件地点不存在或已禁用"
                    );
        }

        CampusLocationDict deliveryLocation =
                getEnabledLocation(
                        simulationDTO.getDeliveryLocationId(),
                        schoolId,
                        campusId,
                        "送达地点不存在或已禁用"
                );

        Integer distanceMeters =
                distanceCalculator.calculateDistanceMeters(
                        pickupLocation,
                        deliveryLocation
                );

        BigDecimal weightKg =
                normalizeWeight(
                        defaultIfNull(
                                simulationDTO.getWeightKg(),
                                pricingProperties.getDefaultWeightKg()
                        )
                );

        PricingContext context =
                PricingContext.builder()
                        .userId(null)
                        .schoolId(category.getSchoolId())
                        .campusId(category.getCampusId())
                        .categoryId(category.getId())
                        .pickupLocationId(
                                pickupLocation == null
                                        ? null
                                        : pickupLocation.getId()
                        )
                        .deliveryLocationId(
                                deliveryLocation.getId()
                        )
                        .distanceMeters(distanceMeters)
                        .weightKg(weightKg)
                        .expectDeliveryTime(
                                simulationDTO.getExpectDeliveryTime()
                        )
                        .build();

        List<PricingRule> rules =
                listEnabledRules(
                        category.getSchoolId(),
                        category.getCampusId()
                );

        PricingCalculateResult result =
                pricingEngine.calculate(
                        rules,
                        context,
                        pricingProperties.getCurrency()
                );

        return toPriceSimulationVO(
                context,
                result
        );
    }

    // =========================================================
    // 查询与校验
    // =========================================================

    private PricingRule getRequiredPricingRule(
            Long ruleId) {

        if (ruleId == null || ruleId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "规则ID不合法"
            );
        }

        PricingRule rule =
                pricingRuleMapper.selectById(ruleId);

        if (rule == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_NOT_FOUND
            );
        }

        return rule;
    }

    private void checkRuleCodeNotExists(
            String ruleCode,
            Long excludeRuleId) {

        LambdaQueryWrapper<PricingRule> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                PricingRule::getRuleCode,
                ruleCode
        );

        if (excludeRuleId != null) {
            wrapper.ne(
                    PricingRule::getId,
                    excludeRuleId
            );
        }

        wrapper.last("LIMIT 1");

        PricingRule existing =
                pricingRuleMapper.selectOne(wrapper);

        if (existing != null) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_CODE_DUPLICATED
            );
        }
    }

    private Category getEnabledCategory(
            Long categoryId,
            Long schoolId,
            Long campusId) {

        if (categoryId == null || categoryId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类ID不合法"
            );
        }

        LambdaQueryWrapper<Category> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                Category::getId,
                categoryId
        );

        wrapper.eq(
                Category::getSchoolId,
                schoolId
        );

        wrapper.eq(
                Category::getCampusId,
                campusId
        );

        wrapper.eq(
                Category::getCategoryStatus,
                STATUS_ENABLED
        );

        wrapper.last("LIMIT 1");

        Category category =
                categoryMapper.selectOne(wrapper);

        if (category == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "分类不存在或已禁用"
            );
        }

        return category;
    }

    private CampusLocationDict getEnabledLocation(
            Long locationId,
            Long schoolId,
            Long campusId,
            String errorMessage) {

        if (locationId == null || locationId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "地点ID不合法"
            );
        }

        LambdaQueryWrapper<CampusLocationDict> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                CampusLocationDict::getId,
                locationId
        );

        wrapper.eq(
                CampusLocationDict::getSchoolId,
                schoolId
        );

        wrapper.eq(
                CampusLocationDict::getCampusId,
                campusId
        );

        wrapper.eq(
                CampusLocationDict::getLocationStatus,
                STATUS_ENABLED
        );

        wrapper.last("LIMIT 1");

        CampusLocationDict location =
                campusLocationDictMapper.selectOne(wrapper);

        if (location == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    errorMessage
            );
        }

        return location;
    }

    private List<PricingRule> listEnabledRules(
            Long schoolId,
            Long campusId) {

        LambdaQueryWrapper<PricingRule> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                PricingRule::getSchoolId,
                schoolId
        );

        wrapper.eq(
                PricingRule::getCampusId,
                campusId
        );

        wrapper.eq(
                PricingRule::getEnabled,
                PricingRuleStatusEnum.ENABLED.getCode()
        );

        wrapper.orderByAsc(
                PricingRule::getPriority
        );

        wrapper.orderByAsc(
                PricingRule::getId
        );

        return pricingRuleMapper.selectList(wrapper);
    }

    // =========================================================
    // 参数标准化与校验
    // =========================================================

    private void normalizePageQuery(
            PricingRulePageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() <= 0) {

            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() <= 0) {

            queryDTO.setPageSize(10L);
        }

        Long maxPageSize =
                defaultIfNull(
                        pricingProperties.getMaxPageSize(),
                        100L
                );

        if (queryDTO.getPageSize()
                .compareTo(maxPageSize) > 0) {

            queryDTO.setPageSize(maxPageSize);
        }

        queryDTO.setRuleCode(
                trimToNull(
                        queryDTO.getRuleCode()
                )
        );

        queryDTO.setRuleName(
                trimToNull(
                        queryDTO.getRuleName()
                )
        );
    }

    private void normalizeSaveDTO(
            PricingRuleSaveDTO saveDTO) {

        if (saveDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        saveDTO.setRequestId(
                trimToNull(
                        saveDTO.getRequestId()
                )
        );

        saveDTO.setRuleCode(
                trimToNull(
                        saveDTO.getRuleCode()
                )
        );

        saveDTO.setRuleName(
                trimToNull(
                        saveDTO.getRuleName()
                )
        );

        saveDTO.setConditionJson(
                trimToNull(
                        saveDTO.getConditionJson()
                )
        );

        saveDTO.setDescription(
                trimToNull(
                        saveDTO.getDescription()
                )
        );
    }

    private void validateCreateDTO(
            PricingRuleSaveDTO saveDTO) {

        validateRequestId(
                saveDTO.getRequestId()
        );

        validateRuleBasicFields(saveDTO);
    }

    private void validateUpdateDTO(
            PricingRuleSaveDTO saveDTO) {

        if (saveDTO.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "版本号不能为空"
            );
        }

        validateRuleBasicFields(saveDTO);
    }

    private void validateRuleBasicFields(
            PricingRuleSaveDTO saveDTO) {

        if (!StringUtils.hasText(
                saveDTO.getRuleCode())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "规则编码不能为空"
            );
        }

        if (!StringUtils.hasText(
                saveDTO.getRuleName())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "规则名称不能为空"
            );
        }

        if (!PricingRuleTypeEnum.isValid(
                saveDTO.getRuleType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_INVALID,
                    "规则类型不合法"
            );
        }

        if (!PricingCalculationTypeEnum.isValid(
                saveDTO.getCalculationType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_INVALID,
                    "计算方式不合法"
            );
        }

        if (!PricingRuleStatusEnum.isValid(
                saveDTO.getEnabled())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_INVALID,
                    "启用状态不合法"
            );
        }

        if (saveDTO.getPriority() == null
                || saveDTO.getPriority() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_INVALID,
                    "优先级必须大于0"
            );
        }

        if (saveDTO.getCalculationValue() == null
                || saveDTO.getCalculationValue()
                .compareTo(BigDecimal.ZERO) < 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_INVALID,
                    "计算值不能小于0"
            );
        }

        if (saveDTO.getMinAmount() != null
                && saveDTO.getMaxAmount() != null
                && saveDTO.getMinAmount()
                .compareTo(
                        saveDTO.getMaxAmount()
                ) > 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_INVALID,
                    "最低金额不能大于最高金额"
            );
        }

        if (saveDTO.getEffectiveStartTime() != null
                && saveDTO.getEffectiveEndTime() != null
                && saveDTO.getEffectiveStartTime()
                .isAfter(
                        saveDTO.getEffectiveEndTime()
                )) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_RULE_INVALID,
                    "生效开始时间不能晚于结束时间"
            );
        }

        validateConditionJson(saveDTO);
    }

    private void validateConditionJson(
            PricingRuleSaveDTO saveDTO) {

        if (!StringUtils.hasText(
                saveDTO.getConditionJson())) {

            return;
        }

        /*
         * 这里不是为了判断规则命不命中，
         * 而是提前校验 JSON 是否是我们允许解释的受控规则。
         */
        PricingRule tempRule =
                new PricingRule();

        tempRule.setRuleCode(
                saveDTO.getRuleCode()
        );

        tempRule.setConditionJson(
                saveDTO.getConditionJson()
        );

        PricingContext dummyContext =
                PricingContext.builder()
                        .schoolId(defaultSchoolId)
                        .campusId(defaultCampusId)
                        .categoryId(1L)
                        .pickupLocationId(1L)
                        .deliveryLocationId(1L)
                        .distanceMeters(1000)
                        .weightKg(new BigDecimal("1.00"))
                        .expectDeliveryTime(
                                LocalDateTime.now()
                        )
                        .build();

        dummyContext.fillTimeFields();

        conditionEvaluator.matches(
                tempRule,
                dummyContext
        );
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
                    "requestId长度不能超过64"
            );
        }
    }

    private Integer requireVersion(
            PricingRule rule) {

        if (rule.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "定价规则版本号不能为空"
            );
        }

        return rule.getVersion();
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private PricingRuleVO toPricingRuleVO(
            PricingRule rule) {

        if (rule == null) {
            return null;
        }

        PricingRuleVO vo =
                new PricingRuleVO();

        vo.setId(rule.getId());
        vo.setSchoolId(rule.getSchoolId());
        vo.setCampusId(rule.getCampusId());

        vo.setRuleCode(rule.getRuleCode());
        vo.setRuleName(rule.getRuleName());

        vo.setRuleType(rule.getRuleType());
        vo.setRuleTypeName(
                PricingRuleTypeEnum.getDescByCode(
                        rule.getRuleType()
                )
        );

        vo.setPriority(rule.getPriority());
        vo.setConditionJson(rule.getConditionJson());

        vo.setCalculationType(
                rule.getCalculationType()
        );

        vo.setCalculationTypeName(
                PricingCalculationTypeEnum.getDescByCode(
                        rule.getCalculationType()
                )
        );

        vo.setCalculationValue(
                rule.getCalculationValue()
        );

        vo.setMinAmount(
                rule.getMinAmount()
        );

        vo.setMaxAmount(
                rule.getMaxAmount()
        );

        vo.setEnabled(
                rule.getEnabled()
        );

        vo.setEnabledName(
                PricingRuleStatusEnum.ENABLED
                        .getCode()
                        .equals(rule.getEnabled())
                        ? "启用"
                        : "禁用"
        );

        vo.setEffectiveStartTime(
                rule.getEffectiveStartTime()
        );

        vo.setEffectiveEndTime(
                rule.getEffectiveEndTime()
        );

        vo.setDescription(
                rule.getDescription()
        );

        vo.setVersion(
                rule.getVersion()
        );

        vo.setCreateTime(
                rule.getCreateTime()
        );

        vo.setUpdateTime(
                rule.getUpdateTime()
        );

        return vo;
    }

    private PriceSimulationVO toPriceSimulationVO(
            PricingContext context,
            PricingCalculateResult result) {

        PriceSimulationVO vo =
                new PriceSimulationVO();

        vo.setCategoryId(
                context.getCategoryId()
        );

        vo.setPickupLocationId(
                context.getPickupLocationId()
        );

        vo.setDeliveryLocationId(
                context.getDeliveryLocationId()
        );

        vo.setDistanceMeters(
                result.getDistanceMeters()
        );

        vo.setWeightKg(
                result.getWeightKg()
        );

        vo.setBaseAmount(
                result.getBaseAmount()
        );

        vo.setTotalAmount(
                result.getTotalAmount()
        );

        vo.setCurrency(
                result.getCurrency()
        );

        vo.setRuleVersion(
                result.getRuleVersion()
        );

        vo.setComponents(
                result.getComponents()
                        .stream()
                        .map(this::toComponentVO)
                        .toList()
        );

        return vo;
    }

    private PriceQuoteComponentVO toComponentVO(
            PricingComponentResult component) {

        PriceQuoteComponentVO vo =
                new PriceQuoteComponentVO();

        vo.setId(null);

        vo.setComponentType(
                component.getComponentType()
        );

        vo.setComponentTypeName(
                PriceComponentTypeEnum.getDescByCode(
                        component.getComponentType()
                )
        );

        vo.setRuleId(
                component.getRuleId()
        );

        vo.setRuleCode(
                component.getRuleCode()
        );

        vo.setAmount(
                component.getAmount()
        );

        vo.setDescription(
                component.getDescription()
        );

        vo.setSortNo(
                component.getSortNo()
        );

        return vo;
    }

    // =========================================================
    // 幂等与 Hash
    // =========================================================

    private Map<String, Object> buildRuleSaveRequestParams(
            String operationType,
            Long adminId,
            Long ruleId,
            PricingRuleSaveDTO saveDTO) {

        Map<String, Object> params =
                new TreeMap<>();

        params.put("operationType", operationType);
        params.put("adminId", adminId);
        params.put("ruleId", ruleId);
        params.put("ruleCode", saveDTO.getRuleCode());
        params.put("ruleName", saveDTO.getRuleName());
        params.put("ruleType", saveDTO.getRuleType());
        params.put("priority", saveDTO.getPriority());
        params.put("conditionJson", saveDTO.getConditionJson());
        params.put("calculationType", saveDTO.getCalculationType());
        params.put("calculationValue", saveDTO.getCalculationValue());
        params.put("minAmount", saveDTO.getMinAmount());
        params.put("maxAmount", saveDTO.getMaxAmount());
        params.put("enabled", saveDTO.getEnabled());
        params.put("effectiveStartTime", saveDTO.getEffectiveStartTime());
        params.put("effectiveEndTime", saveDTO.getEffectiveEndTime());
        params.put("description", saveDTO.getDescription());

        return params;
    }

    private String buildRequestHash(
            Map<String, Object> params) {

        try {
            String json =
                    objectMapper.writeValueAsString(params);

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash =
                    digest.digest(
                            json.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            StringBuilder builder =
                    new StringBuilder();

            for (byte item : hash) {
                builder.append(
                        String.format(
                                "%02x",
                                item
                        )
                );
            }

            return builder.toString();

        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求参数序列化失败"
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    // =========================================================
    // 通用工具
    // =========================================================

    private Long getCurrentAdminId() {
        return StpKit.ADMIN.getLoginIdAsLong();
    }

    private String trimToNull(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private BigDecimal normalizeCalculateValue(
            BigDecimal value) {

        if (value == null) {
            return BigDecimal.ZERO.setScale(
                    4,
                    RoundingMode.HALF_UP
            );
        }

        return value.setScale(
                4,
                RoundingMode.HALF_UP
        );
    }

    private BigDecimal normalizeNullableMoney(
            BigDecimal value) {

        if (value == null) {
            return null;
        }

        return value.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    private BigDecimal normalizeWeight(
            BigDecimal value) {

        if (value == null) {
            return BigDecimal.ZERO.setScale(
                    2,
                    RoundingMode.HALF_UP
            );
        }

        return value.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    private <T> T defaultIfNull(
            T value,
            T defaultValue) {

        return value == null
                ? defaultValue
                : value;
    }
}