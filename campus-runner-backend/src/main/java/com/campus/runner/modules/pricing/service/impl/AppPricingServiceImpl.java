package com.campus.runner.modules.pricing.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.category.entity.Category;
import com.campus.runner.modules.category.mapper.CategoryMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.pricing.config.PricingProperties;
import com.campus.runner.modules.pricing.dto.PriceQuoteCreateDTO;
import com.campus.runner.modules.pricing.dto.PriceQuoteRefreshDTO;
import com.campus.runner.modules.pricing.engine.*;
import com.campus.runner.modules.pricing.entity.PriceQuote;
import com.campus.runner.modules.pricing.entity.PriceQuoteComponent;
import com.campus.runner.modules.pricing.entity.PricingRule;
import com.campus.runner.modules.pricing.enums.PriceComponentTypeEnum;
import com.campus.runner.modules.pricing.enums.PriceQuoteStatusEnum;
import com.campus.runner.modules.pricing.enums.PricingRuleStatusEnum;
import com.campus.runner.modules.pricing.mapper.PriceQuoteComponentMapper;
import com.campus.runner.modules.pricing.mapper.PriceQuoteMapper;
import com.campus.runner.modules.pricing.mapper.PricingRuleMapper;
import com.campus.runner.modules.pricing.service.AppPricingService;
import com.campus.runner.modules.pricing.support.PricingNoGenerator;
import com.campus.runner.modules.pricing.vo.PriceQuoteComponentVO;
import com.campus.runner.modules.pricing.vo.PriceQuoteVO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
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
 * App 端智能定价服务实现。
 *
 * 当前实现小程序端 3 个接口：
 * 1. 创建订单价格报价
 * 2. 查询价格报价
 * 3. 刷新价格报价
 *
 * 企业级重点：
 * 1. 用户不能自己决定订单金额。
 * 2. 后端根据 pricing_rule 计算价格。
 * 3. 报价结果写入 price_quote。
 * 4. 报价明细写入 price_quote_component。
 * 5. 创建报价和刷新报价都使用 idempotent_record 做幂等。
 * 6. 查询报价必须校验报价属于当前用户。
 */
@Service
@RequiredArgsConstructor
public class AppPricingServiceImpl implements AppPricingService {

    private static final int STATUS_ENABLED = 1;

    private static final String PRICE_QUOTE_CREATE_KEY_PREFIX =
            "APP_PRICING:QUOTE_CREATE:";

    private static final String PRICE_QUOTE_REFRESH_KEY_PREFIX =
            "APP_PRICING:QUOTE_REFRESH:";

    private static final String PRICE_QUOTE_CREATE_OPERATION =
            "APP_PRICE_QUOTE_CREATE";

    private static final String PRICE_QUOTE_REFRESH_OPERATION =
            "APP_PRICE_QUOTE_REFRESH";

    private final PriceQuoteMapper priceQuoteMapper;
    private final PriceQuoteComponentMapper priceQuoteComponentMapper;
    private final PricingRuleMapper pricingRuleMapper;

    private final CategoryMapper categoryMapper;
    private final CampusLocationDictMapper campusLocationDictMapper;
    private final SysUserMapper sysUserMapper;

    private final PricingProperties pricingProperties;
    private final DistanceCalculator distanceCalculator;
    private final PricingEngine pricingEngine;

    private final IdempotentService idempotentService;
    private final ObjectMapper objectMapper;

    // =========================================================
    // P06-08 创建订单价格报价
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PriceQuoteVO createPriceQuote(
            PriceQuoteCreateDTO createDTO) {

        Long userId =
                getCurrentAppUserId();

        SysUser user =
                getEnabledAppUser(userId);

        normalizeCreateDTO(createDTO);
        validateCreateDTO(createDTO);

        String idempotentKey =
                PRICE_QUOTE_CREATE_KEY_PREFIX
                        + userId
                        + ":"
                        + createDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildCreateRequestParams(
                                PRICE_QUOTE_CREATE_OPERATION,
                                userId,
                                createDTO
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .PRICE_QUOTE_CREATE
                        .getCode(),
                null,
                null,
                requestHash,
                null,
                userId,
                PriceQuoteVO.class,
                () -> doCreatePriceQuote(
                        createDTO,
                        user,
                        userId
                )
        );
    }

    private PriceQuoteVO doCreatePriceQuote(
            PriceQuoteCreateDTO createDTO,
            SysUser user,
            Long userId) {

        QuoteCalculation calculation =
                calculateQuote(
                        user,
                        createDTO.getCategoryId(),
                        createDTO.getPickupLocationId(),
                        createDTO.getDeliveryLocationId(),
                        createDTO.getWeightKg(),
                        createDTO.getExpectDeliveryTime()
                );

        PriceQuote quote =
                savePriceQuote(
                        user,
                        userId,
                        createDTO.getRequestId(),
                        createDTO.getOrderDraftId(),
                        calculation,
                        PriceQuoteStatusEnum.VALID.getCode()
                );

        saveQuoteComponents(
                quote,
                calculation.result(),
                userId
        );

        return toPriceQuoteVO(
                quote,
                listQuoteComponents(
                        quote.getId()
                )
        );
    }

    // =========================================================
    // P06-09 查询价格报价
    // =========================================================

    @Override
    public PriceQuoteVO getPriceQuote(
            Long quoteId) {

        Long userId =
                getCurrentAppUserId();

        getEnabledAppUser(userId);

        PriceQuote quote =
                getRequiredPriceQuote(quoteId);

        checkQuoteOwner(
                quote,
                userId
        );

        /*
         * 如果报价已经过期，但状态仍然是 VALID，
         * 查询时直接返回 expired=true。
         *
         * 第一版不强制在查询接口里更新数据库状态，
         * 避免一个只读接口变成写接口。
         */
        return toPriceQuoteVO(
                quote,
                listQuoteComponents(
                        quote.getId()
                )
        );
    }

    // =========================================================
    // P06-10 刷新价格报价
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PriceQuoteVO refreshPriceQuote(
            Long quoteId,
            PriceQuoteRefreshDTO refreshDTO) {

        Long userId =
                getCurrentAppUserId();

        SysUser user =
                getEnabledAppUser(userId);

        normalizeRefreshDTO(refreshDTO);
        validateRequestId(
                refreshDTO.getRequestId()
        );

        PriceQuote oldQuote =
                getRequiredPriceQuote(quoteId);

        checkQuoteOwner(
                oldQuote,
                userId
        );

        if (PriceQuoteStatusEnum.USED
                .getCode()
                .equals(oldQuote.getStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_STATUS_NOT_ALLOWED,
                    "已使用的报价不能刷新"
            );
        }

        if (PriceQuoteStatusEnum.CANCELLED
                .getCode()
                .equals(oldQuote.getStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_STATUS_NOT_ALLOWED,
                    "已取消的报价不能刷新"
            );
        }

        String idempotentKey =
                PRICE_QUOTE_REFRESH_KEY_PREFIX
                        + userId
                        + ":"
                        + quoteId
                        + ":"
                        + refreshDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                PRICE_QUOTE_REFRESH_OPERATION,
                                "userId",
                                userId,
                                "oldQuoteId",
                                quoteId,
                                "requestId",
                                refreshDTO.getRequestId()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .PRICE_QUOTE_REFRESH
                        .getCode(),
                oldQuote.getId(),
                oldQuote.getQuoteNo(),
                requestHash,
                null,
                userId,
                PriceQuoteVO.class,
                () -> doRefreshPriceQuote(
                        oldQuote,
                        user,
                        userId,
                        refreshDTO.getRequestId()
                )
        );
    }

    private PriceQuoteVO doRefreshPriceQuote(
            PriceQuote oldQuote,
            SysUser user,
            Long userId,
            String requestId) {

        /*
         * 刷新报价不是修改原报价金额，而是重新生成一条新报价。
         *
         * 为什么：
         * 1. 原报价可能已经展示给用户，不能随便覆盖。
         * 2. 新旧报价都保留，方便排查“为什么价格变了”。
         * 3. 创建订单时只使用用户最终选择的那条 quoteId。
         */
        QuoteCalculation calculation =
                calculateQuote(
                        user,
                        oldQuote.getCategoryId(),
                        oldQuote.getPickupLocationId(),
                        oldQuote.getDeliveryLocationId(),
                        oldQuote.getWeightKg(),
                        null
                );

        PriceQuote newQuote =
                savePriceQuote(
                        user,
                        userId,
                        requestId,
                        oldQuote.getOrderDraftId(),
                        calculation,
                        PriceQuoteStatusEnum.VALID.getCode()
                );

        saveQuoteComponents(
                newQuote,
                calculation.result(),
                userId
        );

        return toPriceQuoteVO(
                newQuote,
                listQuoteComponents(
                        newQuote.getId()
                )
        );
    }

    // =========================================================
    // 核心计价流程
    // =========================================================

    private QuoteCalculation calculateQuote(
            SysUser user,
            Long categoryId,
            Long pickupLocationId,
            Long deliveryLocationId,
            BigDecimal weightKg,
            LocalDateTime expectDeliveryTime) {

        Long schoolId =
                defaultIfNull(
                        user.getSchoolId(),
                        1L
                );

        Long campusId =
                defaultIfNull(
                        user.getCampusId(),
                        1L
                );

        Category category =
                getEnabledCategory(
                        categoryId,
                        schoolId,
                        campusId
                );

        CampusLocationDict pickupLocation = null;

        if (pickupLocationId != null) {
            pickupLocation =
                    getEnabledLocation(
                            pickupLocationId,
                            schoolId,
                            campusId,
                            "取件地点不存在或已禁用"
                    );
        }

        CampusLocationDict deliveryLocation =
                getEnabledLocation(
                        deliveryLocationId,
                        schoolId,
                        campusId,
                        "送达地点不存在或已禁用"
                );

        Integer distanceMeters =
                distanceCalculator.calculateDistanceMeters(
                        pickupLocation,
                        deliveryLocation
                );

        BigDecimal finalWeightKg =
                normalizeWeight(
                        defaultIfNull(
                                weightKg,
                                pricingProperties.getDefaultWeightKg()
                        )
                );

        PricingContext context =
                PricingContext.builder()
                        .userId(user.getId())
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
                        .weightKg(finalWeightKg)
                        .expectDeliveryTime(expectDeliveryTime)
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

        return new QuoteCalculation(
                category,
                pickupLocation,
                deliveryLocation,
                context,
                result
        );
    }

    private PriceQuote savePriceQuote(
            SysUser user,
            Long operatorId,
            String requestId,
            Long orderDraftId,
            QuoteCalculation calculation,
            Integer status) {

        LocalDateTime now =
                LocalDateTime.now();

        PriceQuote quote =
                new PriceQuote();

        quote.setSchoolId(
                calculation.category()
                        .getSchoolId()
        );

        quote.setCampusId(
                calculation.category()
                        .getCampusId()
        );

        quote.setQuoteNo(
                PricingNoGenerator.quoteNo()
        );

        quote.setRequestId(
                requestId
        );

        quote.setUserId(
                user.getId()
        );

        quote.setOrderDraftId(orderDraftId);

        quote.setCategoryId(
                calculation.category()
                        .getId()
        );

        quote.setPickupLocationId(
                calculation.pickupLocation() == null
                        ? null
                        : calculation.pickupLocation()
                        .getId()
        );

        quote.setDeliveryLocationId(
                calculation.deliveryLocation()
                        .getId()
        );

        quote.setDistanceMeters(
                calculation.result()
                        .getDistanceMeters()
        );

        quote.setWeightKg(
                calculation.result()
                        .getWeightKg()
        );

        quote.setBaseAmount(
                normalizeMoney(
                        calculation.result()
                                .getBaseAmount()
                )
        );

        quote.setTotalAmount(
                normalizeMoney(
                        calculation.result()
                                .getTotalAmount()
                )
        );

        quote.setCurrency(
                pricingProperties.getCurrency()
        );

        quote.setStatus(status);

        quote.setRuleVersion(
                calculation.result()
                        .getRuleVersion()
        );

        quote.setInputSnapshotJson(
                buildInputSnapshotJson(
                        calculation.context()
                )
        );

        quote.setRuleSnapshotJson(
                buildRuleSnapshotJson(
                        calculation.result()
                )
        );

        quote.setExpiresAt(
                now.plusMinutes(
                        defaultIfNull(
                                pricingProperties.getQuoteExpireMinutes(),
                                10L
                        )
                )
        );

        quote.setUsedOrderId(null);
        quote.setVersion(0);

        quote.setCreateTime(now);
        quote.setUpdateTime(now);
        quote.setCreateUser(operatorId);
        quote.setUpdateUser(operatorId);
        quote.setDeleted(0L);

        try {
            int rows =
                    priceQuoteMapper.insert(quote);

            if (rows != 1
                    || quote.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "价格报价保存失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "该报价请求已提交，请勿重复提交"
            );
        }

        return quote;
    }

    private void saveQuoteComponents(
            PriceQuote quote,
            PricingCalculateResult result,
            Long operatorId) {

        if (result.getComponents() == null
                || result.getComponents().isEmpty()) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_COMPONENT_SAVE_FAILED,
                    "报价明细不能为空"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        for (PricingComponentResult item
                : result.getComponents()) {

            PriceQuoteComponent component =
                    new PriceQuoteComponent();

            component.setQuoteId(
                    quote.getId()
            );

            component.setComponentType(
                    item.getComponentType()
            );

            component.setRuleId(
                    item.getRuleId()
            );

            component.setRuleCode(
                    item.getRuleCode()
            );

            component.setAmount(
                    normalizeMoney(
                            item.getAmount()
                    )
            );

            component.setDescription(
                    item.getDescription()
            );

            component.setSortNo(
                    item.getSortNo()
            );

            component.setCreateTime(now);
            component.setUpdateTime(now);
            component.setCreateUser(operatorId);
            component.setUpdateUser(operatorId);
            component.setDeleted(0L);

            int rows =
                    priceQuoteComponentMapper.insert(
                            component
                    );

            if (rows != 1
                    || component.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.PRICE_QUOTE_COMPONENT_SAVE_FAILED
                );
            }
        }
    }

    // =========================================================
    // 查询与校验
    // =========================================================

    private PriceQuote getRequiredPriceQuote(
            Long quoteId) {

        if (quoteId == null || quoteId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "报价ID不合法"
            );
        }

        PriceQuote quote =
                priceQuoteMapper.selectById(quoteId);

        if (quote == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_NOT_FOUND
            );
        }

        return quote;
    }

    private List<PriceQuoteComponent> listQuoteComponents(
            Long quoteId) {

        LambdaQueryWrapper<PriceQuoteComponent> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                PriceQuoteComponent::getQuoteId,
                quoteId
        );

        wrapper.orderByAsc(
                PriceQuoteComponent::getSortNo
        );

        wrapper.orderByAsc(
                PriceQuoteComponent::getId
        );

        return priceQuoteComponentMapper.selectList(
                wrapper
        );
    }

    private void checkQuoteOwner(
            PriceQuote quote,
            Long userId) {

        if (!quote.getUserId().equals(userId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_FORBIDDEN
            );
        }
    }

    private SysUser getEnabledAppUser(
            Long userId) {

        SysUser user =
                sysUserMapper.selectById(userId);

        if (user == null) {
            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_NOT_FOUND
            );
        }

        if (!UserStatusEnum.ENABLED
                .getCode()
                .equals(user.getUserStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_DISABLED
            );
        }

        return user;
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
                campusLocationDictMapper.selectOne(
                        wrapper
                );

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

        return pricingRuleMapper.selectList(
                wrapper
        );
    }

    // =========================================================
    // 参数处理
    // =========================================================

    private void normalizeCreateDTO(
            PriceQuoteCreateDTO createDTO) {

        if (createDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        createDTO.setRequestId(
                trimToNull(
                        createDTO.getRequestId()
                )
        );

        if (createDTO.getWeightKg() != null) {
            createDTO.setWeightKg(
                    normalizeWeight(
                            createDTO.getWeightKg()
                    )
            );
        }
    }

    private void normalizeRefreshDTO(
            PriceQuoteRefreshDTO refreshDTO) {

        if (refreshDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        refreshDTO.setRequestId(
                trimToNull(
                        refreshDTO.getRequestId()
                )
        );
    }

    private void validateCreateDTO(
            PriceQuoteCreateDTO createDTO) {

        validateRequestId(
                createDTO.getRequestId()
        );

        if (createDTO.getCategoryId() == null
                || createDTO.getCategoryId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类ID不合法"
            );
        }

        if (createDTO.getDeliveryLocationId() == null
                || createDTO.getDeliveryLocationId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "送达地点ID不合法"
            );
        }

        if (createDTO.getPickupLocationId() != null
                && createDTO.getPickupLocationId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取件地点ID不合法"
            );
        }

        if (createDTO.getWeightKg() != null
                && createDTO.getWeightKg()
                .compareTo(BigDecimal.ZERO) < 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "重量不能小于0"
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
                    "requestId长度不能超过64"
            );
        }
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private PriceQuoteVO toPriceQuoteVO(
            PriceQuote quote,
            List<PriceQuoteComponent> components) {

        PriceQuoteVO vo =
                new PriceQuoteVO();

        vo.setId(
                quote.getId()
        );

        vo.setQuoteId(
                quote.getId()
        );

        vo.setQuoteNo(
                quote.getQuoteNo()
        );

        vo.setUserId(
                quote.getUserId()
        );

        vo.setCategoryId(
                quote.getCategoryId()
        );

        vo.setPickupLocationId(
                quote.getPickupLocationId()
        );

        vo.setDeliveryLocationId(
                quote.getDeliveryLocationId()
        );

        vo.setDistanceMeters(
                quote.getDistanceMeters()
        );

        vo.setWeightKg(
                quote.getWeightKg()
        );

        vo.setBaseAmount(
                quote.getBaseAmount()
        );

        BigDecimal discountAmount = components.stream()
                .map(PriceQuoteComponent::getAmount)
                .filter(Objects::nonNull)
                .filter(amount -> amount.compareTo(BigDecimal.ZERO) < 0)
                .map(BigDecimal::abs)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        vo.setDiscountAmount(
                discountAmount
        );

        vo.setOriginalAmount(
                quote.getTotalAmount().add(discountAmount).setScale(2, RoundingMode.HALF_UP)
        );

        vo.setTotalAmount(
                quote.getTotalAmount()
        );

        vo.setPayableAmount(
                quote.getTotalAmount()
        );

        vo.setCurrency(
                quote.getCurrency()
        );

        Integer displayStatus =
                calculateDisplayStatus(
                        quote
                );

        vo.setStatus(
                displayStatus
        );

        vo.setStatusName(
                PriceQuoteStatusEnum.getDescByCode(
                        displayStatus
                )
        );

        vo.setRuleVersion(
                quote.getRuleVersion()
        );

        vo.setPricingVersion(
                quote.getRuleVersion()
        );

        vo.setExpiresAt(
                quote.getExpiresAt()
        );

        vo.setExpired(
                isExpired(quote)
        );

        vo.setUsedOrderId(
                quote.getUsedOrderId()
        );

        vo.setCreateTime(
                quote.getCreateTime()
        );

        vo.setGeneratedAt(
                quote.getCreateTime()
        );

        vo.setComponents(
                components.stream()
                        .map(this::toComponentVO)
                        .toList()
        );

        return vo;
    }

    private PriceQuoteComponentVO toComponentVO(
            PriceQuoteComponent component) {

        PriceQuoteComponentVO vo =
                new PriceQuoteComponentVO();

        vo.setId(
                component.getId()
        );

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

    private Integer calculateDisplayStatus(
            PriceQuote quote) {

        if (PriceQuoteStatusEnum.VALID
                .getCode()
                .equals(quote.getStatus())
                && isExpired(quote)) {

            return PriceQuoteStatusEnum.EXPIRED
                    .getCode();
        }

        return quote.getStatus();
    }

    private boolean isExpired(
            PriceQuote quote) {

        return quote.getExpiresAt() != null
                && quote.getExpiresAt()
                .isBefore(
                        LocalDateTime.now()
                );
    }

    // =========================================================
    // JSON 快照
    // =========================================================

    private String buildInputSnapshotJson(
            PricingContext context) {

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put(
                "userId",
                context.getUserId()
        );

        snapshot.put(
                "schoolId",
                context.getSchoolId()
        );

        snapshot.put(
                "campusId",
                context.getCampusId()
        );

        snapshot.put(
                "categoryId",
                context.getCategoryId()
        );

        snapshot.put(
                "pickupLocationId",
                context.getPickupLocationId()
        );

        snapshot.put(
                "deliveryLocationId",
                context.getDeliveryLocationId()
        );

        snapshot.put(
                "distanceMeters",
                context.getDistanceMeters()
        );

        snapshot.put(
                "weightKg",
                context.getWeightKg()
        );

        snapshot.put(
                "hour",
                context.getHour()
        );

        snapshot.put(
                "weekday",
                context.getWeekday()
        );

        return writeJson(snapshot);
    }

    private String buildRuleSnapshotJson(
            PricingCalculateResult result) {

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put(
                "ruleVersion",
                result.getRuleVersion()
        );

        snapshot.put(
                "baseAmount",
                result.getBaseAmount()
        );

        snapshot.put(
                "totalAmount",
                result.getTotalAmount()
        );

        snapshot.put(
                "currency",
                result.getCurrency()
        );

        snapshot.put(
                "components",
                result.getComponents()
        );

        return writeJson(snapshot);
    }

    private String writeJson(
            Object value) {

        try {
            return objectMapper.writeValueAsString(
                    value
            );
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "JSON快照序列化失败"
            );
        }
    }

    // =========================================================
    // 幂等 Hash
    // =========================================================

    private Map<String, Object> buildCreateRequestParams(
            String operationType,
            Long userId,
            PriceQuoteCreateDTO createDTO) {

        Map<String, Object> params =
                new TreeMap<>();

        params.put("operationType", operationType);
        params.put("userId", userId);
        params.put("requestId", createDTO.getRequestId());
        params.put("orderDraftId", createDTO.getOrderDraftId());
        params.put("categoryId", createDTO.getCategoryId());
        params.put("pickupLocationId", createDTO.getPickupLocationId());
        params.put("deliveryLocationId", createDTO.getDeliveryLocationId());
        params.put("weightKg", createDTO.getWeightKg());
        params.put("expectDeliveryTime", createDTO.getExpectDeliveryTime());

        return params;
    }

    private String buildRequestHash(
            Map<String, Object> params) {

        try {
            String json =
                    objectMapper.writeValueAsString(
                            params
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

    private Long getCurrentAppUserId() {
        return StpKit.APP.getLoginIdAsLong();
    }

    private String trimToNull(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private BigDecimal normalizeMoney(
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

    /**
     * 一次报价计算过程中产生的中间对象。
     *
     * Java record 适合这种只读数据载体。
     */
    private record QuoteCalculation(
            Category category,
            CampusLocationDict pickupLocation,
            CampusLocationDict deliveryLocation,
            PricingContext context,
            PricingCalculateResult result
    ) {
    }
}
