package com.campus.runner.modules.order.service.impl;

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
import com.campus.runner.modules.dispatch.service.DispatchRecommendationLifecycleService;
import com.campus.runner.modules.eta.service.EtaRecalculateEventService;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.order.dto.*;
import com.campus.runner.modules.order.entity.*;
import com.campus.runner.modules.order.enums.*;
import com.campus.runner.modules.order.mapper.*;
import com.campus.runner.modules.order.service.AppOrderService;
import com.campus.runner.modules.order.support.OrderNoGenerator;
import com.campus.runner.modules.order.vo.*;
import com.campus.runner.modules.payment.entity.PaymentRecord;
import com.campus.runner.modules.payment.entity.RefundRecord;
import com.campus.runner.modules.payment.enums.PaymentChannelEnum;
import com.campus.runner.modules.payment.enums.PaymentStatusEnum;
import com.campus.runner.modules.payment.enums.RefundChannelEnum;
import com.campus.runner.modules.payment.enums.RefundStatusEnum;
import com.campus.runner.modules.payment.mapper.PaymentRecordMapper;
import com.campus.runner.modules.payment.mapper.RefundRecordMapper;
import com.campus.runner.modules.pricing.entity.PriceQuote;
import com.campus.runner.modules.pricing.enums.PriceQuoteStatusEnum;
import com.campus.runner.modules.pricing.mapper.PriceQuoteMapper;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import com.campus.runner.modules.runner.mapper.RunnerProfileMapper;
import com.campus.runner.modules.timeout.service.OrderTimeoutTaskCreateService;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.campus.runner.modules.wallet.entity.WalletAccount;
import com.campus.runner.modules.wallet.entity.WalletFlow;
import com.campus.runner.modules.wallet.enums.WalletFlowDirectionEnum;
import com.campus.runner.modules.wallet.enums.WalletFlowStatusEnum;
import com.campus.runner.modules.wallet.enums.WalletFlowTypeEnum;
import com.campus.runner.modules.wallet.mapper.WalletAccountMapper;
import com.campus.runner.modules.wallet.mapper.WalletFlowMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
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
import java.util.*;
/**
 * App 端订单服务实现。
 *
 * 当前实现覆盖：
 * 1. 创建订单
 * 2. 我的订单分页
 * 3. 订单详情
 * 4. 模拟支付
 * 5. 用户取消订单
 * 6. 用户确认完成
 * 7. 状态日志查询
 */
@Service
@RequiredArgsConstructor
public class AppOrderServiceImpl implements AppOrderService {

    private static final int STATUS_ENABLED = 1;

    private static final BigDecimal DEFAULT_COMMISSION_RATE =
            new BigDecimal("0.2500");

    private static final String APP_CREATE_KEY_PREFIX =
            "APP_ORDER:CREATE:";

    private static final String APP_MOCK_PAY_KEY_PREFIX =
            "APP_ORDER:MOCK_PAY:";

    private static final String APP_CANCEL_KEY_PREFIX =
            "APP_ORDER:CANCEL:";

    private static final String APP_CONFIRM_KEY_PREFIX =
            "APP_ORDER:CONFIRM:";

    private static final String APP_CREATE_OPERATION =
            "APP_ORDER_CREATE";

    private static final String APP_MOCK_PAY_OPERATION =
            "APP_ORDER_MOCK_PAY";

    private static final String APP_CANCEL_OPERATION =
            "APP_ORDER_CANCEL";

    private static final String APP_CONFIRM_OPERATION =
            "APP_ORDER_CONFIRM";

    private final CampusOrderMapper campusOrderMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;
    private final OrderCancelRequestMapper orderCancelRequestMapper;
    private final OrderFundRecordMapper orderFundRecordMapper;

    private final PaymentRecordMapper paymentRecordMapper;
    private final RefundRecordMapper refundRecordMapper;

    private final CategoryMapper categoryMapper;
    private final CampusLocationDictMapper campusLocationDictMapper;
    private final SysUserMapper sysUserMapper;

    private final WalletAccountMapper walletAccountMapper;
    private final WalletFlowMapper walletFlowMapper;

    private final PlatformIncomeRecordMapper platformIncomeRecordMapper;
    private final RunnerProfileMapper runnerProfileMapper;

    private final IdempotentService idempotentService;
    private final ObjectMapper objectMapper;
    /**
     * 订单超时任务创建服务。
     *
     * 作用：
     * 用户创建待支付订单后，在同一事务内创建 order_timeout_task 和 outbox_event。
     *
     * 注意：
     * 这里只写数据库，不直接发送 RocketMQ。
     * RocketMQ 发送由 OutboxPublishScheduler 异步完成。
     */
    private final OrderTimeoutTaskCreateService orderTimeoutTaskCreateService;
    /**
     * ETA 重算事件服务。
     *
     * 创建订单成功后写 outbox_event，
     * 由 MQ 异步计算订单初始 ETA。
     */
    private final EtaRecalculateEventService etaRecalculateEventService;
    /**
     * P06 价格报价 Mapper。

     * 创建订单时不再信任前端金额，
     * 而是根据 priceQuoteId 读取 price_quote.total_amount。
     */
    private final PriceQuoteMapper priceQuoteMapper;
    /**
     * P08 推荐生命周期联动服务。
     *
     * 用于订单取消、完成后清理推荐记录和 Redis 推荐缓存。
     */
    private final DispatchRecommendationLifecycleService dispatchRecommendationLifecycleService;
    // =========================================================
    // 1. 查询我的订单分页
    // =========================================================

    @Override
    public PageResult<OrderPageVO> pageMyOrders(
            AppOrderPageQueryDTO queryDTO) {

        Long userId = getCurrentAppUserId();
        getEnabledAppUser(userId);

        normalizePageQuery(queryDTO);

        LambdaQueryWrapper<CampusOrder> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                CampusOrder::getUserId,
                userId
        );

        if (queryDTO.getOrderStatus() != null) {
            if (!OrderStatusEnum.isValid(
                    queryDTO.getOrderStatus())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "订单状态不合法"
                );
            }

            wrapper.eq(
                    CampusOrder::getOrderStatus,
                    queryDTO.getOrderStatus()
            );
        }

        if (queryDTO.getCategoryId() != null) {
            wrapper.eq(
                    CampusOrder::getCategoryId,
                    queryDTO.getCategoryId()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    CampusOrder::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    CampusOrder::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                CampusOrder::getCreateTime
        );

        wrapper.orderByDesc(
                CampusOrder::getId
        );

        IPage<CampusOrder> page =
                campusOrderMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<OrderPageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toOrderPageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 2. 创建订单
    // =========================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderCreateVO createOrder(
            OrderCreateDTO createDTO) {

        Long userId = getCurrentAppUserId();

        SysUser user =
                getEnabledAppUser(userId);

        normalizeCreateDTO(createDTO);
        validateCreateDTO(createDTO);

        String requestId =
                createDTO.getRequestId();

        String idempotentKey =
                APP_CREATE_KEY_PREFIX
                        + userId
                        + ":"
                        + requestId;

        Map<String, Object> requestParams =
                new TreeMap<>();

        requestParams.put(
                "operationType",
                APP_CREATE_OPERATION
        );

        requestParams.put(
                "userId",
                userId
        );

        /*
         * P06 核心：
         * 幂等请求摘要里加入 priceQuoteId。
         * 这样同一个 requestId 不能一会儿绑定报价 A，
         * 一会儿绑定报价 B。
         */
        requestParams.put(
                "priceQuoteId",
                createDTO.getPriceQuoteId()
        );

        requestParams.put(
                "categoryId",
                createDTO.getCategoryId()
        );

        requestParams.put(
                "pickupLocationId",
                createDTO.getPickupLocationId()
        );

        requestParams.put(
                "pickupAddressDetail",
                createDTO.getPickupAddressDetail()
        );

        requestParams.put(
                "pickupCode",
                createDTO.getPickupCode()
        );

        requestParams.put(
                "deliveryLocationId",
                createDTO.getDeliveryLocationId()
        );

        requestParams.put(
                "deliveryAddressDetail",
                createDTO.getDeliveryAddressDetail()
        );

        requestParams.put(
                "contactName",
                createDTO.getContactName()
        );

        requestParams.put(
                "contactPhone",
                createDTO.getContactPhone()
        );

        requestParams.put(
                "itemDescription",
                createDTO.getItemDescription()
        );

        requestParams.put(
                "orderRemark",
                createDTO.getOrderRemark()
        );

        requestParams.put(
                "weightKg",
                normalizeWeight(
                        createDTO.getWeightKg()
                )
        );

        requestParams.put(
                "expectDeliveryTime",
                createDTO.getExpectDeliveryTime()
        );

        String requestHash =
                buildRequestHash(requestParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .CREATE_ORDER
                        .getCode(),
                null,
                null,
                requestHash,
                null,
                userId,
                OrderCreateVO.class,
                () -> doCreateOrder(
                        createDTO,
                        user,
                        userId
                )
        );
    }

    private OrderCreateVO doCreateOrder(
            OrderCreateDTO createDTO,
            SysUser user,
            Long userId) {

        /*
         * P06：先获取可用报价。
         *
         * 这里会校验：
         * 1. 报价存在；
         * 2. 报价属于当前用户；
         * 3. 报价状态是 VALID；
         * 4. 报价未过期；
         * 5. 报价还没有被使用；
         * 6. 报价金额合法。
         */
        PriceQuote priceQuote =
                getUsablePriceQuote(
                        createDTO.getPriceQuoteId(),
                        userId
                );

        /*
         * 校验报价和订单参数一致。
         *
         * 防止用户用短距离生成报价，
         * 下单时偷偷改成长距离。
         */
        validateQuoteMatchesOrder(
                priceQuote,
                createDTO
        );

        Category category =
                getEnabledCategory(
                        createDTO.getCategoryId(),
                        user.getSchoolId(),
                        user.getCampusId()
                );

        /*
         * P06 核心：
         * 订单金额来自 price_quote.total_amount，
         * 不再信任前端传来的 orderAmount。
         */
        BigDecimal orderAmount =
                normalizeMoney(
                        priceQuote.getTotalAmount()
                );

        validateOrderAmount(
                orderAmount,
                category
        );

        CampusLocationDict pickupLocation = null;

        if (createDTO.getPickupLocationId() != null) {
            pickupLocation =
                    getEnabledLocation(
                            createDTO.getPickupLocationId(),
                            user.getSchoolId(),
                            user.getCampusId(),
                            "取件地点不存在或已禁用"
                    );
        }

        CampusLocationDict deliveryLocation =
                getEnabledLocation(
                        createDTO.getDeliveryLocationId(),
                        user.getSchoolId(),
                        user.getCampusId(),
                        "送达地点不存在或已禁用"
                );

        BigDecimal commissionRate =
                DEFAULT_COMMISSION_RATE;

        BigDecimal platformCommission =
                calculatePlatformCommission(
                        orderAmount,
                        commissionRate
                );

        BigDecimal runnerIncome =
                orderAmount
                        .subtract(platformCommission)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        LocalDateTime now =
                LocalDateTime.now();

        CampusOrder order =
                new CampusOrder();

        order.setSchoolId(
                defaultIfNull(
                        user.getSchoolId(),
                        1L
                )
        );

        order.setCampusId(
                defaultIfNull(
                        user.getCampusId(),
                        1L
                )
        );

        order.setOrderNo(
                OrderNoGenerator.orderNo()
        );

        order.setRequestId(
                createDTO.getRequestId()
        );

        /*
         * P06：订单保存报价快照引用。
         */
        order.setPriceQuoteId(
                priceQuote.getId()
        );

        order.setPricingVersion(
                priceQuote.getRuleVersion()
        );

        order.setUserId(userId);
        order.setRunnerId(null);

        order.setCategoryId(
                category.getId()
        );

        order.setCategoryCode(
                category.getCategoryCode()
        );

        order.setCategoryName(
                category.getCategoryName()
        );

        if (pickupLocation != null) {
            order.setPickupLocationId(
                    pickupLocation.getId()
            );

            order.setPickupLocationName(
                    pickupLocation.getLocationName()
            );
        }

        order.setPickupAddressDetail(
                createDTO.getPickupAddressDetail()
        );

        order.setPickupCodeCipher(
                maskPickupCodeForStorage(
                        createDTO.getPickupCode()
                )
        );

        order.setDeliveryLocationId(
                deliveryLocation.getId()
        );

        order.setDeliveryLocationName(
                deliveryLocation.getLocationName()
        );

        order.setDeliveryAddressDetail(
                createDTO.getDeliveryAddressDetail()
        );

        order.setContactName(
                createDTO.getContactName()
        );

        order.setContactPhone(
                createDTO.getContactPhone()
        );

        order.setItemDescription(
                createDTO.getItemDescription()
        );

        order.setOrderRemark(
                createDTO.getOrderRemark()
        );

        order.setOrderAmount(orderAmount);

        order.setCommissionRateSnapshot(
                commissionRate
        );

        order.setPlatformCommissionAmount(
                platformCommission
        );

        order.setRunnerIncomeAmount(
                runnerIncome
        );

        order.setOrderStatus(
                OrderStatusEnum.WAIT_PAY.getCode()
        );

        order.setPayStatus(
                OrderPayStatusEnum.UNPAID.getCode()
        );

        order.setFundStatus(
                OrderFundStatusEnum.UNFROZEN.getCode()
        );

        order.setExpectDeliveryTime(
                createDTO.getExpectDeliveryTime()
        );

        order.setVersion(0);

        order.setCreateTime(now);
        order.setUpdateTime(now);

        order.setCreateUser(userId);
        order.setUpdateUser(userId);

        order.setDeleted(0L);

        try {
            int rows =
                    campusOrderMapper.insert(order);

            if (rows != 1
                    || order.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "创建订单失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "该请求已创建过订单，请勿重复提交"
            );
        }
     /*
    * P07 ETA：
    * 订单创建成功后，写入 ETA_ORDER_RECALCULATE Outbox 事件。
    *
    * 注意：
    * 这里不直接计算 ETA。
     * 当前方法有 @Transactional，outbox_event 会和 campus_order 同事务提交。
     */
        etaRecalculateEventService.publishOrderCreatedEvent(
                order,
                userId
        );
        /*
         * P06：订单创建成功后，占用报价。
         *
         * 如果这里失败，说明报价已经过期、已被使用或状态变化。
         * 当前方法有 @Transactional，所以会回滚刚插入的订单。
         */
        markPriceQuoteUsed(
                priceQuote,
                order,
                userId,
                now
        );

        saveStatusLog(
                order,
                null,
                OrderStatusEnum.WAIT_PAY.getCode(),
                OrderEventTypeEnum.CREATE_ORDER.getCode(),
                OrderOperatorTypeEnum.USER.getCode(),
                userId,
                "用户创建订单",
                null
        );

        /*
         * 创建订单超时任务。
         */
        orderTimeoutTaskCreateService.createWaitPayTimeoutTask(
                order,
                userId
        );

        return toOrderCreateVO(order);
    }



    // =========================================================
    // 3. 查询订单详情
    // =========================================================

    @Override
    public OrderDetailVO getOrderDetail(
            Long orderId) {

        Long userId =
                getCurrentAppUserId();

        getEnabledAppUser(userId);

        CampusOrder order =
                getExistingOrder(orderId);

        checkAppCanViewOrder(
                order,
                userId
        );

        List<OrderStatusLogVO> logs =
                listStatusLogsInternal(
                        order.getId()
                );

        return toOrderDetailVO(
                order,
                logs
        );
    }

    // =========================================================
    // 4. 模拟支付
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MockPayVO mockPay(
            Long orderId,
            MockPayOrderDTO payDTO) {

        Long userId =
                getCurrentAppUserId();

        getEnabledAppUser(userId);

        String requestId =
                trimToNull(
                        payDTO.getRequestId()
                );

        validateRequestId(requestId);

        CampusOrder order =
                getExistingOrder(orderId);

        checkOrderOwner(
                order,
                userId
        );

        String idempotentKey =
                APP_MOCK_PAY_KEY_PREFIX
                        + userId
                        + ":"
                        + order.getId()
                        + ":"
                        + requestId;

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                APP_MOCK_PAY_OPERATION,
                                "userId",
                                userId,
                                "orderId",
                                order.getId()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .PAY_ORDER
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                userId,
                MockPayVO.class,
                () -> doMockPay(
                        order,
                        userId,
                        requestId
                )
        );
    }

    private MockPayVO doMockPay(
            CampusOrder order,
            Long userId,
            String requestId) {

        /*
         * 不同 requestId 再次支付已支付订单时，
         * 返回已存在的支付结果，但必须校验资金记录存在。
         */
        if (OrderPayStatusEnum.PAID
                .getCode()
                .equals(order.getPayStatus())) {

            PaymentRecord existingPayment =
                    findSuccessPayment(
                            order.getId()
                    );

            if (existingPayment == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单已支付，但未找到成功支付流水"
                );
            }

            OrderFundRecord existingFund =
                    getRequiredOrderFundRecord(
                            order.getId()
                    );

            validateOrderFundSnapshot(
                    order,
                    existingFund
            );

            if (!Objects.equals(
                    order.getFundStatus(),
                    existingFund.getFundStatus())) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单主表与资金记录状态不一致"
                );
            }

            return toMockPayVO(
                    order,
                    existingPayment
            );
        }

        /*
         * 支付前必须同时满足：
         * 1. 待支付；
         * 2. 未支付；
         * 3. 资金未冻结；
         * 4. 尚未分配跑腿员。
         */
        if (!OrderStatusEnum.WAIT_PAY
                .getCode()
                .equals(order.getOrderStatus())
                || !OrderPayStatusEnum.UNPAID
                .getCode()
                .equals(order.getPayStatus())
                || !OrderFundStatusEnum.UNFROZEN
                .getCode()
                .equals(order.getFundStatus())
                || order.getRunnerId() != null) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "当前订单状态不允许支付"
            );
        }

        /*
         * 未支付订单原则上不应存在资金记录。
         */
        if (findOrderFundRecord(order.getId())
                != null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "未支付订单已存在异常资金记录"
            );
        }

        Integer currentVersion =
                requireOrderVersion(order);

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<CampusOrder> updateWrapper =
                new LambdaUpdateWrapper<>();

        updateWrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        updateWrapper.eq(
                CampusOrder::getUserId,
                userId
        );

        updateWrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );

        updateWrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_PAY.getCode()
        );

        updateWrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.UNPAID.getCode()
        );

        updateWrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.UNFROZEN.getCode()
        );

        updateWrapper.isNull(
                CampusOrder::getRunnerId
        );

        updateWrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_ACCEPT.getCode()
        );

        updateWrapper.set(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );

        updateWrapper.set(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        updateWrapper.set(
                CampusOrder::getPayTime,
                now
        );

        updateWrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        updateWrapper.set(
                CampusOrder::getUpdateUser,
                userId
        );

        updateWrapper.setSql(
                "version = version + 1"
        );

        int updateRows =
                campusOrderMapper.update(
                        null,
                        updateWrapper
                );

        if (updateRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，无法支付"
            );
        }

        PaymentRecord payment =
                new PaymentRecord();

        payment.setSchoolId(
                order.getSchoolId()
        );

        payment.setCampusId(
                order.getCampusId()
        );

        payment.setPayNo(
                OrderNoGenerator.payNo()
        );

        payment.setOutTradeNo(
                OrderNoGenerator.outTradeNo(
                        order.getOrderNo()
                )
        );

        payment.setOrderId(
                order.getId()
        );

        payment.setOrderNo(
                order.getOrderNo()
        );

        payment.setUserId(userId);

        payment.setPayChannel(
                PaymentChannelEnum.MOCK.getCode()
        );

        payment.setPayAmount(
                normalizeMoney(
                        order.getOrderAmount()
                )
        );

        payment.setPayStatus(
                PaymentStatusEnum.SUCCESS.getCode()
        );

        payment.setTransactionId(
                "MOCK-" + order.getOrderNo()
        );

        payment.setRequestId(requestId);

        payment.setSuccessKey(
                order.getOrderNo()
        );

        payment.setNotifyStatus(0);
        payment.setNotifyCount(0);

        payment.setPayTime(now);

        /*
         * 模拟支付已经成功，此字段仅保留业务快照。
         */
        payment.setExpireTime(
                now.plusMinutes(30)
        );

        payment.setCreateTime(now);
        payment.setUpdateTime(now);

        payment.setCreateUser(userId);
        payment.setUpdateUser(userId);

        payment.setDeleted(0L);

        try {
            int payRows =
                    paymentRecordMapper.insert(
                            payment
                    );

            if (payRows != 1
                    || payment.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "支付流水保存失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单已支付，请勿重复提交"
            );
        }

        /*
         * 支付成功后创建订单资金冻结记录。
         */
        createFrozenOrderFundRecord(
                order,
                userId,
                now
        );

        CampusOrder updatedOrder =
                getExistingOrder(
                        order.getId()
                );

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.WAIT_PAY.getCode(),
                OrderStatusEnum.WAIT_ACCEPT.getCode(),
                OrderEventTypeEnum.PAY_SUCCESS.getCode(),
                OrderOperatorTypeEnum.USER.getCode(),
                userId,
                "用户模拟支付成功",
                null
        );

        return toMockPayVO(
                updatedOrder,
                payment
        );
    }

    // =========================================================
    // 5. 用户取消订单
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CancelOrderVO cancelOrder(
            Long orderId,
            UserCancelOrderDTO cancelDTO) {

        Long userId =
                getCurrentAppUserId();

        getEnabledAppUser(userId);

        normalizeCancelDTO(cancelDTO);

        CampusOrder order =
                getExistingOrder(orderId);

        checkOrderOwner(
                order,
                userId
        );

        String requestId =
                cancelDTO.getRequestId();

        String idempotentKey =
                APP_CANCEL_KEY_PREFIX
                        + userId
                        + ":"
                        + order.getId()
                        + ":"
                        + requestId;

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                APP_CANCEL_OPERATION,
                                "userId",
                                userId,
                                "orderId",
                                order.getId(),
                                "cancelReasonType",
                                cancelDTO.getCancelReasonType(),
                                "cancelReason",
                                cancelDTO.getCancelReason()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .CANCEL_ORDER
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                userId,
                CancelOrderVO.class,
                () -> doCancelOrder(
                        order,
                        userId,
                        requestId,
                        cancelDTO
                )
        );
    }

    private CancelOrderVO doCancelOrder(
            CampusOrder order,
            Long userId,
            String requestId,
            UserCancelOrderDTO cancelDTO) {

        /*
         * 不同 requestId 再次取消已取消订单时，
         * 校验支付、退款和资金记录的一致性。
         */
        if (OrderStatusEnum.CANCELED
                .getCode()
                .equals(order.getOrderStatus())) {

            RefundRecord existingRefund =
                    findSuccessRefund(
                            order.getId()
                    );

            if (OrderPayStatusEnum.REFUNDED
                    .getCode()
                    .equals(order.getPayStatus())) {

                if (existingRefund == null) {
                    throw new BusinessException(
                            ErrorCodeEnum.SYSTEM_ERROR,
                            "订单已退款，但未找到退款流水"
                    );
                }

                OrderFundRecord existingFund =
                        getRequiredOrderFundRecord(
                                order.getId()
                        );

                validateOrderFundSnapshot(
                        order,
                        existingFund
                );

                if (!OrderFundStatusEnum.REFUNDED
                        .getCode()
                        .equals(existingFund.getFundStatus())
                        || !OrderFundStatusEnum.REFUNDED
                        .getCode()
                        .equals(order.getFundStatus())) {

                    throw new BusinessException(
                            ErrorCodeEnum.SYSTEM_ERROR,
                            "订单已退款，但资金记录状态不一致"
                    );
                }

                if (!isZeroMoney(
                        existingFund.getFrozenAmount())) {

                    throw new BusinessException(
                            ErrorCodeEnum.SYSTEM_ERROR,
                            "订单已退款，但仍存在冻结金额"
                    );
                }

            } else if (OrderPayStatusEnum.PAY_CLOSED
                    .getCode()
                    .equals(order.getPayStatus())) {

                if (!OrderFundStatusEnum.CLOSED
                        .getCode()
                        .equals(order.getFundStatus())) {

                    throw new BusinessException(
                            ErrorCodeEnum.SYSTEM_ERROR,
                            "未支付取消订单的资金状态不一致"
                    );
                }

                if (findOrderFundRecord(order.getId())
                        != null) {

                    throw new BusinessException(
                            ErrorCodeEnum.SYSTEM_ERROR,
                            "未支付取消订单存在异常资金记录"
                    );
                }

                if (existingRefund != null) {
                    throw new BusinessException(
                            ErrorCodeEnum.SYSTEM_ERROR,
                            "未支付取消订单存在异常退款流水"
                    );
                }

            } else {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "已取消订单的支付状态异常"
                );
            }

            return toCancelOrderVO(
                    order,
                    findLatestCancelRequest(
                            order.getId()
                    ),
                    existingRefund
            );
        }

        boolean waitPay =
                OrderStatusEnum.WAIT_PAY
                        .getCode()
                        .equals(order.getOrderStatus());

        boolean waitAccept =
                OrderStatusEnum.WAIT_ACCEPT
                        .getCode()
                        .equals(order.getOrderStatus());

        if (!waitPay && !waitAccept) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "当前订单状态不允许用户直接取消，请联系管理员处理"
            );
        }

        Integer fromStatus =
                order.getOrderStatus();

        Integer currentVersion =
                requireOrderVersion(order);

        Integer originalPayStatus =
                order.getPayStatus();

        Integer originalFundStatus =
                order.getFundStatus();

        Integer newPayStatus;
        Integer newFundStatus;

        OrderFundRecord fundRecord = null;

        if (OrderPayStatusEnum.PAID
                .getCode()
                .equals(originalPayStatus)) {

            /*
             * 已支付订单应当处于待接单和资金冻结状态。
             */
            if (!waitAccept
                    || !OrderFundStatusEnum.FROZEN
                    .getCode()
                    .equals(originalFundStatus)) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "已支付订单状态异常，无法取消"
                );
            }

            if (findSuccessPayment(order.getId())
                    == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单已支付，但未找到成功支付流水"
                );
            }

            fundRecord =
                    getRequiredOrderFundRecord(
                            order.getId()
                    );

            validateOrderFundSnapshot(
                    order,
                    fundRecord
            );

            validateFrozenFundRecord(
                    order,
                    fundRecord
            );

            if (fundRecord.getRunnerId() != null
                    || order.getRunnerId() != null) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "订单已被跑腿员接单，不能直接取消"
                );
            }

            newPayStatus =
                    OrderPayStatusEnum.REFUNDED.getCode();

            newFundStatus =
                    OrderFundStatusEnum.REFUNDED.getCode();

        } else if (OrderPayStatusEnum.UNPAID
                .getCode()
                .equals(originalPayStatus)) {

            if (!waitPay
                    || !OrderFundStatusEnum.UNFROZEN
                    .getCode()
                    .equals(originalFundStatus)) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "未支付订单状态异常，无法取消"
                );
            }

            if (findOrderFundRecord(order.getId())
                    != null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "未支付订单存在异常资金记录"
                );
            }

            newPayStatus =
                    OrderPayStatusEnum.PAY_CLOSED.getCode();

            newFundStatus =
                    OrderFundStatusEnum.CLOSED.getCode();

        } else {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "当前支付状态不允许取消订单"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<CampusOrder> updateWrapper =
                new LambdaUpdateWrapper<>();

        updateWrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        updateWrapper.eq(
                CampusOrder::getUserId,
                userId
        );

        updateWrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );

        updateWrapper.eq(
                CampusOrder::getOrderStatus,
                fromStatus
        );

        updateWrapper.eq(
                CampusOrder::getPayStatus,
                originalPayStatus
        );

        updateWrapper.eq(
                CampusOrder::getFundStatus,
                originalFundStatus
        );

        /*
         * 用户只能在尚未接单时直接取消。
         */
        updateWrapper.isNull(
                CampusOrder::getRunnerId
        );

        updateWrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.CANCELED.getCode()
        );

        updateWrapper.set(
                CampusOrder::getPayStatus,
                newPayStatus
        );

        updateWrapper.set(
                CampusOrder::getFundStatus,
                newFundStatus
        );

        updateWrapper.set(
                CampusOrder::getCancelTime,
                now
        );

        updateWrapper.set(
                CampusOrder::getCancelReason,
                cancelDTO.getCancelReason()
        );

        updateWrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        updateWrapper.set(
                CampusOrder::getUpdateUser,
                userId
        );

        updateWrapper.setSql(
                "version = version + 1"
        );

        int updateRows =
                campusOrderMapper.update(
                        null,
                        updateWrapper
                );

        if (updateRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，无法取消"
            );
        }

        OrderCancelRequest cancelRequest =
                new OrderCancelRequest();

        cancelRequest.setSchoolId(
                order.getSchoolId()
        );

        cancelRequest.setCampusId(
                order.getCampusId()
        );

        cancelRequest.setCancelNo(
                OrderNoGenerator.cancelNo()
        );

        cancelRequest.setOrderId(
                order.getId()
        );

        cancelRequest.setOrderNo(
                order.getOrderNo()
        );

        cancelRequest.setRequesterType(
                OrderOperatorTypeEnum.USER.getCode()
        );

        cancelRequest.setRequesterId(userId);

        cancelRequest.setCancelReasonType(
                cancelDTO.getCancelReasonType()
        );

        cancelRequest.setCancelReason(
                cancelDTO.getCancelReason()
        );

        cancelRequest.setCancelStatus(
                CancelRequestStatusEnum.AGREED.getCode()
        );

        cancelRequest.setHandleUser(null);
        cancelRequest.setHandleTime(now);

        cancelRequest.setHandleResult(
                "用户取消订单，系统自动同意"
        );

        cancelRequest.setCreateTime(now);
        cancelRequest.setUpdateTime(now);

        cancelRequest.setCreateUser(userId);
        cancelRequest.setUpdateUser(userId);

        cancelRequest.setDeleted(0L);

        int cancelRows =
                orderCancelRequestMapper.insert(
                        cancelRequest
                );

        if (cancelRows != 1
                || cancelRequest.getId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "取消申请保存失败"
            );
        }

        RefundRecord refundRecord = null;

        if (OrderPayStatusEnum.PAID
                .getCode()
                .equals(originalPayStatus)) {

            refundRecord =
                    createMockRefund(
                            order,
                            userId,
                            requestId,
                            cancelDTO.getCancelReason()
                    );

            /*
             * 退款流水创建成功后，
             * 将独立订单资金记录改为已退款。
             */
            refundOrderFundRecord(
                    fundRecord,
                    userId,
                    now
            );
        }

        CampusOrder updatedOrder =
                getExistingOrder(
                        order.getId()
                );

        saveStatusLog(
                updatedOrder,
                fromStatus,
                OrderStatusEnum.CANCELED.getCode(),
                OrderEventTypeEnum.CANCEL.getCode(),
                OrderOperatorTypeEnum.USER.getCode(),
                userId,
                "用户取消订单",
                cancelDTO.getCancelReason()
        );
        /*
         * P08 推荐生命周期：
         * 用户取消订单后，这个订单不能继续出现在推荐列表里。
         *
         * 作用：
         * 1. 把该订单相关的推荐记录改成“已过期”。
         * 2. 清理相关跑腿员推荐缓存。
         * 3. 清理该订单候选缓存。
         * 4. 清理该订单派单锁。
         */
        dispatchRecommendationLifecycleService.afterOrderNoLongerRecommendable(
                updatedOrder.getId()
        );

        return toCancelOrderVO(
                updatedOrder,
                cancelRequest,
                refundRecord
        );
    }

    // =========================================================
    // 6. 用户确认完成
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConfirmOrderVO confirmOrder(
            Long orderId,
            UserConfirmOrderDTO confirmDTO) {

        Long userId =
                getCurrentAppUserId();

        getEnabledAppUser(userId);

        String requestId =
                trimToNull(
                        confirmDTO.getRequestId()
                );

        validateRequestId(requestId);

        String confirmRemark =
                trimToNull(
                        confirmDTO.getConfirmRemark()
                );

        CampusOrder order =
                getExistingOrder(orderId);

        checkOrderOwner(
                order,
                userId
        );

        String idempotentKey =
                APP_CONFIRM_KEY_PREFIX
                        + userId
                        + ":"
                        + order.getId()
                        + ":"
                        + requestId;

        Map<String, Object> requestParams =
                new TreeMap<>();

        requestParams.put(
                "operationType",
                APP_CONFIRM_OPERATION
        );

        requestParams.put(
                "userId",
                userId
        );

        requestParams.put(
                "orderId",
                order.getId()
        );

        requestParams.put(
                "confirmRemark",
                confirmRemark
        );

        String requestHash =
                buildRequestHash(requestParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .CONFIRM_COMPLETE
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                userId,
                ConfirmOrderVO.class,
                () -> doConfirmOrder(
                        order,
                        userId,
                        confirmRemark
                )
        );
    }

    private ConfirmOrderVO doConfirmOrder(
            CampusOrder order,
            Long userId,
            String confirmRemark) {

        /*
         * 不同 requestId 再次确认已完成订单时，
         * 校验订单资金、钱包流水和平台收入完整性。
         */
        if (OrderStatusEnum.COMPLETED
                .getCode()
                .equals(order.getOrderStatus())) {

            if (!OrderFundStatusEnum.SETTLED
                    .getCode()
                    .equals(order.getFundStatus())) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单已完成，但订单主表资金状态未结算"
                );
            }

            OrderFundRecord existingFund =
                    getRequiredOrderFundRecord(
                            order.getId()
                    );

            validateOrderFundSnapshot(
                    order,
                    existingFund
            );

            if (!OrderFundStatusEnum.SETTLED
                    .getCode()
                    .equals(existingFund.getFundStatus())) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单已完成，但订单资金尚未结算"
                );
            }

            if (!Objects.equals(
                    existingFund.getRunnerId(),
                    order.getRunnerId())) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单已完成，但资金记录跑腿员信息不一致"
                );
            }

            if (!isZeroMoney(
                    existingFund.getFrozenAmount())) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单已完成，但仍存在冻结金额"
                );
            }

            SettlementResult existing =
                    findExistingSettlement(order);

            boolean walletFlowExists =
                    existing.getWalletFlowId() != null;

            boolean platformIncomeExists =
                    existing.getPlatformIncomeId() != null;

            if (walletFlowExists
                    && platformIncomeExists) {

                return toConfirmOrderVO(
                        order,
                        existing
                );
            }

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单已完成，但结算数据不完整"
            );
        }

        if (order.getRunnerId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单尚未被跑腿员接单，不能确认完成"
            );
        }

        if (!OrderPayStatusEnum.PAID
                .getCode()
                .equals(order.getPayStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单未支付，不能确认完成"
            );
        }

        if (!OrderFundStatusEnum.FROZEN
                .getCode()
                .equals(order.getFundStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金未冻结，不能确认完成"
            );
        }

        if (!OrderStatusEnum.WAIT_CONFIRM
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "只有待确认订单可以确认完成"
            );
        }

        OrderFundRecord fundRecord =
                getRequiredOrderFundRecord(
                        order.getId()
                );

        validateOrderFundSnapshot(
                order,
                fundRecord
        );

        validateFrozenFundRecord(
                order,
                fundRecord
        );

        if (!Objects.equals(
                fundRecord.getRunnerId(),
                order.getRunnerId())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录中的跑腿员信息不一致"
            );
        }

        Integer currentVersion =
                requireOrderVersion(order);

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<CampusOrder> updateWrapper =
                new LambdaUpdateWrapper<>();

        updateWrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        updateWrapper.eq(
                CampusOrder::getUserId,
                userId
        );

        updateWrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );

        updateWrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_CONFIRM.getCode()
        );

        updateWrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );

        updateWrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        updateWrapper.eq(
                CampusOrder::getRunnerId,
                order.getRunnerId()
        );

        updateWrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.COMPLETED.getCode()
        );

        updateWrapper.set(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.SETTLED.getCode()
        );

        updateWrapper.set(
                CampusOrder::getCompleteTime,
                now
        );

        updateWrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        updateWrapper.set(
                CampusOrder::getUpdateUser,
                userId
        );

        updateWrapper.setSql(
                "version = version + 1"
        );

        int updateRows =
                campusOrderMapper.update(
                        null,
                        updateWrapper
                );

        if (updateRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，无法确认完成"
            );
        }

        CampusOrder updatedOrder =
                getExistingOrder(
                        order.getId()
                );

        /*
         * 订单资金先从冻结改为结算。
         */
        settleOrderFundRecord(
                fundRecord,
                updatedOrder,
                userId,
                now
        );

        /*
         * 再给跑腿员钱包和平台收入记账。
         */
        SettlementResult settlementResult =
                settleOrder(
                        updatedOrder,
                        userId
                );

        updateRunnerCompletedStats(
                updatedOrder.getRunnerId()
        );

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.WAIT_CONFIRM.getCode(),
                OrderStatusEnum.COMPLETED.getCode(),
                OrderEventTypeEnum.CONFIRM_COMPLETE.getCode(),
                OrderOperatorTypeEnum.USER.getCode(),
                userId,
                "用户确认订单完成",
                confirmRemark
        );
        /*
         * P08 推荐生命周期：
         * 订单完成后不应该继续出现在推荐列表里。
         *
         * 正常情况下，这个订单在接单成功时已经被 afterOrderAssigned 处理过。
         * 这里再调用一次是兜底，防止历史推荐缓存或异常推荐记录残留。
         */
        dispatchRecommendationLifecycleService.afterOrderNoLongerRecommendable(
                updatedOrder.getId()
        );

        return toConfirmOrderVO(
                updatedOrder,
                settlementResult
        );
    }

    // =========================================================
    // 7. 查询订单状态日志
    // =========================================================

    @Override
    public List<OrderStatusLogVO> listStatusLogs(
            Long orderId) {

        Long userId =
                getCurrentAppUserId();

        getEnabledAppUser(userId);

        CampusOrder order =
                getExistingOrder(orderId);

        checkAppCanViewOrder(
                order,
                userId
        );

        return listStatusLogsInternal(
                order.getId()
        );
    }

    // =========================================================
    // 订单资金记录
    // =========================================================

    private OrderFundRecord findOrderFundRecord(
            Long orderId) {

        LambdaQueryWrapper<OrderFundRecord> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OrderFundRecord::getOrderId,
                orderId
        );

        wrapper.last("LIMIT 1");

        return orderFundRecordMapper.selectOne(
                wrapper
        );
    }

    private OrderFundRecord getRequiredOrderFundRecord(
            Long orderId) {

        OrderFundRecord fundRecord =
                findOrderFundRecord(orderId);

        if (fundRecord == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录不存在"
            );
        }

        return fundRecord;
    }

    private Integer requireFundVersion(
            OrderFundRecord fundRecord) {

        if (fundRecord.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录版本号不能为空"
            );
        }

        return fundRecord.getVersion();
    }

    /**
     * 支付成功后创建冻结资金记录。
     */
    private OrderFundRecord createFrozenOrderFundRecord(
            CampusOrder order,
            Long operatorId,
            LocalDateTime freezeTime) {

        OrderFundRecord existing =
                findOrderFundRecord(
                        order.getId()
                );

        if (existing != null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录已存在，无法重复冻结资金"
            );
        }

        BigDecimal orderAmount =
                normalizeMoney(
                        order.getOrderAmount()
                );

        BigDecimal runnerIncomeAmount =
                normalizeMoney(
                        order.getRunnerIncomeAmount()
                );

        BigDecimal platformCommissionAmount =
                normalizeMoney(
                        order.getPlatformCommissionAmount()
                );

        BigDecimal commissionRate =
                order.getCommissionRateSnapshot();

        validateFundAmounts(
                orderAmount,
                runnerIncomeAmount,
                platformCommissionAmount,
                commissionRate
        );

        OrderFundRecord fundRecord =
                new OrderFundRecord();

        fundRecord.setSchoolId(
                order.getSchoolId()
        );

        fundRecord.setCampusId(
                order.getCampusId()
        );

        fundRecord.setOrderId(
                order.getId()
        );

        fundRecord.setOrderNo(
                order.getOrderNo()
        );

        fundRecord.setUserId(
                order.getUserId()
        );

        /*
         * 支付时还没有跑腿员接单。
         */
        fundRecord.setRunnerId(
                order.getRunnerId()
        );

        fundRecord.setOrderAmount(
                orderAmount
        );

        fundRecord.setFrozenAmount(
                orderAmount
        );

        fundRecord.setRunnerIncomeAmount(
                runnerIncomeAmount
        );

        fundRecord.setPlatformCommissionAmount(
                platformCommissionAmount
        );

        fundRecord.setCommissionRateSnapshot(
                commissionRate
        );

        fundRecord.setFundStatus(
                OrderFundStatusEnum.FROZEN.getCode()
        );

        fundRecord.setFreezeTime(
                freezeTime
        );

        fundRecord.setSettleTime(null);
        fundRecord.setRefundTime(null);
        fundRecord.setCloseTime(null);

        fundRecord.setVersion(0);

        fundRecord.setCreateTime(
                freezeTime
        );

        fundRecord.setUpdateTime(
                freezeTime
        );

        fundRecord.setCreateUser(
                operatorId
        );

        fundRecord.setUpdateUser(
                operatorId
        );

        fundRecord.setDeleted(0L);

        try {
            int rows =
                    orderFundRecordMapper.insert(
                            fundRecord
                    );

            if (rows != 1
                    || fundRecord.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单资金记录保存失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录已存在，请勿重复支付"
            );
        }

        return fundRecord;
    }

    /**
     * 已支付订单取消时：
     * 冻结资金改为已退款。
     */
    private void refundOrderFundRecord(
            OrderFundRecord fundRecord,
            Long operatorId,
            LocalDateTime refundTime) {

        if (fundRecord == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录不存在"
            );
        }

        if (!OrderFundStatusEnum.FROZEN
                .getCode()
                .equals(fundRecord.getFundStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金不是冻结状态，无法退款"
            );
        }

        Integer currentVersion =
                requireFundVersion(fundRecord);

        LambdaUpdateWrapper<OrderFundRecord> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderFundRecord::getId,
                fundRecord.getId()
        );

        wrapper.eq(
                OrderFundRecord::getOrderId,
                fundRecord.getOrderId()
        );

        wrapper.eq(
                OrderFundRecord::getVersion,
                currentVersion
        );

        wrapper.eq(
                OrderFundRecord::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        wrapper.set(
                OrderFundRecord::getFundStatus,
                OrderFundStatusEnum.REFUNDED.getCode()
        );

        wrapper.set(
                OrderFundRecord::getFrozenAmount,
                zeroMoney()
        );

        wrapper.set(
                OrderFundRecord::getRefundTime,
                refundTime
        );

        wrapper.set(
                OrderFundRecord::getUpdateTime,
                refundTime
        );

        wrapper.set(
                OrderFundRecord::getUpdateUser,
                operatorId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                orderFundRecordMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单资金状态已发生变化，无法退款"
            );
        }
    }

    /**
     * 用户确认完成时：
     * 冻结资金改为已结算。
     */
    private void settleOrderFundRecord(
            OrderFundRecord fundRecord,
            CampusOrder order,
            Long operatorId,
            LocalDateTime settleTime) {

        validateOrderFundSnapshot(
                order,
                fundRecord
        );

        validateFrozenFundRecord(
                order,
                fundRecord
        );

        if (!Objects.equals(
                fundRecord.getRunnerId(),
                order.getRunnerId())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录中的跑腿员信息不一致"
            );
        }

        Integer currentVersion =
                requireFundVersion(fundRecord);

        LambdaUpdateWrapper<OrderFundRecord> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderFundRecord::getId,
                fundRecord.getId()
        );

        wrapper.eq(
                OrderFundRecord::getOrderId,
                order.getId()
        );

        wrapper.eq(
                OrderFundRecord::getRunnerId,
                order.getRunnerId()
        );

        wrapper.eq(
                OrderFundRecord::getVersion,
                currentVersion
        );

        wrapper.eq(
                OrderFundRecord::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        wrapper.set(
                OrderFundRecord::getFundStatus,
                OrderFundStatusEnum.SETTLED.getCode()
        );

        wrapper.set(
                OrderFundRecord::getFrozenAmount,
                zeroMoney()
        );

        wrapper.set(
                OrderFundRecord::getSettleTime,
                settleTime
        );

        wrapper.set(
                OrderFundRecord::getUpdateTime,
                settleTime
        );

        wrapper.set(
                OrderFundRecord::getUpdateUser,
                operatorId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                orderFundRecordMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单资金状态已发生变化，无法结算"
            );
        }
    }

    private void validateOrderFundSnapshot(
            CampusOrder order,
            OrderFundRecord fundRecord) {

        if (order == null || fundRecord == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单或资金记录不能为空"
            );
        }

        if (!Objects.equals(
                fundRecord.getOrderId(),
                order.getId())
                || !Objects.equals(
                fundRecord.getOrderNo(),
                order.getOrderNo())
                || !Objects.equals(
                fundRecord.getUserId(),
                order.getUserId())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录关联信息不一致"
            );
        }

        if (!moneyEquals(
                fundRecord.getOrderAmount(),
                order.getOrderAmount())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录金额不一致"
            );
        }

        if (!moneyEquals(
                fundRecord.getRunnerIncomeAmount(),
                order.getRunnerIncomeAmount())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "跑腿员收入金额快照不一致"
            );
        }

        if (!moneyEquals(
                fundRecord.getPlatformCommissionAmount(),
                order.getPlatformCommissionAmount())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "平台佣金金额快照不一致"
            );
        }

        if (fundRecord.getCommissionRateSnapshot() == null
                || order.getCommissionRateSnapshot() == null
                || fundRecord.getCommissionRateSnapshot()
                .compareTo(
                        order.getCommissionRateSnapshot()
                ) != 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "平台佣金比例快照不一致"
            );
        }
    }

    private void validateFrozenFundRecord(
            CampusOrder order,
            OrderFundRecord fundRecord) {

        if (!OrderFundStatusEnum.FROZEN
                .getCode()
                .equals(fundRecord.getFundStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金不是冻结状态"
            );
        }

        if (!moneyEquals(
                fundRecord.getFrozenAmount(),
                order.getOrderAmount())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单冻结金额与订单金额不一致"
            );
        }
    }

    private void validateFundAmounts(
            BigDecimal orderAmount,
            BigDecimal runnerIncomeAmount,
            BigDecimal platformCommissionAmount,
            BigDecimal commissionRate) {

        if (orderAmount == null
                || orderAmount.compareTo(
                BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单支付金额不合法"
            );
        }

        if (runnerIncomeAmount == null
                || runnerIncomeAmount.compareTo(
                BigDecimal.ZERO) < 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "跑腿员收入金额不合法"
            );
        }

        if (platformCommissionAmount == null
                || platformCommissionAmount.compareTo(
                BigDecimal.ZERO) < 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "平台佣金金额不合法"
            );
        }

        if (commissionRate == null
                || commissionRate.compareTo(
                BigDecimal.ZERO) < 0
                || commissionRate.compareTo(
                BigDecimal.ONE) > 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "平台佣金比例不合法"
            );
        }

        BigDecimal calculatedTotal =
                runnerIncomeAmount
                        .add(platformCommissionAmount)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        if (calculatedTotal.compareTo(
                orderAmount) != 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金拆分金额不一致"
            );
        }
    }

    // =========================================================
    // 支付与退款
    // =========================================================

    private PaymentRecord findSuccessPayment(
            Long orderId) {

        LambdaQueryWrapper<PaymentRecord> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                PaymentRecord::getOrderId,
                orderId
        );

        wrapper.eq(
                PaymentRecord::getPayStatus,
                PaymentStatusEnum.SUCCESS.getCode()
        );

        wrapper.orderByDesc(
                PaymentRecord::getId
        );

        wrapper.last("LIMIT 1");

        return paymentRecordMapper.selectOne(
                wrapper
        );
    }

    private RefundRecord findSuccessRefund(
            Long orderId) {

        LambdaQueryWrapper<RefundRecord> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RefundRecord::getOrderId,
                orderId
        );

        wrapper.eq(
                RefundRecord::getRefundStatus,
                RefundStatusEnum.SUCCESS.getCode()
        );

        wrapper.orderByDesc(
                RefundRecord::getId
        );

        wrapper.last("LIMIT 1");

        return refundRecordMapper.selectOne(
                wrapper
        );
    }

    private RefundRecord createMockRefund(
            CampusOrder order,
            Long userId,
            String requestId,
            String refundReason) {

        RefundRecord existingRefund =
                findSuccessRefund(
                        order.getId()
                );

        if (existingRefund != null) {
            return existingRefund;
        }

        PaymentRecord payment =
                findSuccessPayment(
                        order.getId()
                );

        if (payment == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "未找到成功支付记录，无法退款"
            );
        }

        BigDecimal refundAmount =
                normalizeMoney(
                        order.getOrderAmount()
                );

        if (refundAmount == null
                || refundAmount.compareTo(
                BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单退款金额不合法"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        RefundRecord refund =
                new RefundRecord();

        refund.setSchoolId(
                order.getSchoolId()
        );

        refund.setCampusId(
                order.getCampusId()
        );

        refund.setRefundNo(
                OrderNoGenerator.refundNo()
        );

        refund.setOutRefundNo(
                OrderNoGenerator.outRefundNo(
                        order.getOrderNo()
                )
        );

        refund.setOrderId(
                order.getId()
        );

        refund.setOrderNo(
                order.getOrderNo()
        );

        refund.setPaymentId(
                payment.getId()
        );

        refund.setPayNo(
                payment.getPayNo()
        );

        refund.setUserId(userId);

        refund.setRefundChannel(
                RefundChannelEnum.MOCK.getCode()
        );

        refund.setRefundAmount(
                refundAmount
        );

        refund.setRefundStatus(
                RefundStatusEnum.SUCCESS.getCode()
        );

        refund.setRefundReason(
                refundReason
        );

        refund.setRequestId(
                requestId
        );

        refund.setSuccessKey(
                order.getOrderNo()
        );

        refund.setTransactionRefundId(
                "MOCK-REFUND-"
                        + order.getOrderNo()
        );

        refund.setNotifyStatus(0);
        refund.setNotifyCount(0);

        refund.setRefundTime(now);

        refund.setCreateTime(now);
        refund.setUpdateTime(now);

        refund.setCreateUser(userId);
        refund.setUpdateUser(userId);

        refund.setDeleted(0L);

        try {
            int rows =
                    refundRecordMapper.insert(
                            refund
                    );

            if (rows != 1
                    || refund.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "退款流水保存失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            RefundRecord concurrentRefund =
                    findSuccessRefund(
                            order.getId()
                    );

            if (concurrentRefund != null) {
                return concurrentRefund;
            }

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "退款流水并发创建失败"
            );
        }

        return refund;
    }

    // =========================================================
    // 订单结算
    // =========================================================

    private SettlementResult settleOrder(
            CampusOrder order,
            Long operatorId) {

        SettlementResult existing =
                findExistingSettlement(order);

        boolean walletFlowExists =
                existing.getWalletFlowId() != null;

        boolean platformIncomeExists =
                existing.getPlatformIncomeId() != null;

        if (walletFlowExists
                && platformIncomeExists) {

            return existing;
        }

        if (walletFlowExists
                || platformIncomeExists) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单结算数据不完整，请人工检查"
            );
        }

        if (order.getRunnerId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单尚未分配跑腿员，无法结算"
            );
        }

        BigDecimal runnerIncome =
                normalizeMoney(
                        order.getRunnerIncomeAmount()
                );

        BigDecimal platformIncome =
                normalizeMoney(
                        order.getPlatformCommissionAmount()
                );

        BigDecimal orderAmount =
                normalizeMoney(
                        order.getOrderAmount()
                );

        validateFundAmounts(
                orderAmount,
                runnerIncome,
                platformIncome,
                order.getCommissionRateSnapshot()
        );

        WalletAccount wallet =
                getOrCreateWallet(
                        order.getRunnerId(),
                        order.getSchoolId(),
                        order.getCampusId(),
                        operatorId
                );

        BigDecimal availableBefore =
                safeMoney(
                        wallet.getAvailableBalance()
                );

        BigDecimal frozenBefore =
                safeMoney(
                        wallet.getFrozenBalance()
                );

        BigDecimal availableAfter =
                availableBefore
                        .add(runnerIncome)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        BigDecimal totalIncomeAfter =
                safeMoney(
                        wallet.getTotalIncome()
                )
                        .add(runnerIncome)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        if (wallet.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "跑腿员钱包版本号不能为空"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<WalletAccount> walletUpdateWrapper =
                new LambdaUpdateWrapper<>();

        walletUpdateWrapper.eq(
                WalletAccount::getId,
                wallet.getId()
        );

        walletUpdateWrapper.eq(
                WalletAccount::getVersion,
                wallet.getVersion()
        );

        walletUpdateWrapper.eq(
                WalletAccount::getUserId,
                order.getRunnerId()
        );

        walletUpdateWrapper.set(
                WalletAccount::getAvailableBalance,
                availableAfter
        );

        walletUpdateWrapper.set(
                WalletAccount::getTotalIncome,
                totalIncomeAfter
        );

        walletUpdateWrapper.set(
                WalletAccount::getUpdateTime,
                now
        );

        walletUpdateWrapper.set(
                WalletAccount::getUpdateUser,
                operatorId
        );

        walletUpdateWrapper.setSql(
                "version = version + 1"
        );

        int walletRows =
                walletAccountMapper.update(
                        null,
                        walletUpdateWrapper
                );

        if (walletRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "跑腿员钱包已发生变化，请重试"
            );
        }

        WalletFlow walletFlow =
                new WalletFlow();

        walletFlow.setSchoolId(
                order.getSchoolId()
        );

        walletFlow.setCampusId(
                order.getCampusId()
        );

        walletFlow.setFlowNo(
                OrderNoGenerator.walletFlowNo()
        );

        walletFlow.setWalletId(
                wallet.getId()
        );

        walletFlow.setUserId(
                order.getRunnerId()
        );

        walletFlow.setRelatedOrderId(
                order.getId()
        );

        walletFlow.setRelatedOrderNo(
                order.getOrderNo()
        );

        walletFlow.setBizNo(
                order.getOrderNo()
        );

        walletFlow.setIdempotentKey(
                "ORDER_SETTLE:"
                        + order.getOrderNo()
        );

        walletFlow.setFlowType(
                WalletFlowTypeEnum.ORDER_INCOME.getCode()
        );

        walletFlow.setDirection(
                WalletFlowDirectionEnum.INCOME.getCode()
        );

        walletFlow.setAmount(
                runnerIncome
        );

        walletFlow.setAvailableBefore(
                availableBefore
        );

        walletFlow.setAvailableAfter(
                availableAfter
        );

        walletFlow.setFrozenBefore(
                frozenBefore
        );

        walletFlow.setFrozenAfter(
                frozenBefore
        );

        walletFlow.setFlowStatus(
                WalletFlowStatusEnum.SUCCESS.getCode()
        );

        walletFlow.setRemark(
                "订单完成，跑腿员收入入账"
        );

        walletFlow.setCreateTime(now);
        walletFlow.setUpdateTime(now);

        walletFlow.setCreateUser(
                operatorId
        );

        walletFlow.setUpdateUser(
                operatorId
        );

        walletFlow.setDeleted(0L);

        try {
            int flowRows =
                    walletFlowMapper.insert(
                            walletFlow
                    );

            if (flowRows != 1
                    || walletFlow.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "钱包流水保存失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单钱包流水已存在，请检查结算状态"
            );
        }

        PlatformIncomeRecord incomeRecord =
                new PlatformIncomeRecord();

        incomeRecord.setSchoolId(
                order.getSchoolId()
        );

        incomeRecord.setCampusId(
                order.getCampusId()
        );

        incomeRecord.setIncomeNo(
                OrderNoGenerator.platformIncomeNo()
        );

        incomeRecord.setOrderId(
                order.getId()
        );

        incomeRecord.setOrderNo(
                order.getOrderNo()
        );

        incomeRecord.setUserId(
                order.getUserId()
        );

        incomeRecord.setRunnerId(
                order.getRunnerId()
        );

        incomeRecord.setOrderAmount(
                orderAmount
        );

        incomeRecord.setCommissionRate(
                order.getCommissionRateSnapshot()
        );

        incomeRecord.setIncomeAmount(
                platformIncome
        );

        incomeRecord.setIncomeStatus(
                PlatformIncomeStatusEnum.RECORDED.getCode()
        );

        incomeRecord.setIncomeTime(now);

        incomeRecord.setRemark(
                "订单完成，平台抽成入账"
        );

        incomeRecord.setCreateTime(now);
        incomeRecord.setUpdateTime(now);

        incomeRecord.setCreateUser(
                operatorId
        );

        incomeRecord.setUpdateUser(
                operatorId
        );

        incomeRecord.setDeleted(0L);

        try {
            int incomeRows =
                    platformIncomeRecordMapper.insert(
                            incomeRecord
                    );

            if (incomeRows != 1
                    || incomeRecord.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "平台收入记录保存失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单平台收入记录已存在，请检查结算状态"
            );
        }

        SettlementResult result =
                new SettlementResult();

        result.setWalletFlowId(
                walletFlow.getId()
        );

        result.setPlatformIncomeId(
                incomeRecord.getId()
        );

        return result;
    }

    private SettlementResult findExistingSettlement(
            CampusOrder order) {

        SettlementResult result =
                new SettlementResult();

        LambdaQueryWrapper<WalletFlow> walletFlowWrapper =
                new LambdaQueryWrapper<>();

        walletFlowWrapper.eq(
                WalletFlow::getRelatedOrderId,
                order.getId()
        );

        walletFlowWrapper.eq(
                WalletFlow::getFlowType,
                WalletFlowTypeEnum.ORDER_INCOME.getCode()
        );

        walletFlowWrapper.eq(
                WalletFlow::getFlowStatus,
                WalletFlowStatusEnum.SUCCESS.getCode()
        );

        walletFlowWrapper.orderByDesc(
                WalletFlow::getId
        );

        walletFlowWrapper.last("LIMIT 1");

        WalletFlow walletFlow =
                walletFlowMapper.selectOne(
                        walletFlowWrapper
                );

        if (walletFlow != null) {
            result.setWalletFlowId(
                    walletFlow.getId()
            );
        }

        LambdaQueryWrapper<PlatformIncomeRecord> incomeWrapper =
                new LambdaQueryWrapper<>();

        incomeWrapper.eq(
                PlatformIncomeRecord::getOrderId,
                order.getId()
        );

        incomeWrapper.eq(
                PlatformIncomeRecord::getIncomeStatus,
                PlatformIncomeStatusEnum.RECORDED.getCode()
        );

        incomeWrapper.orderByDesc(
                PlatformIncomeRecord::getId
        );

        incomeWrapper.last("LIMIT 1");

        PlatformIncomeRecord incomeRecord =
                platformIncomeRecordMapper.selectOne(
                        incomeWrapper
                );

        if (incomeRecord != null) {
            result.setPlatformIncomeId(
                    incomeRecord.getId()
            );
        }

        return result;
    }

    private WalletAccount getOrCreateWallet(
            Long runnerId,
            Long schoolId,
            Long campusId,
            Long operatorId) {

        WalletAccount wallet =
                walletAccountMapper.selectByUserId(
                        runnerId
                );

        if (wallet != null) {
            return wallet;
        }

        LocalDateTime now =
                LocalDateTime.now();

        WalletAccount newWallet =
                new WalletAccount();

        newWallet.setSchoolId(
                schoolId
        );

        newWallet.setCampusId(
                campusId
        );

        newWallet.setAccountNo(
                OrderNoGenerator.walletNo()
        );

        newWallet.setUserId(
                runnerId
        );

        newWallet.setAvailableBalance(
                zeroMoney()
        );

        newWallet.setFrozenBalance(
                zeroMoney()
        );

        newWallet.setTotalIncome(
                zeroMoney()
        );

        newWallet.setTotalWithdraw(
                zeroMoney()
        );

        newWallet.setAccountStatus(1);
        newWallet.setVersion(0);

        newWallet.setCreateTime(now);
        newWallet.setUpdateTime(now);

        newWallet.setCreateUser(
                operatorId
        );

        newWallet.setUpdateUser(
                operatorId
        );

        newWallet.setDeleted(0L);

        try {
            int rows =
                    walletAccountMapper.insert(
                            newWallet
                    );

            if (rows != 1
                    || newWallet.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "创建跑腿员钱包失败"
                );
            }

            return newWallet;

        } catch (DuplicateKeyException exception) {

            WalletAccount concurrentWallet =
                    walletAccountMapper
                            .selectByUserId(
                                    runnerId
                            );

            if (concurrentWallet == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "跑腿员钱包并发创建失败，请重试"
                );
            }

            return concurrentWallet;
        }
    }

    private void updateRunnerCompletedStats(
            Long runnerId) {

        if (runnerId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单尚未分配跑腿员，无法更新完成统计"
            );
        }

        LambdaUpdateWrapper<RunnerProfile> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RunnerProfile::getUserId,
                runnerId
        );

        wrapper.setSql(
                "completed_orders = completed_orders + 1"
        );

        wrapper.set(
                RunnerProfile::getUpdateTime,
                LocalDateTime.now()
        );

        int rows =
                runnerProfileMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "跑腿员完成订单统计更新失败"
            );
        }
    }

    // =========================================================
    // 取消申请、状态日志
    // =========================================================

    private OrderCancelRequest findLatestCancelRequest(
            Long orderId) {

        LambdaQueryWrapper<OrderCancelRequest> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OrderCancelRequest::getOrderId,
                orderId
        );

        wrapper.orderByDesc(
                OrderCancelRequest::getId
        );

        wrapper.last("LIMIT 1");

        return orderCancelRequestMapper.selectOne(
                wrapper
        );
    }

    private void saveStatusLog(
            CampusOrder order,
            Integer fromStatus,
            Integer toStatus,
            Integer eventType,
            Integer operatorType,
            Long operatorId,
            String operationDesc,
            String reason) {

        OrderStatusLog log =
                new OrderStatusLog();

        log.setSchoolId(
                order.getSchoolId()
        );

        log.setCampusId(
                order.getCampusId()
        );

        log.setOrderId(
                order.getId()
        );

        log.setOrderNo(
                order.getOrderNo()
        );

        log.setFromStatus(
                fromStatus
        );

        log.setToStatus(
                toStatus
        );

        log.setEventType(
                eventType
        );

        log.setOperatorType(
                operatorType
        );

        log.setOperatorId(
                operatorId == null
                        ? 0L
                        : operatorId
        );

        log.setOperationDesc(
                operationDesc
        );

        log.setReason(
                reason
        );

        log.setCreateTime(
                LocalDateTime.now()
        );

        log.setUpdateTime(
                LocalDateTime.now()
        );

        log.setCreateUser(
                operatorId == null
                        ? 0L
                        : operatorId
        );

        log.setUpdateUser(
                operatorId == null
                        ? 0L
                        : operatorId
        );

        log.setDeleted(0L);

        int rows =
                orderStatusLogMapper.insert(
                        log
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单状态日志保存失败"
            );
        }
    }

    private List<OrderStatusLogVO> listStatusLogsInternal(
            Long orderId) {

        LambdaQueryWrapper<OrderStatusLog> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OrderStatusLog::getOrderId,
                orderId
        );

        wrapper.orderByAsc(
                OrderStatusLog::getCreateTime
        );

        wrapper.orderByAsc(
                OrderStatusLog::getId
        );

        return orderStatusLogMapper
                .selectList(wrapper)
                .stream()
                .map(this::toOrderStatusLogVO)
                .toList();
    }

    // =========================================================
    // 参数规范化与业务校验
    // =========================================================

    private void normalizePageQuery(
            AppOrderPageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {

            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {

            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }
    }

    private void normalizeCreateDTO(
            OrderCreateDTO createDTO) {

        createDTO.setRequestId(
                trimToNull(
                        createDTO.getRequestId()
                )
        );

        createDTO.setPickupAddressDetail(
                trimToNull(
                        createDTO.getPickupAddressDetail()
                )
        );

        createDTO.setPickupCode(
                trimToNull(
                        createDTO.getPickupCode()
                )
        );

        createDTO.setDeliveryAddressDetail(
                trimToNull(
                        createDTO.getDeliveryAddressDetail()
                )
        );

        createDTO.setContactName(
                trimToNull(
                        createDTO.getContactName()
                )
        );

        createDTO.setContactPhone(
                trimToNull(
                        createDTO.getContactPhone()
                )
        );

        createDTO.setItemDescription(
                trimToNull(
                        createDTO.getItemDescription()
                )
        );

        createDTO.setOrderRemark(
                trimToNull(
                        createDTO.getOrderRemark()
                )
        );
    }

    private void validateCreateDTO(
            OrderCreateDTO createDTO) {

        validateRequestId(
                createDTO.getRequestId()
        );

        if (createDTO.getPriceQuoteId() == null
                || createDTO.getPriceQuoteId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "价格报价ID不能为空"
            );
        }

        if (createDTO.getCategoryId() == null
                || createDTO.getCategoryId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类ID不能为空"
            );
        }

        if (createDTO.getPickupLocationId() != null
                && createDTO.getPickupLocationId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取件地点ID不合法"
            );
        }

        if (createDTO.getDeliveryLocationId() == null
                || createDTO.getDeliveryLocationId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "送达地点ID不能为空"
            );
        }

        if (!StringUtils.hasText(
                createDTO.getContactName())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "联系人姓名不能为空"
            );
        }

        if (!StringUtils.hasText(
                createDTO.getContactPhone())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "联系人手机号不能为空"
            );
        }

        if (!StringUtils.hasText(
                createDTO.getItemDescription())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "物品描述不能为空"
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

        if (createDTO.getExpectDeliveryTime() != null
                && createDTO.getExpectDeliveryTime()
                .isBefore(LocalDateTime.now())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "期望送达时间不能早于当前时间"
            );
        }
    }

    private void normalizeCancelDTO(
            UserCancelOrderDTO cancelDTO) {

        String requestId =
                trimToNull(
                        cancelDTO.getRequestId()
                );

        cancelDTO.setRequestId(
                requestId
        );

        validateRequestId(
                requestId
        );

        if (!CancelReasonTypeEnum.isValid(
                cancelDTO.getCancelReasonType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消原因类型不合法"
            );
        }

        cancelDTO.setCancelReason(
                trimToNull(
                        cancelDTO.getCancelReason()
                )
        );

        if (!StringUtils.hasText(
                cancelDTO.getCancelReason())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消原因不能为空"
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

        if (requestId.length() < 8
                || requestId.length() > 64) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度必须在8至64位之间"
            );
        }
    }

    private Category getEnabledCategory(
            Long categoryId,
            Long schoolId,
            Long campusId) {

        if (categoryId == null
                || categoryId <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类ID不合法"
            );
        }

        Category category =
                categoryMapper.selectById(
                        categoryId
                );

        if (category == null
                || isDeleted(
                category.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "分类不存在"
            );
        }

        if (!Integer.valueOf(
                STATUS_ENABLED
        ).equals(
                category.getCategoryStatus()
        )) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类已禁用"
            );
        }

        if (!sameSchoolCampus(
                category.getSchoolId(),
                category.getCampusId(),
                schoolId,
                campusId)) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分类不属于当前校区"
            );
        }

        return category;
    }

    private CampusLocationDict getEnabledLocation(
            Long locationId,
            Long schoolId,
            Long campusId,
            String errorMessage) {

        if (locationId == null
                || locationId <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "地点ID不合法"
            );
        }

        CampusLocationDict location =
                campusLocationDictMapper
                        .selectById(
                                locationId
                        );

        if (location == null
                || isDeleted(
                location.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    errorMessage
            );
        }

        if (!Integer.valueOf(
                STATUS_ENABLED
        ).equals(
                location.getLocationStatus()
        )) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    errorMessage
            );
        }

        if (!sameSchoolCampus(
                location.getSchoolId(),
                location.getCampusId(),
                schoolId,
                campusId)) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "地点不属于当前校区"
            );
        }

        return location;
    }

    private void validateOrderAmount(
            BigDecimal orderAmount,
            Category category) {

        if (orderAmount == null
                || orderAmount.compareTo(
                BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单金额必须大于0"
            );
        }

        if (category.getMinFee() != null
                && orderAmount.compareTo(
                category.getMinFee()) < 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单金额不能低于分类最低跑腿费"
            );
        }

        if (category.getMaxFee() != null
                && orderAmount.compareTo(
                category.getMaxFee()) > 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单金额不能高于分类最高跑腿费"
            );
        }
    }

    private BigDecimal calculatePlatformCommission(
            BigDecimal orderAmount,
            BigDecimal commissionRate) {

        return orderAmount
                .multiply(commissionRate)
                .setScale(
                        2,
                        RoundingMode.HALF_UP
                );
    }

    // =========================================================
    // 登录、订单与权限校验
    // =========================================================

    private CampusOrder getExistingOrder(
            Long orderId) {

        if (orderId == null
                || orderId <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单ID不合法"
            );
        }

        CampusOrder order =
                campusOrderMapper.selectById(
                        orderId
                );

        if (order == null
                || isDeleted(
                order.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "订单不存在"
            );
        }

        return order;
    }

    private void checkOrderOwner(
            CampusOrder order,
            Long userId) {

        if (!userId.equals(
                order.getUserId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限操作该订单"
            );
        }
    }

    private void checkAppCanViewOrder(
            CampusOrder order,
            Long userId) {

        boolean isOwner =
                userId.equals(
                        order.getUserId()
                );

        boolean isRunner =
                order.getRunnerId() != null
                        && userId.equals(
                        order.getRunnerId()
                );

        if (!isOwner && !isRunner) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限查看该订单"
            );
        }
    }

    private Long getCurrentAppUserId() {
        Object loginId =
                StpKit.APP.getLoginId();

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
                    "登录身份不合法"
            );
        }
    }

    private SysUser getEnabledAppUser(
            Long userId) {

        SysUser user =
                sysUserMapper.selectById(
                        userId
                );

        if (user == null
                || isDeleted(
                user.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_NOT_FOUND,
                    "用户不存在"
            );
        }

        if (!UserStatusEnum.ENABLED
                .getCode()
                .equals(user.getUserStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_DISABLED,
                    "用户已被禁用"
            );
        }

        return user;
    }

    private Integer requireOrderVersion(
            CampusOrder order) {

        if (order.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单版本号不能为空"
            );
        }

        return order.getVersion();
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private OrderCreateVO toOrderCreateVO(
            CampusOrder order) {

        return OrderCreateVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .userId(order.getUserId())
                .orderAmount(order.getOrderAmount())
                .platformCommissionAmount(
                        order.getPlatformCommissionAmount()
                )
                .runnerIncomeAmount(
                        order.getRunnerIncomeAmount()
                )
                .orderStatus(order.getOrderStatus())
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .payStatus(order.getPayStatus())
                .payStatusText(
                        payStatusText(
                                order.getPayStatus()
                        )
                )
                .createTime(order.getCreateTime())
                .build();
    }

    private OrderPageVO toOrderPageVO(
            CampusOrder order) {

        return OrderPageVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .userId(order.getUserId())
                .runnerId(order.getRunnerId())
                .categoryId(order.getCategoryId())
                .categoryCode(order.getCategoryCode())
                .categoryName(order.getCategoryName())
                .pickupLocationName(
                        order.getPickupLocationName()
                )
                .deliveryLocationName(
                        order.getDeliveryLocationName()
                )
                .deliveryAddressDetail(
                        order.getDeliveryAddressDetail()
                )
                .contactName(order.getContactName())
                .contactPhone(order.getContactPhone())
                .orderAmount(order.getOrderAmount())
                .runnerIncomeAmount(
                        order.getRunnerIncomeAmount()
                )
                .orderStatus(order.getOrderStatus())
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .payStatus(order.getPayStatus())
                .payStatusText(
                        payStatusText(
                                order.getPayStatus()
                        )
                )
                .fundStatus(order.getFundStatus())
                .fundStatusText(
                        fundStatusText(
                                order.getFundStatus()
                        )
                )
                .expectDeliveryTime(
                        order.getExpectDeliveryTime()
                )
                .createTime(order.getCreateTime())
                .payTime(order.getPayTime())
                .acceptTime(order.getAcceptTime())
                .completeTime(order.getCompleteTime())
                .cancelTime(order.getCancelTime())
                .build();
    }

    private OrderDetailVO toOrderDetailVO(
            CampusOrder order,
            List<OrderStatusLogVO> logs) {

        return OrderDetailVO.builder()
                .orderId(order.getId())
                .schoolId(order.getSchoolId())
                .campusId(order.getCampusId())
                .orderNo(order.getOrderNo())
                .requestId(order.getRequestId())
                .userId(order.getUserId())
                .runnerId(order.getRunnerId())
                .categoryId(order.getCategoryId())
                .categoryCode(order.getCategoryCode())
                .categoryName(order.getCategoryName())
                .pickupLocationId(
                        order.getPickupLocationId()
                )
                .pickupLocationName(
                        order.getPickupLocationName()
                )
                .pickupAddressDetail(
                        order.getPickupAddressDetail()
                )
                .pickupCodeMasked(
                        maskPickupCodeForView(
                                order.getPickupCodeCipher()
                        )
                )
                .deliveryLocationId(
                        order.getDeliveryLocationId()
                )
                .deliveryLocationName(
                        order.getDeliveryLocationName()
                )
                .deliveryAddressDetail(
                        order.getDeliveryAddressDetail()
                )
                .contactName(order.getContactName())
                .contactPhone(order.getContactPhone())
                .itemDescription(
                        order.getItemDescription()
                )
                .orderRemark(order.getOrderRemark())
                .orderAmount(order.getOrderAmount())
                .commissionRateSnapshot(
                        order.getCommissionRateSnapshot()
                )
                .platformCommissionAmount(
                        order.getPlatformCommissionAmount()
                )
                .runnerIncomeAmount(
                        order.getRunnerIncomeAmount()
                )
                .orderStatus(order.getOrderStatus())
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .payStatus(order.getPayStatus())
                .payStatusText(
                        payStatusText(
                                order.getPayStatus()
                        )
                )
                .fundStatus(order.getFundStatus())
                .fundStatusText(
                        fundStatusText(
                                order.getFundStatus()
                        )
                )
                .expectDeliveryTime(
                        order.getExpectDeliveryTime()
                )
                .createTime(order.getCreateTime())
                .updateTime(order.getUpdateTime())
                .payTime(order.getPayTime())
                .acceptTime(order.getAcceptTime())
                .pickupTime(order.getPickupTime())
                .deliveryStartTime(
                        order.getDeliveryStartTime()
                )
                .deliveredTime(
                        order.getDeliveredTime()
                )
                .completeTime(order.getCompleteTime())
                .cancelTime(order.getCancelTime())
                .cancelReason(order.getCancelReason())
                .closeReason(order.getCloseReason())
                .statusLogs(logs)
                .build();
    }

    private MockPayVO toMockPayVO(
            CampusOrder order,
            PaymentRecord payment) {

        return MockPayVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .paymentId(payment.getId())
                .payNo(payment.getPayNo())
                .payAmount(payment.getPayAmount())
                .orderStatus(order.getOrderStatus())
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .payStatus(order.getPayStatus())
                .payStatusText(
                        payStatusText(
                                order.getPayStatus()
                        )
                )
                .fundStatus(order.getFundStatus())
                .fundStatusText(
                        fundStatusText(
                                order.getFundStatus()
                        )
                )
                .payTime(payment.getPayTime())
                .build();
    }

    private CancelOrderVO toCancelOrderVO(
            CampusOrder order,
            OrderCancelRequest cancelRequest,
            RefundRecord refundRecord) {

        return CancelOrderVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .cancelRequestId(
                        cancelRequest == null
                                ? null
                                : cancelRequest.getId()
                )
                .cancelNo(
                        cancelRequest == null
                                ? null
                                : cancelRequest.getCancelNo()
                )
                .orderStatus(order.getOrderStatus())
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .payStatus(order.getPayStatus())
                .payStatusText(
                        payStatusText(
                                order.getPayStatus()
                        )
                )
                .fundStatus(order.getFundStatus())
                .fundStatusText(
                        fundStatusText(
                                order.getFundStatus()
                        )
                )
                .refunded(
                        refundRecord != null
                )
                .refundId(
                        refundRecord == null
                                ? null
                                : refundRecord.getId()
                )
                .refundNo(
                        refundRecord == null
                                ? null
                                : refundRecord.getRefundNo()
                )
                .refundAmount(
                        refundRecord == null
                                ? null
                                : refundRecord.getRefundAmount()
                )
                .cancelTime(order.getCancelTime())
                .build();
    }

    private ConfirmOrderVO toConfirmOrderVO(
            CampusOrder order,
            SettlementResult settlementResult) {

        return ConfirmOrderVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .runnerId(order.getRunnerId())
                .orderAmount(order.getOrderAmount())
                .platformCommissionAmount(
                        order.getPlatformCommissionAmount()
                )
                .runnerIncomeAmount(
                        order.getRunnerIncomeAmount()
                )
                .orderStatus(order.getOrderStatus())
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .fundStatus(order.getFundStatus())
                .fundStatusText(
                        fundStatusText(
                                order.getFundStatus()
                        )
                )
                .walletFlowId(
                        settlementResult == null
                                ? null
                                : settlementResult
                                .getWalletFlowId()
                )
                .platformIncomeId(
                        settlementResult == null
                                ? null
                                : settlementResult
                                .getPlatformIncomeId()
                )
                .completeTime(order.getCompleteTime())
                .build();
    }

    private OrderStatusLogVO toOrderStatusLogVO(
            OrderStatusLog log) {

        return OrderStatusLogVO.builder()
                .logId(log.getId())
                .orderId(log.getOrderId())
                .orderNo(log.getOrderNo())
                .fromStatus(log.getFromStatus())
                .fromStatusText(
                        orderStatusText(
                                log.getFromStatus()
                        )
                )
                .toStatus(log.getToStatus())
                .toStatusText(
                        orderStatusText(
                                log.getToStatus()
                        )
                )
                .eventType(log.getEventType())
                .eventTypeText(
                        eventTypeText(
                                log.getEventType()
                        )
                )
                .operatorType(log.getOperatorType())
                .operatorTypeText(
                        operatorTypeText(
                                log.getOperatorType()
                        )
                )
                .operatorId(log.getOperatorId())
                .operationDesc(log.getOperationDesc())
                .reason(log.getReason())
                .createTime(log.getCreateTime())
                .build();
    }

    // =========================================================
    // 文本、金额和通用工具
    // =========================================================

    private String orderStatusText(
            Integer status) {

        if (status == null) {
            return "-";
        }

        for (OrderStatusEnum item
                : OrderStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String payStatusText(
            Integer status) {

        if (status == null) {
            return "-";
        }

        for (OrderPayStatusEnum item
                : OrderPayStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String fundStatusText(
            Integer status) {

        if (status == null) {
            return "-";
        }

        for (OrderFundStatusEnum item
                : OrderFundStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String eventTypeText(
            Integer eventType) {

        if (eventType == null) {
            return "-";
        }

        for (OrderEventTypeEnum item
                : OrderEventTypeEnum.values()) {

            if (item.getCode().equals(eventType)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String operatorTypeText(
            Integer operatorType) {

        if (operatorType == null) {
            return "-";
        }

        for (OrderOperatorTypeEnum item
                : OrderOperatorTypeEnum.values()) {

            if (item.getCode().equals(operatorType)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String maskPickupCodeForStorage(
            String pickupCode) {

        if (!StringUtils.hasText(pickupCode)) {
            return null;
        }

        /*
         * 当前仍按你的现有实现保存。
         * 真正上线应使用加密服务，而不是明文存储。
         */
        return pickupCode.trim();
    }

    private String maskPickupCodeForView(
            String pickupCodeCipher) {

        if (!StringUtils.hasText(
                pickupCodeCipher)) {

            return null;
        }

        String value =
                pickupCodeCipher.trim();

        if (value.length() <= 2) {
            return "**";
        }

        return "***"
                + value.substring(
                value.length() - 2
        );
    }

    private boolean sameSchoolCampus(
            Long leftSchoolId,
            Long leftCampusId,
            Long rightSchoolId,
            Long rightCampusId) {

        return defaultIfNull(
                leftSchoolId,
                1L
        ).equals(
                defaultIfNull(
                        rightSchoolId,
                        1L
                )
        )
                && defaultIfNull(
                leftCampusId,
                1L
        ).equals(
                defaultIfNull(
                        rightCampusId,
                        1L
                )
        );
    }

    private Long defaultIfNull(
            Long value,
            Long defaultValue) {

        return value == null
                ? defaultValue
                : value;
    }

    private BigDecimal safeMoney(
            BigDecimal value) {

        return value == null
                ? zeroMoney()
                : value.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    private BigDecimal zeroMoney() {
        return BigDecimal.ZERO.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    private boolean isZeroMoney(
            BigDecimal value) {

        return value != null
                && value.compareTo(
                BigDecimal.ZERO) == 0;
    }

    private boolean moneyEquals(
            BigDecimal left,
            BigDecimal right) {

        if (left == null || right == null) {
            return false;
        }

        return left.setScale(
                        2,
                        RoundingMode.HALF_UP
                )
                .compareTo(
                        right.setScale(
                                2,
                                RoundingMode.HALF_UP
                        )
                ) == 0;
    }

    private BigDecimal normalizeMoney(
            BigDecimal value) {

        return value == null
                ? null
                : value.setScale(
                2,
                RoundingMode.HALF_UP
        );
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
                && !Long.valueOf(0L)
                .equals(deleted);
    }

    private String buildRequestHash(
            Map<String, Object> requestParams) {

        try {
            String canonicalJson =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(
                                    requestParams
                            )
                    );

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] hashBytes =
                    digest.digest(
                            canonicalJson.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat
                    .of()
                    .formatHex(hashBytes);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    @Data
    private static class SettlementResult {

        private Long walletFlowId;

        private Long platformIncomeId;
    }
    /**
     * 获取可用于创建订单的报价。
     */
    private PriceQuote getUsablePriceQuote(
            Long priceQuoteId,
            Long userId) {

        if (priceQuoteId == null || priceQuoteId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "价格报价ID不能为空"
            );
        }

        PriceQuote quote =
                priceQuoteMapper.selectById(
                        priceQuoteId
                );

        if (quote == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_NOT_FOUND
            );
        }

        if (!Objects.equals(
                quote.getUserId(),
                userId)) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_FORBIDDEN
            );
        }

        if (!PriceQuoteStatusEnum.VALID
                .getCode()
                .equals(quote.getStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_STATUS_NOT_ALLOWED,
                    "报价不是有效状态，不能创建订单"
            );
        }

        if (quote.getExpiresAt() == null
                || quote.getExpiresAt()
                .isBefore(LocalDateTime.now())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_EXPIRED
            );
        }

        if (quote.getUsedOrderId() != null) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_STATUS_NOT_ALLOWED,
                    "报价已被订单使用"
            );
        }

        if (quote.getTotalAmount() == null
                || quote.getTotalAmount()
                .compareTo(BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICING_CALCULATION_FAILED,
                    "报价金额不合法"
            );
        }

        return quote;
    }

    /**
     * 校验报价信息和订单信息是否一致。
     */
    private void validateQuoteMatchesOrder(
            PriceQuote quote,
            OrderCreateDTO createDTO) {

        if (!Objects.equals(
                quote.getCategoryId(),
                createDTO.getCategoryId())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_INPUT_NOT_MATCH_ORDER,
                    "报价分类与订单分类不一致"
            );
        }

        if (!Objects.equals(
                quote.getPickupLocationId(),
                createDTO.getPickupLocationId())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_INPUT_NOT_MATCH_ORDER,
                    "报价取件地点与订单取件地点不一致"
            );
        }

        if (!Objects.equals(
                quote.getDeliveryLocationId(),
                createDTO.getDeliveryLocationId())) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_INPUT_NOT_MATCH_ORDER,
                    "报价送达地点与订单送达地点不一致"
            );
        }

        if (createDTO.getWeightKg() != null
                && quote.getWeightKg() != null
                && normalizeWeight(createDTO.getWeightKg())
                .compareTo(
                        normalizeWeight(quote.getWeightKg())
                ) != 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_INPUT_NOT_MATCH_ORDER,
                    "报价重量与订单重量不一致"
            );
        }
    }

    /**
     * 将报价标记为已使用。
     *
     * 使用条件更新，防止同一个报价被并发创建两个订单。
     */
    private void markPriceQuoteUsed(
            PriceQuote quote,
            CampusOrder order,
            Long userId,
            LocalDateTime now) {

        if (quote.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "报价版本号不能为空"
            );
        }

        LambdaUpdateWrapper<PriceQuote> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                PriceQuote::getId,
                quote.getId()
        );

        wrapper.eq(
                PriceQuote::getUserId,
                userId
        );

        wrapper.eq(
                PriceQuote::getStatus,
                PriceQuoteStatusEnum.VALID.getCode()
        );

        wrapper.eq(
                PriceQuote::getVersion,
                quote.getVersion()
        );

        wrapper.isNull(
                PriceQuote::getUsedOrderId
        );

        wrapper.gt(
                PriceQuote::getExpiresAt,
                now
        );

        wrapper.set(
                PriceQuote::getStatus,
                PriceQuoteStatusEnum.USED.getCode()
        );

        wrapper.set(
                PriceQuote::getUsedOrderId,
                order.getId()
        );

        wrapper.set(
                PriceQuote::getUpdateTime,
                now
        );

        wrapper.set(
                PriceQuote::getUpdateUser,
                userId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                priceQuoteMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PRICE_QUOTE_CONCURRENT_CHANGED,
                    "报价已过期或已被使用，请重新获取报价"
            );
        }
    }

    /**
     * 标准化重量。
     */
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
}