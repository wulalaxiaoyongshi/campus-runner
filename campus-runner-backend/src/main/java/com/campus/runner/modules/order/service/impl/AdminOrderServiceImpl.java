package com.campus.runner.modules.order.service.impl;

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
import com.campus.runner.modules.dispatch.service.DispatchRecommendationLifecycleService;
import com.campus.runner.modules.eta.service.EtaFeedbackService;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.dto.*;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.entity.OrderStatusLog;
import com.campus.runner.modules.order.entity.PlatformIncomeRecord;
import com.campus.runner.modules.order.enums.*;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.order.mapper.OrderStatusLogMapper;
import com.campus.runner.modules.order.mapper.PlatformIncomeRecordMapper;
import com.campus.runner.modules.order.service.AdminOrderService;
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
 * 后台订单服务实现。
 * 覆盖后台 7 个接口：
 * 1. 分页查询订单
 * 2. 查询订单详情
 * 3. 查询订单状态日志
 * 4. 管理员介入订单
 * 5. 管理员强制取消订单
 * 6. 管理员强制完成订单
 * 7. 管理员关闭订单
 * @author cjy
 */
@Service
@RequiredArgsConstructor
public class AdminOrderServiceImpl implements AdminOrderService {

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private final CampusOrderMapper campusOrderMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final RefundRecordMapper refundRecordMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final WalletFlowMapper walletFlowMapper;
    private final PlatformIncomeRecordMapper platformIncomeRecordMapper;
    private final AdminUserMapper adminUserMapper;
    private final ObjectMapper objectMapper;
    private final IdempotentService idempotentService;
    /**
     * ETA 反馈闭环服务。
     *
     * 管理员强制完成订单时，
     * 如果订单还没有 deliveredTime，
     * 就用强制完成时间作为实际送达时间，
     * 回填 eta_prediction.actual_delivery_at 和 absolute_error_minutes。
     */
    private final EtaFeedbackService etaFeedbackService;
    /**
     * P08 推荐生命周期联动服务。
     *
     * 用于管理员强制取消、强制完成、关闭订单后，
     * 同步让推荐记录过期，并清理 Redis 推荐缓存、候选缓存、派单锁。
     */
    private final DispatchRecommendationLifecycleService dispatchRecommendationLifecycleService;
    /**
     * 管理员强制取消的幂等键前缀。
     */
    private static final String ADMIN_FORCE_CANCEL_KEY_PREFIX =
            "ADMIN_ORDER:FORCE_CANCEL:";

    /**
     * 管理员强制取消操作标识。
     */
    private static final String ADMIN_FORCE_CANCEL_OPERATION =
            "ADMIN_FORCE_CANCEL";
    /**
     * 管理员强制完成的幂等键前缀。
     */
    private static final String ADMIN_FORCE_COMPLETE_KEY_PREFIX =
            "ADMIN_ORDER:FORCE_COMPLETE:";

    /**
     * 管理员强制完成操作标识。
     */
    private static final String ADMIN_FORCE_COMPLETE_OPERATION =
            "ADMIN_FORCE_COMPLETE";

    /**
     * 管理员关闭订单的幂等键前缀。
     */
    private static final String ADMIN_CLOSE_KEY_PREFIX =
            "ADMIN_ORDER:CLOSE:";

    /**
     * 管理员关闭订单操作标识。
     */
    private static final String ADMIN_CLOSE_OPERATION =
            "ADMIN_CLOSE";

    @Override
    public PageResult<AdminOrderPageVO> pageOrders(AdminOrderPageQueryDTO queryDTO) {
        getCurrentEnabledAdmin();

        normalizePageQuery(queryDTO);

        LambdaQueryWrapper<CampusOrder> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(CampusOrder::getOrderNo, queryDTO.getOrderNo().trim());
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(CampusOrder::getUserId, queryDTO.getUserId());
        }

        if (queryDTO.getRunnerId() != null) {
            wrapper.eq(CampusOrder::getRunnerId, queryDTO.getRunnerId());
        }

        if (queryDTO.getCategoryId() != null) {
            wrapper.eq(CampusOrder::getCategoryId, queryDTO.getCategoryId());
        }

        if (queryDTO.getOrderStatus() != null) {
            if (!OrderStatusEnum.isValid(queryDTO.getOrderStatus())) {
                throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "订单状态不合法");
            }
            wrapper.eq(CampusOrder::getOrderStatus, queryDTO.getOrderStatus());
        }

        if (queryDTO.getPayStatus() != null) {
            wrapper.eq(CampusOrder::getPayStatus, queryDTO.getPayStatus());
        }

        if (queryDTO.getFundStatus() != null) {
            wrapper.eq(CampusOrder::getFundStatus, queryDTO.getFundStatus());
        }

        if (StringUtils.hasText(queryDTO.getContactPhone())) {
            wrapper.like(CampusOrder::getContactPhone, queryDTO.getContactPhone().trim());
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(CampusOrder::getCreateTime, queryDTO.getBeginTime());
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(CampusOrder::getCreateTime, queryDTO.getEndTime());
        }

        wrapper.orderByDesc(CampusOrder::getCreateTime);
        wrapper.orderByDesc(CampusOrder::getId);

        IPage<CampusOrder> page = campusOrderMapper.selectPage(
                new Page<>(queryDTO.getPageNo(), queryDTO.getPageSize()),
                wrapper
        );

        List<AdminOrderPageVO> records = page.getRecords()
                .stream()
                .map(this::toAdminOrderPageVO)
                .toList();

        return PageResult.of(records, page.getTotal(), queryDTO.getPageNo(), queryDTO.getPageSize());
    }

    @Override
    public OrderAdminDetailVO getOrderDetail(Long orderId) {
        getCurrentEnabledAdmin();

        CampusOrder order = getExistingOrder(orderId);

        List<OrderStatusLogVO> logs = listStatusLogsInternal(order.getId());
        List<PaymentBriefVO> payments = listPaymentBriefs(order.getId());
        List<RefundBriefVO> refunds = listRefundBriefs(order.getId());

        OrderDetailVO detailVO = toOrderDetailVO(order, logs);

        return OrderAdminDetailVO.builder()
                .order(detailVO)
                .payments(payments)
                .refunds(refunds)
                .statusLogs(logs)
                .build();
    }

    @Override
    public List<OrderStatusLogVO> listStatusLogs(Long orderId) {
        getCurrentEnabledAdmin();

        CampusOrder order = getExistingOrder(orderId);

        return listStatusLogsInternal(order.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminOrderOperationVO interveneOrder(Long orderId, AdminInterveneOrderDTO interveneDTO) {
        AdminUser adminUser = getCurrentEnabledAdmin();

        String requestId =
                trimToNull(interveneDTO.getRequestId());

        validateRequestId(requestId);

        String reason = trimToNull(interveneDTO.getReason());
        if (!StringUtils.hasText(reason)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "介入原因不能为空");
        }

        CampusOrder order = getExistingOrder(orderId);

        //加上业务前缀后，不同接口的键更清楚
        String idempotentKey =
                "ADMIN_ORDER:INTERVENE:" + requestId;
        //通过参数生成一个64位十六进制字符串的摘要
        String requestHash = buildRequestHash(
                Map.of(
                        "operationType", "ADMIN_INTERVENE",
                        "orderId", orderId,
                        "operatorId", adminUser.getId(),
                        "reason", reason
                )
        );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum.ADMIN_FORCE_PROCESS.getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                adminUser.getId(),
                AdminOrderOperationVO.class,
                () -> doInterveneOrder(
                        order,
                        adminUser,
                        reason
                )
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminOrderOperationVO forceCancelOrder(
            Long orderId,
            AdminForceCancelOrderDTO cancelDTO) {

        /*
         * 1. 获取并校验当前管理员。
         */
        AdminUser adminUser = getCurrentEnabledAdmin();

        /*
         * 2. 规范化并校验 requestId。
         */
        String requestId =
                trimToNull(cancelDTO.getRequestId());

        validateRequestId(requestId);

        /*
         * 3. 规范化并校验取消原因。
         */
        String reason =
                trimToNull(cancelDTO.getCancelReason());

        if (!StringUtils.hasText(reason)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "强制取消原因不能为空"
            );
        }

        /*
         * null 按照 false 处理。
         */
        boolean refundFlag =
                Boolean.TRUE.equals(cancelDTO.getRefundFlag());

        /*
         * 4. 查询当前订单。
         */
        CampusOrder order = getExistingOrder(orderId);

        /*
         * 5. 生成幂等键。
         */
        String idempotentKey =
                ADMIN_FORCE_CANCEL_KEY_PREFIX + requestId;

        /*
         * 6. 根据真正参与业务处理的参数生成请求摘要。
         *
         * 相同 requestId，但是取消原因或退款标志不同，
         * requestHash 就会不同，后端会拒绝该请求。
         */
        String requestHash = buildRequestHash(
                Map.of(
                        "operationType",
                        ADMIN_FORCE_CANCEL_OPERATION,

                        "orderId",
                        order.getId(),

                        "operatorId",
                        adminUser.getId(),

                        "cancelReason",
                        reason,

                        "refundFlag",
                        refundFlag
                )
        );

        /*
         * 7. 通过通用幂等服务执行强制取消。
         *
         * 相同 requestId 重试：
         * 不再重复取消和退款，直接返回第一次结果。
         */
        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .ADMIN_FORCE_PROCESS
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                adminUser.getId(),
                AdminOrderOperationVO.class,
                () -> doForceCancelOrder(
                        order,
                        adminUser,
                        requestId,
                        reason,
                        refundFlag
                )
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminOrderOperationVO forceCompleteOrder(
            Long orderId,
            AdminForceCompleteOrderDTO completeDTO) {

        /*
         * 1. 校验管理员。
         */
        AdminUser adminUser = getCurrentEnabledAdmin();

        /*
         * 2. 规范化并校验 requestId。
         */
        String requestId =
                trimToNull(completeDTO.getRequestId());

        validateRequestId(requestId);

        /*
         * 3. 规范化并校验强制完成原因。
         */
        String reason =
                trimToNull(completeDTO.getCompleteReason());

        if (!StringUtils.hasText(reason)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "强制完成原因不能为空"
            );
        }

        /*
         * 4. 查询订单。
         */
        CampusOrder order = getExistingOrder(orderId);

        /*
         * 5. 生成幂等键。
         */
        String idempotentKey =
                ADMIN_FORCE_COMPLETE_KEY_PREFIX + requestId;

        /*
         * 6. 生成请求参数摘要。
         *
         * 不要把订单状态或版本号放进摘要。
         * 重试时订单状态可能已经发生变化，但仍属于同一请求。
         */
        String requestHash = buildRequestHash(
                Map.of(
                        "operationType",
                        ADMIN_FORCE_COMPLETE_OPERATION,

                        "orderId",
                        order.getId(),

                        "operatorId",
                        adminUser.getId(),

                        "completeReason",
                        reason
                )
        );

        /*
         * 7. 通过统一幂等服务执行。
         */
        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .ADMIN_FORCE_PROCESS
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                adminUser.getId(),
                AdminOrderOperationVO.class,
                () -> doForceCompleteOrder(
                        order,
                        adminUser,
                        reason
                )
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminOrderOperationVO closeOrder(
            Long orderId,
            AdminCloseOrderDTO closeDTO) {

        /*
         * 1. 校验管理员。
         */
        AdminUser adminUser = getCurrentEnabledAdmin();

        /*
         * 2. 规范化并校验 requestId。
         */
        String requestId =
                trimToNull(closeDTO.getRequestId());

        validateRequestId(requestId);

        /*
         * 3. 规范化并校验关闭原因。
         */
        String reason =
                trimToNull(closeDTO.getCloseReason());

        if (!StringUtils.hasText(reason)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "关闭原因不能为空"
            );
        }

        /*
         * 4. 查询订单。
         */
        CampusOrder order = getExistingOrder(orderId);

        /*
         * 5. 生成幂等键。
         */
        String idempotentKey =
                ADMIN_CLOSE_KEY_PREFIX + requestId;

        /*
         * 6. 生成请求摘要。
         */
        String requestHash = buildRequestHash(
                Map.of(
                        "operationType",
                        ADMIN_CLOSE_OPERATION,

                        "orderId",
                        order.getId(),

                        "operatorId",
                        adminUser.getId(),

                        "closeReason",
                        reason
                )
        );

        /*
         * 7. 通过统一幂等服务执行。
         */
        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .ADMIN_FORCE_PROCESS
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                adminUser.getId(),
                AdminOrderOperationVO.class,
                () -> doCloseOrder(
                        order,
                        adminUser,
                        reason
                )
        );
    }

    private void normalizePageQuery(AdminOrderPageQueryDTO queryDTO) {
        if (queryDTO.getPageNo() == null || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }

        queryDTO.setOrderNo(trimToNull(queryDTO.getOrderNo()));
        queryDTO.setContactPhone(trimToNull(queryDTO.getContactPhone()));
    }

    private AdminUser getCurrentEnabledAdmin() {
        Object loginId = StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED, "未登录或登录已失效");
        }

        Long adminId = Long.valueOf(loginId.toString());

        AdminUser adminUser = adminUserMapper.selectById(adminId);

        if (adminUser == null || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员不存在");
        }

        if (!ADMIN_STATUS_ENABLED.equals(adminUser.getAdminStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员账号已禁用");
        }

        return adminUser;
    }

    private CampusOrder getExistingOrder(Long orderId) {
        if (orderId == null || orderId <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "订单ID不合法");
        }

        CampusOrder order = campusOrderMapper.selectById(orderId);

        if (order == null || isDeleted(order.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "订单不存在");
        }

        return order;
    }

    private void validateRequestId(String requestId) {
        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "requestId 不能为空");
        }

        if (requestId.length() > 64) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "requestId 长度不能超过64位");
        }
    }

    /**
     * 创建模拟退款记录。
     * 注意：
     * 该方法只模拟退款成功，不会真正调用支付渠道退钱。
     */
    private RefundRecord createMockRefund(
            CampusOrder order,
            Long adminId,
            String requestId,
            String reason) {

        /*
         * 1. 已经存在成功退款时直接返回。
         */
        RefundRecord existingRefund =
                findSuccessRefund(order.getId());

        if (existingRefund != null) {
            return existingRefund;
        }

        /*
         * 2. 已支付订单必须能够找到成功支付流水。
         */
        PaymentRecord payment =
                findSuccessPayment(order.getId());

        if (payment == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "未找到成功支付记录，无法退款"
            );
        }

        if (order.getOrderAmount() == null
                || order.getOrderAmount()
                .compareTo(BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单退款金额不合法"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        RefundRecord refund = new RefundRecord();

        refund.setSchoolId(order.getSchoolId());
        refund.setCampusId(order.getCampusId());

        refund.setRefundNo(
                OrderNoGenerator.refundNo()
        );

        refund.setOutRefundNo(
                OrderNoGenerator.outRefundNo(
                        order.getOrderNo()
                )
        );

        refund.setOrderId(order.getId());
        refund.setOrderNo(order.getOrderNo());

        refund.setPaymentId(payment.getId());
        refund.setPayNo(payment.getPayNo());

        refund.setUserId(order.getUserId());

        /*
         * 模拟退款渠道。
         */
        refund.setRefundChannel(
                RefundChannelEnum.MOCK.getCode()
        );

        /*
         * 当前为全额退款。
         */
        refund.setRefundAmount(
                order.getOrderAmount()
        );

        /*
         * 模拟退款直接设置为成功。
         */
        refund.setRefundStatus(
                RefundStatusEnum.SUCCESS.getCode()
        );

        refund.setRefundReason(reason);
        refund.setRequestId(requestId);

        /*
         * 用订单号作为同一订单成功退款的业务标识。
         */
        refund.setSuccessKey(
                order.getOrderNo()
        );

        refund.setTransactionRefundId(
                "MOCK-REFUND-" + order.getOrderNo()
        );

        refund.setNotifyStatus(0);
        refund.setNotifyCount(0);

        refund.setRefundTime(now);
        refund.setCreateTime(now);
        refund.setUpdateTime(now);

        refund.setCreateUser(adminId);
        refund.setUpdateUser(adminId);
        refund.setDeleted(0L);

        int rows = refundRecordMapper.insert(refund);

        if (rows != 1 || refund.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "退款流水保存失败"
            );
        }

        return refund;
    }

    private PaymentRecord findSuccessPayment(Long orderId) {
        LambdaQueryWrapper<PaymentRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PaymentRecord::getOrderId, orderId);
        wrapper.eq(PaymentRecord::getPayStatus, PaymentStatusEnum.SUCCESS.getCode());
        wrapper.orderByDesc(PaymentRecord::getId);
        wrapper.last("LIMIT 1");
        return paymentRecordMapper.selectOne(wrapper);
    }

    private RefundRecord findSuccessRefund(Long orderId) {
        LambdaQueryWrapper<RefundRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RefundRecord::getOrderId, orderId);
        wrapper.eq(RefundRecord::getRefundStatus, RefundStatusEnum.SUCCESS.getCode());
        wrapper.orderByDesc(RefundRecord::getId);
        wrapper.last("LIMIT 1");
        return refundRecordMapper.selectOne(wrapper);
    }

    private SettlementResult settleOrder(CampusOrder order, Long operatorId) {
        SettlementResult existing =
                findExistingSettlement(order);

        boolean walletFlowExists =
                existing.getWalletFlowId() != null;

        boolean platformIncomeExists =
                existing.getPlatformIncomeId() != null;

        /*
         * 两份结算记录都存在，才算完整结算。
         */
        if (walletFlowExists && platformIncomeExists) {
            return existing;
        }

        /*
         * 只存在其中一份，说明发生了数据不一致。
         */
        if (walletFlowExists || platformIncomeExists) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单结算数据不完整，请人工检查"
            );
        }

        SettlementResult result = new SettlementResult();

        if (order.getRunnerId() == null) {
            return result;
        }

        WalletAccount wallet = getOrCreateWallet(
                order.getRunnerId(),
                order.getSchoolId(),
                order.getCampusId(),
                operatorId
        );

        BigDecimal availableBefore = safeMoney(wallet.getAvailableBalance());
        BigDecimal frozenBefore = safeMoney(wallet.getFrozenBalance());
        BigDecimal availableAfter = availableBefore.add(safeMoney(order.getRunnerIncomeAmount()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalIncomeAfter = safeMoney(wallet.getTotalIncome())
                .add(safeMoney(order.getRunnerIncomeAmount()))
                .setScale(2, RoundingMode.HALF_UP);

        LambdaUpdateWrapper<WalletAccount> walletWrapper = new LambdaUpdateWrapper<>();
        walletWrapper.eq(WalletAccount::getId, wallet.getId());
        walletWrapper.eq(WalletAccount::getVersion, wallet.getVersion());
        walletWrapper.set(WalletAccount::getAvailableBalance, availableAfter);
        walletWrapper.set(WalletAccount::getTotalIncome, totalIncomeAfter);
        walletWrapper.set(WalletAccount::getUpdateUser, operatorId);
        walletWrapper.setSql("version = version + 1");

        int walletRows = walletAccountMapper.update(null, walletWrapper);
        if (walletRows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "跑腿员钱包入账失败");
        }

        WalletFlow walletFlow = new WalletFlow();
        walletFlow.setSchoolId(order.getSchoolId());
        walletFlow.setCampusId(order.getCampusId());
        walletFlow.setFlowNo(OrderNoGenerator.walletFlowNo());
        walletFlow.setWalletId(wallet.getId());
        walletFlow.setUserId(order.getRunnerId());
        walletFlow.setRelatedOrderId(order.getId());
        walletFlow.setRelatedOrderNo(order.getOrderNo());
        walletFlow.setRelatedWithdrawId(null);
        walletFlow.setBizNo(order.getOrderNo());
        walletFlow.setIdempotentKey("ORDER_SETTLE:" + order.getOrderNo());
        walletFlow.setFlowType(WalletFlowTypeEnum.ORDER_INCOME.getCode());
        walletFlow.setDirection(WalletFlowDirectionEnum.INCOME.getCode());
        walletFlow.setAmount(safeMoney(order.getRunnerIncomeAmount()));
        walletFlow.setAvailableBefore(availableBefore);
        walletFlow.setAvailableAfter(availableAfter);
        walletFlow.setFrozenBefore(frozenBefore);
        walletFlow.setFrozenAfter(frozenBefore);
        walletFlow.setFlowStatus(WalletFlowStatusEnum.SUCCESS.getCode());
        walletFlow.setRemark("订单完成，跑腿员收入入账");
        walletFlow.setCreateUser(operatorId);
        walletFlow.setUpdateUser(operatorId);
        walletFlow.setDeleted(0L);

        int flowRows = walletFlowMapper.insert(walletFlow);
        if (flowRows != 1 || walletFlow.getId() == null) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "钱包流水保存失败");
        }

        PlatformIncomeRecord income = new PlatformIncomeRecord();
        income.setSchoolId(order.getSchoolId());
        income.setCampusId(order.getCampusId());
        income.setIncomeNo(OrderNoGenerator.platformIncomeNo());
        income.setOrderId(order.getId());
        income.setOrderNo(order.getOrderNo());
        income.setUserId(order.getUserId());
        income.setRunnerId(order.getRunnerId());
        income.setOrderAmount(order.getOrderAmount());
        income.setCommissionRate(order.getCommissionRateSnapshot());
        income.setIncomeAmount(order.getPlatformCommissionAmount());
        income.setIncomeStatus(PlatformIncomeStatusEnum.RECORDED.getCode());
        income.setIncomeTime(LocalDateTime.now());
        income.setRemark("订单完成，平台抽成入账");
        income.setCreateUser(operatorId);
        income.setUpdateUser(operatorId);
        income.setDeleted(0L);

        int incomeRows = platformIncomeRecordMapper.insert(income);
        if (incomeRows != 1 || income.getId() == null) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "平台收入记录保存失败");
        }

        result.setWalletFlowId(walletFlow.getId());
        result.setPlatformIncomeId(income.getId());

        return result;
    }

    private SettlementResult findExistingSettlement(CampusOrder order) {
        SettlementResult result = new SettlementResult();

        LambdaQueryWrapper<WalletFlow> flowWrapper = new LambdaQueryWrapper<>();
        flowWrapper.eq(WalletFlow::getRelatedOrderId, order.getId());
        flowWrapper.eq(WalletFlow::getFlowType, WalletFlowTypeEnum.ORDER_INCOME.getCode());
        flowWrapper.orderByDesc(WalletFlow::getId);
        flowWrapper.last("LIMIT 1");

        WalletFlow walletFlow = walletFlowMapper.selectOne(flowWrapper);
        if (walletFlow != null) {
            result.setWalletFlowId(walletFlow.getId());
        }

        LambdaQueryWrapper<PlatformIncomeRecord> incomeWrapper = new LambdaQueryWrapper<>();
        incomeWrapper.eq(PlatformIncomeRecord::getOrderId, order.getId());
        incomeWrapper.orderByDesc(PlatformIncomeRecord::getId);
        incomeWrapper.last("LIMIT 1");

        PlatformIncomeRecord income = platformIncomeRecordMapper.selectOne(incomeWrapper);
        if (income != null) {
            result.setPlatformIncomeId(income.getId());
        }

        return result;
    }

    private WalletAccount getOrCreateWallet(Long userId, Long schoolId, Long campusId, Long operatorId) {
        WalletAccount wallet = walletAccountMapper.selectByUserId(userId);
        if (wallet != null) {
            return wallet;
        }

        WalletAccount newWallet = new WalletAccount();
        newWallet.setSchoolId(schoolId);
        newWallet.setCampusId(campusId);
        newWallet.setAccountNo(OrderNoGenerator.walletNo());
        newWallet.setUserId(userId);
        newWallet.setAvailableBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        newWallet.setFrozenBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        newWallet.setTotalIncome(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        newWallet.setTotalWithdraw(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        newWallet.setAccountStatus(1);
        newWallet.setVersion(0);
        newWallet.setCreateUser(operatorId);
        newWallet.setUpdateUser(operatorId);
        newWallet.setDeleted(0L);

        int rows = walletAccountMapper.insert(newWallet);
        if (rows != 1 || newWallet.getId() == null) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "创建钱包账户失败");
        }

        return newWallet;
    }

    private void saveStatusLog(CampusOrder order,
                               Integer fromStatus,
                               Integer toStatus,
                               Integer eventType,
                               Integer operatorType,
                               Long operatorId,
                               String operationDesc,
                               String reason) {
        OrderStatusLog log = new OrderStatusLog();
        log.setSchoolId(order.getSchoolId());
        log.setCampusId(order.getCampusId());
        log.setOrderId(order.getId());
        log.setOrderNo(order.getOrderNo());
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setEventType(eventType);
        log.setOperatorType(operatorType);
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        log.setOperationDesc(operationDesc);
        log.setReason(reason);
        log.setCreateUser(operatorId == null ? 0L : operatorId);
        log.setUpdateUser(operatorId == null ? 0L : operatorId);
        log.setDeleted(0L);

        int rows = orderStatusLogMapper.insert(log);
        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "订单状态日志保存失败");
        }
    }

    private List<OrderStatusLogVO> listStatusLogsInternal(Long orderId) {
        LambdaQueryWrapper<OrderStatusLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OrderStatusLog::getOrderId, orderId);
        wrapper.orderByAsc(OrderStatusLog::getCreateTime);
        wrapper.orderByAsc(OrderStatusLog::getId);

        return orderStatusLogMapper.selectList(wrapper)
                .stream()
                .map(this::toOrderStatusLogVO)
                .toList();
    }

    private List<PaymentBriefVO> listPaymentBriefs(Long orderId) {
        LambdaQueryWrapper<PaymentRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PaymentRecord::getOrderId, orderId);
        wrapper.orderByDesc(PaymentRecord::getCreateTime);
        wrapper.orderByDesc(PaymentRecord::getId);

        return paymentRecordMapper.selectList(wrapper)
                .stream()
                .map(this::toPaymentBriefVO)
                .toList();
    }

    private List<RefundBriefVO> listRefundBriefs(Long orderId) {
        LambdaQueryWrapper<RefundRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RefundRecord::getOrderId, orderId);
        wrapper.orderByDesc(RefundRecord::getCreateTime);
        wrapper.orderByDesc(RefundRecord::getId);

        return refundRecordMapper.selectList(wrapper)
                .stream()
                .map(this::toRefundBriefVO)
                .toList();
    }

    private AdminOrderPageVO toAdminOrderPageVO(CampusOrder order) {
        return AdminOrderPageVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .schoolId(order.getSchoolId())
                .campusId(order.getCampusId())
                .userId(order.getUserId())
                .runnerId(order.getRunnerId())
                .categoryId(order.getCategoryId())
                .categoryCode(order.getCategoryCode())
                .categoryName(order.getCategoryName())
                .pickupLocationName(order.getPickupLocationName())
                .deliveryLocationName(order.getDeliveryLocationName())
                .contactName(order.getContactName())
                .contactPhone(order.getContactPhone())
                .orderAmount(order.getOrderAmount())
                .platformCommissionAmount(order.getPlatformCommissionAmount())
                .runnerIncomeAmount(order.getRunnerIncomeAmount())
                .orderStatus(order.getOrderStatus())
                .orderStatusText(orderStatusText(order.getOrderStatus()))
                .payStatus(order.getPayStatus())
                .payStatusText(payStatusText(order.getPayStatus()))
                .fundStatus(order.getFundStatus())
                .fundStatusText(fundStatusText(order.getFundStatus()))
                .createTime(order.getCreateTime())
                .payTime(order.getPayTime())
                .acceptTime(order.getAcceptTime())
                .completeTime(order.getCompleteTime())
                .cancelTime(order.getCancelTime())
                .build();
    }

    private OrderDetailVO toOrderDetailVO(CampusOrder order, List<OrderStatusLogVO> logs) {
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
                .pickupLocationId(order.getPickupLocationId())
                .pickupLocationName(order.getPickupLocationName())
                .pickupAddressDetail(order.getPickupAddressDetail())
                .pickupCodeMasked(maskPickupCodeForView(order.getPickupCodeCipher()))
                .deliveryLocationId(order.getDeliveryLocationId())
                .deliveryLocationName(order.getDeliveryLocationName())
                .deliveryAddressDetail(order.getDeliveryAddressDetail())
                .contactName(order.getContactName())
                .contactPhone(order.getContactPhone())
                .itemDescription(order.getItemDescription())
                .orderRemark(order.getOrderRemark())
                .orderAmount(order.getOrderAmount())
                .commissionRateSnapshot(order.getCommissionRateSnapshot())
                .platformCommissionAmount(order.getPlatformCommissionAmount())
                .runnerIncomeAmount(order.getRunnerIncomeAmount())
                .orderStatus(order.getOrderStatus())
                .orderStatusText(orderStatusText(order.getOrderStatus()))
                .payStatus(order.getPayStatus())
                .payStatusText(payStatusText(order.getPayStatus()))
                .fundStatus(order.getFundStatus())
                .fundStatusText(fundStatusText(order.getFundStatus()))
                .expectDeliveryTime(order.getExpectDeliveryTime())
                .createTime(order.getCreateTime())
                .updateTime(order.getUpdateTime())
                .payTime(order.getPayTime())
                .acceptTime(order.getAcceptTime())
                .pickupTime(order.getPickupTime())
                .deliveryStartTime(order.getDeliveryStartTime())
                .deliveredTime(order.getDeliveredTime())
                .completeTime(order.getCompleteTime())
                .cancelTime(order.getCancelTime())
                .cancelReason(order.getCancelReason())
                .closeReason(order.getCloseReason())
                .statusLogs(logs)
                .build();
    }

    private OrderStatusLogVO toOrderStatusLogVO(OrderStatusLog log) {
        return OrderStatusLogVO.builder()
                .logId(log.getId())
                .orderId(log.getOrderId())
                .orderNo(log.getOrderNo())
                .fromStatus(log.getFromStatus())
                .fromStatusText(orderStatusText(log.getFromStatus()))
                .toStatus(log.getToStatus())
                .toStatusText(orderStatusText(log.getToStatus()))
                .eventType(log.getEventType())
                .eventTypeText(eventTypeText(log.getEventType()))
                .operatorType(log.getOperatorType())
                .operatorTypeText(operatorTypeText(log.getOperatorType()))
                .operatorId(log.getOperatorId())
                .operationDesc(log.getOperationDesc())
                .reason(log.getReason())
                .createTime(log.getCreateTime())
                .build();
    }

    private PaymentBriefVO toPaymentBriefVO(PaymentRecord payment) {
        return PaymentBriefVO.builder()
                .paymentId(payment.getId())
                .payNo(payment.getPayNo())
                .outTradeNo(payment.getOutTradeNo())
                .payChannel(payment.getPayChannel())
                .payChannelText(payChannelText(payment.getPayChannel()))
                .payAmount(payment.getPayAmount())
                .payStatus(payment.getPayStatus())
                .payStatusText(paymentStatusText(payment.getPayStatus()))
                .payTime(payment.getPayTime())
                .createTime(payment.getCreateTime())
                .build();
    }

    private RefundBriefVO toRefundBriefVO(RefundRecord refund) {
        return RefundBriefVO.builder()
                .refundId(refund.getId())
                .refundNo(refund.getRefundNo())
                .outRefundNo(refund.getOutRefundNo())
                .refundChannel(refund.getRefundChannel())
                .refundChannelText(refundChannelText(refund.getRefundChannel()))
                .refundAmount(refund.getRefundAmount())
                .refundStatus(refund.getRefundStatus())
                .refundStatusText(refundStatusText(refund.getRefundStatus()))
                .refundReason(refund.getRefundReason())
                .refundTime(refund.getRefundTime())
                .createTime(refund.getCreateTime())
                .build();
    }

    private AdminOrderOperationVO toAdminBasicOperationVO(CampusOrder order, String operationDesc) {
        return AdminOrderOperationVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .orderStatus(order.getOrderStatus())
                .orderStatusText(orderStatusText(order.getOrderStatus()))
                .payStatus(order.getPayStatus())
                .payStatusText(payStatusText(order.getPayStatus()))
                .fundStatus(order.getFundStatus())
                .fundStatusText(fundStatusText(order.getFundStatus()))
                .refunded(false)
                .refundId(null)
                .refundNo(null)
                .refundAmount(null)
                .walletFlowId(null)
                .platformIncomeId(null)
                .operationTime(LocalDateTime.now())
                .operationDesc(operationDesc)
                .build();
    }

    private AdminOrderOperationVO toAdminRefundOperationVO(CampusOrder order,
                                                           RefundRecord refundRecord,
                                                           String operationDesc) {
        return AdminOrderOperationVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .orderStatus(order.getOrderStatus())
                .orderStatusText(orderStatusText(order.getOrderStatus()))
                .payStatus(order.getPayStatus())
                .payStatusText(payStatusText(order.getPayStatus()))
                .fundStatus(order.getFundStatus())
                .fundStatusText(fundStatusText(order.getFundStatus()))
                .refunded(refundRecord != null)
                .refundId(refundRecord == null ? null : refundRecord.getId())
                .refundNo(refundRecord == null ? null : refundRecord.getRefundNo())
                .refundAmount(refundRecord == null ? null : refundRecord.getRefundAmount())
                .walletFlowId(null)
                .platformIncomeId(null)
                .operationTime(LocalDateTime.now())
                .operationDesc(operationDesc)
                .build();
    }

    private AdminOrderOperationVO toAdminSettlementOperationVO(CampusOrder order,
                                                               SettlementResult settlementResult,
                                                               String operationDesc) {
        return AdminOrderOperationVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .orderStatus(order.getOrderStatus())
                .orderStatusText(orderStatusText(order.getOrderStatus()))
                .payStatus(order.getPayStatus())
                .payStatusText(payStatusText(order.getPayStatus()))
                .fundStatus(order.getFundStatus())
                .fundStatusText(fundStatusText(order.getFundStatus()))
                .refunded(false)
                .refundId(null)
                .refundNo(null)
                .refundAmount(null)
                .walletFlowId(settlementResult == null ? null : settlementResult.getWalletFlowId())
                .platformIncomeId(settlementResult == null ? null : settlementResult.getPlatformIncomeId())
                .operationTime(LocalDateTime.now())
                .operationDesc(operationDesc)
                .build();
    }

    private String orderStatusText(Integer status) {
        if (status == null) return "-";
        for (OrderStatusEnum item : OrderStatusEnum.values()) {
            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private String payStatusText(Integer status) {
        if (status == null) return "-";
        for (OrderPayStatusEnum item : OrderPayStatusEnum.values()) {
            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private String fundStatusText(Integer status) {
        if (status == null) return "-";
        for (OrderFundStatusEnum item : OrderFundStatusEnum.values()) {
            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private String eventTypeText(Integer eventType) {
        if (eventType == null) return "-";
        for (OrderEventTypeEnum item : OrderEventTypeEnum.values()) {
            if (item.getCode().equals(eventType)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private String operatorTypeText(Integer operatorType) {
        if (operatorType == null) return "-";
        for (OrderOperatorTypeEnum item : OrderOperatorTypeEnum.values()) {
            if (item.getCode().equals(operatorType)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private String paymentStatusText(Integer status) {
        if (status == null) return "-";
        for (PaymentStatusEnum item : PaymentStatusEnum.values()) {
            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private String payChannelText(Integer channel) {
        if (channel == null) return "-";
        for (PaymentChannelEnum item : PaymentChannelEnum.values()) {
            if (item.getCode().equals(channel)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private String refundStatusText(Integer status) {
        if (status == null) return "-";
        for (RefundStatusEnum item : RefundStatusEnum.values()) {
            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private String refundChannelText(Integer channel) {
        if (channel == null) return "-";
        for (RefundChannelEnum item : RefundChannelEnum.values()) {
            if (item.getCode().equals(channel)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private String maskPickupCodeForView(String pickupCodeCipher) {
        if (!StringUtils.hasText(pickupCodeCipher)) {
            return null;
        }

        String value = pickupCodeCipher.trim();
        if (value.length() <= 2) {
            return "**";
        }

        return "***" + value.substring(value.length() - 2);
    }

    private BigDecimal safeMoney(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : value;
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && !Long.valueOf(0L).equals(deleted);
    }

    @Data
    private static class SettlementResult {
        private Long walletFlowId;
        private Long platformIncomeId;
    }
    //把请求中的业务参数转换成一个固定长度的字符串，用来判断两次请求的参数是否完全一致。
    private String buildRequestHash(Map<String, Object> requestParams) {
        try {
            /*
             * TreeMap 按照 key 排序，
             * 保证相同参数每次生成的 JSON 顺序一致。
             */
            //把 Java 对象转换成 JSON 字符串
            String canonicalJson =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(requestParams)
                    );
            //引入SHA-256计算器， 作用是把任意长度的数据转换成固定长度的摘要
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            //先把java换成byte[]，SHA-256处理的事字节数组，输入是 JSON 字节，输出是 32 字节的二进制数据
            byte[] hashBytes = digest.digest(
                    canonicalJson.getBytes(StandardCharsets.UTF_8)
            );
            //把二进制字节数组转换成十六进制字符串
            return HexFormat.of().formatHex(hashBytes);
        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    private AdminOrderOperationVO doInterveneOrder(
            CampusOrder order,
            AdminUser adminUser,
            String reason) {

        if (OrderStatusEnum.isTerminal(
                order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "终态订单不能介入"
            );
        }

        if (OrderStatusEnum.PLATFORM_PROCESSING
                .getCode()
                .equals(order.getOrderStatus())) {

            return toAdminBasicOperationVO(
                    order,
                    "订单已处于平台处理中"
            );
        }
        Integer currentVersion = order.getVersion();

        if (currentVersion == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单版本号不能为空"
            );
        }

        Integer fromStatus = order.getOrderStatus();
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<CampusOrder> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        /*
         * 真正的乐观锁条件。
         */
        wrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );

        /*
         * 保证当前状态仍然等于查询时的状态。
         */
        wrapper.eq(
                CampusOrder::getOrderStatus,
                fromStatus
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.PLATFORM_PROCESSING.getCode()
        );

        wrapper.set(
                CampusOrder::getUpdateUser,
                adminUser.getId()
        );
        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        wrapper.setSql("version = version + 1");

        int rows = campusOrderMapper.update(
                null,
                wrapper
        );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，请刷新后重试"
            );
        }

        CampusOrder updatedOrder =
                getExistingOrder(order.getId());

        saveStatusLog(
                updatedOrder,
                fromStatus,
                OrderStatusEnum.PLATFORM_PROCESSING.getCode(),
                OrderEventTypeEnum.ADMIN_INTERVENE.getCode(),
                OrderOperatorTypeEnum.ADMIN.getCode(),
                adminUser.getId(),
                "管理员介入订单",
                reason
        );

        return toAdminBasicOperationVO(
                updatedOrder,
                "管理员介入成功，订单进入平台处理中"
        );
    }

    /**
     * 真正执行管理员强制取消。
     *
     * 当前方法由 IdempotentService 包裹执行。
     */
    private AdminOrderOperationVO doForceCancelOrder(
            CampusOrder order,
            AdminUser adminUser,
            String requestId,
            String reason,
            boolean refundFlag) {

        /*
         * 1. 已完成订单不能直接取消。
         *
         * 因为已完成订单可能已经发生跑腿员入账
         * 和平台收入结算，需要执行资金冲正，而不是简单取消。
         */
        if (OrderStatusEnum.COMPLETED
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "已完成订单不能强制取消"
            );
        }

        /*
         * 2. 已关闭订单不能再取消。
         */
        if (OrderStatusEnum.CLOSED
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "已关闭订单不能强制取消"
            );
        }

        /*
         * 3. 订单已经取消。
         *
         * 这是不同 requestId 发起的重复业务操作，
         * 通过订单状态实现业务层面的幂等。
         */
        if (OrderStatusEnum.CANCELED
                .getCode()
                .equals(order.getOrderStatus())) {

            RefundRecord existingRefund =
                    findSuccessRefund(order.getId());

            return toAdminRefundOperationVO(
                    order,
                    existingRefund,
                    "订单已取消"
            );
        }
        if (OrderPayStatusEnum.PAID
                .getCode()
                .equals(order.getPayStatus())
                && !refundFlag) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "已支付订单强制取消时必须退款"
            );
        }


        /*
         * 4. 保存查询时的状态和版本。
         */
        Integer fromStatus = order.getOrderStatus();
        Integer currentVersion = order.getVersion();

        if (currentVersion == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单版本号不能为空"
            );
        }

        Integer newPayStatus = order.getPayStatus();
        Integer newFundStatus = order.getFundStatus();

        RefundRecord refundRecord = null;

        /*
         * 5. 已支付并且管理员要求退款。
         *
         * 当前调用的是模拟退款，只会插入 refund_record，
         * 不会真正把钱退回用户账户。
         */
        if (refundFlag
                && OrderPayStatusEnum.PAID
                .getCode()
                .equals(order.getPayStatus())) {

            refundRecord = createMockRefund(
                    order,
                    adminUser.getId(),
                    requestId,
                    reason
            );

            newPayStatus =
                    OrderPayStatusEnum.REFUNDED.getCode();

            newFundStatus =
                    OrderFundStatusEnum.REFUNDED.getCode();
        }

        /*
         * 6. 未支付订单不需要退款。
         *
         * 关闭支付状态和资金状态。
         */
        else if (OrderPayStatusEnum.UNPAID
                .getCode()
                .equals(order.getPayStatus())) {

            newPayStatus =
                    OrderPayStatusEnum.PAY_CLOSED.getCode();

            newFundStatus =
                    OrderFundStatusEnum.CLOSED.getCode();
        }

        /*
         * 已支付但 refundFlag=false 时，
         * 当前代码会保留原支付状态和资金状态。
         *
         * 这代表“订单取消，但暂时不退款”。
         * 是否允许这种情况需要根据业务决定。
         */

        LocalDateTime now = LocalDateTime.now();

        /*
         * 7. 构造带真正乐观锁的更新条件。
         */
        LambdaUpdateWrapper<CampusOrder> wrapper =
                new LambdaUpdateWrapper<>();

        /*
         * 当前订单。
         */
        wrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        /*
         * 乐观锁：
         * 数据库当前版本必须仍然等于查询时的版本。
         */
        wrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );

        /*
         * 数据库当前订单状态必须仍然等于查询时状态。
         *
         * 保证状态日志的 fromStatus 准确。
         */
        wrapper.eq(
                CampusOrder::getOrderStatus,
                fromStatus
        );

        /*
         * 设置订单为已取消。
         */
        wrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.CANCELED.getCode()
        );

        /*
         * 设置新的支付状态。
         */
        wrapper.set(
                CampusOrder::getPayStatus,
                newPayStatus
        );

        /*
         * 设置新的资金状态。
         */
        wrapper.set(
                CampusOrder::getFundStatus,
                newFundStatus
        );

        wrapper.set(
                CampusOrder::getCancelTime,
                now
        );

        wrapper.set(
                CampusOrder::getCancelReason,
                reason
        );

        wrapper.set(
                CampusOrder::getUpdateUser,
                adminUser.getId()
        );

        /*
         * Wrapper 更新时建议显式设置 updateTime。
         */
        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        /*
         * 更新成功后版本号增加 1。
         */
        wrapper.setSql("version = version + 1");

        int rows = campusOrderMapper.update(
                null,
                wrapper
        );

        /*
         * rows=0 通常代表订单已经被其他请求修改。
         *
         * 抛异常后，当前事务中的退款记录也会回滚。
         */
        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，请刷新后重试"
            );
        }

        /*
         * 8. 重新查询更新后的订单。
         */
        CampusOrder updatedOrder =
                getExistingOrder(order.getId());

        /*
         * 9. 保存订单状态日志。
         */
        saveStatusLog(
                updatedOrder,
                fromStatus,
                OrderStatusEnum.CANCELED.getCode(),
                OrderEventTypeEnum.CANCEL.getCode(),
                OrderOperatorTypeEnum.ADMIN.getCode(),
                adminUser.getId(),
                "管理员强制取消订单",
                reason
        );

        /*
         * P08 推荐生命周期：
         * 管理员强制取消订单后，这个订单不能继续出现在推荐列表里。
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

        /*
         * 10. 返回操作结果。
         *
         * 返回对象会保存到幂等记录 response_body。
         */
        return toAdminRefundOperationVO(
                updatedOrder,
                refundRecord,
                "管理员强制取消成功"
        );
    }
    /**
     * 真正执行管理员强制完成订单。
     *
     * 当前方法由 IdempotentService 包裹执行。
     */
    private AdminOrderOperationVO doForceCompleteOrder(
            CampusOrder order,
            AdminUser adminUser,
            String reason) {

        /*
         * 1. 已完成订单不重复完成。
         */
        if (OrderStatusEnum.COMPLETED
                .getCode()
                .equals(order.getOrderStatus())) {

            SettlementResult existing =
                    findExistingSettlement(order);

            boolean walletFlowExists =
                    existing.getWalletFlowId() != null;

            boolean platformIncomeExists =
                    existing.getPlatformIncomeId() != null;

            /*
             * 两份结算记录都存在，说明已正常完成。
             */
            if (walletFlowExists && platformIncomeExists) {
                return toAdminSettlementOperationVO(
                        order,
                        existing,
                        "订单已完成"
                );
            }

            /*
             * 只存在其中一份，属于结算数据不完整。
             */
            if (walletFlowExists || platformIncomeExists) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单结算数据不完整，请人工检查"
                );
            }

            /*
             * 订单已完成但没有任何结算记录。
             */
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单已完成，但未找到结算记录"
            );
        }

        /*
         * 2. 已取消、已关闭订单不能完成。
         */
        if (OrderStatusEnum.CANCELED
                .getCode()
                .equals(order.getOrderStatus())
                || OrderStatusEnum.CLOSED
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "已取消或已关闭订单不能强制完成"
            );
        }

        /*
         * 3. 未支付订单不能完成。
         */
        if (!OrderPayStatusEnum.PAID
                .getCode()
                .equals(order.getPayStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单未支付，不能强制完成"
            );
        }

        /*
         * 4. 没有跑腿员不能结算。
         *
         * 原来的 settleOrder 遇到 runnerId=null 会直接返回空结果，
         * 但订单却会被标记成已完成、已结算，这是不正确的。
         */
        if (order.getRunnerId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单尚未分配跑腿员，不能强制完成"
            );
        }

        Integer fromStatus = order.getOrderStatus();
        Integer currentVersion = order.getVersion();

        if (currentVersion == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单版本号不能为空"
            );
        }

        LocalDateTime now = LocalDateTime.now();
        /*
         * P07 ETA：
         * 管理员强制完成时，需要给 ETA 一个“实际送达时间”。
         *
         * 如果跑腿员之前已经标记送达，则使用原 deliveredTime；
         * 如果没有 deliveredTime，则使用当前强制完成时间 now。
         */
        LocalDateTime actualDeliveryAt =
                order.getDeliveredTime() == null
                        ? now
                        : order.getDeliveredTime();
        /*
         * 5. 带乐观锁更新订单。
         */
        LambdaUpdateWrapper<CampusOrder> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        /*
         * 数据库中的版本必须仍然等于读取时的版本。
         */
        wrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );

        /*
         * 数据库中的订单状态必须仍然等于读取时的状态。
         */
        wrapper.eq(
                CampusOrder::getOrderStatus,
                fromStatus
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.COMPLETED.getCode()
        );

        wrapper.set(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.SETTLED.getCode()
        );

        wrapper.set(
                CampusOrder::getCompleteTime,
                now
        );
        /*
         * P07 ETA：
         * 如果原订单没有 deliveredTime，
         * 管理员强制完成时补上实际送达时间。
         *
         * 如果原来已经有 deliveredTime，
         * 这里写回相同值，不影响业务。
         */
        wrapper.set(
                CampusOrder::getDeliveredTime,
                actualDeliveryAt
        );

        wrapper.set(
                CampusOrder::getUpdateUser,
                adminUser.getId()
        );

        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        wrapper.setSql("version = version + 1");

        int rows = campusOrderMapper.update(
                null,
                wrapper
        );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，请刷新后重试"
            );
        }

        /*
         * 6. 重新查询更新后的订单。
         */
        CampusOrder updatedOrder =
                getExistingOrder(order.getId());

        /*
         * 7. 执行跑腿员入账和平台收入结算。
         *
         * 任何一步失败，整个事务都会回滚，
         * 包括订单状态和幂等记录。
         */
        SettlementResult settlementResult =
                settleOrder(
                        updatedOrder,
                        adminUser.getId()
                );

        /*
         * 8. 保存状态日志。
         */
        saveStatusLog(
                updatedOrder,
                fromStatus,
                OrderStatusEnum.COMPLETED.getCode(),
                OrderEventTypeEnum.CONFIRM_COMPLETE.getCode(),
                OrderOperatorTypeEnum.ADMIN.getCode(),
                adminUser.getId(),
                "管理员强制完成订单",
                reason
        );
        /*
         * P07 ETA：
         * 管理员强制完成后，回填 ETA 实际送达时间。
         *
         * 注意：
         * 这里不是触发 ETA 重算。
         * 因为订单已经完成，再预测 ETA 没意义。
         *
         * 这里做的是：
         * 1. actual_delivery_at = deliveredTime
         * 2. absolute_error_minutes = |预测送达时间 - 实际送达时间|
         * 3. 删除 Redis 最新 ETA 缓存
         */
        etaFeedbackService.fillActualDeliveryTime(
                updatedOrder,
                actualDeliveryAt,
                adminUser.getId()
        );
        /*
         * P08 推荐生命周期：
         * 管理员强制完成后，订单已经是终态，
         * 不应该继续出现在任何跑腿员推荐列表里。
         *
         * 正常情况下，订单接单成功时已经处理过推荐状态。
         * 这里再调用一次是兜底，防止历史推荐缓存或异常推荐记录残留。
         */
        dispatchRecommendationLifecycleService.afterOrderNoLongerRecommendable(
                updatedOrder.getId()
        );
        /*
         * 9. 返回结果，并保存到幂等 response_body。
         */
        return toAdminSettlementOperationVO(
                updatedOrder,
                settlementResult,
                "管理员强制完成成功"
        );
    }

    /**
     * 真正执行管理员关闭订单。
     *
     * 当前方法由 IdempotentService 包裹执行。
     */
    private AdminOrderOperationVO doCloseOrder(
            CampusOrder order,
            AdminUser adminUser,
            String reason) {

        /*
         * 1. 已关闭订单不重复关闭。
         */
        if (OrderStatusEnum.CLOSED
                .getCode()
                .equals(order.getOrderStatus())) {

            return toAdminBasicOperationVO(
                    order,
                    "订单已关闭"
            );
        }

        /*
         * 2. 只允许关闭待支付或已取消订单。
         */
        boolean waitPay =
                OrderStatusEnum.WAIT_PAY
                        .getCode()
                        .equals(order.getOrderStatus());

        boolean canceled =
                OrderStatusEnum.CANCELED
                        .getCode()
                        .equals(order.getOrderStatus());

        if (!waitPay && !canceled) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "只有待支付或已取消订单可以关闭"
            );
        }

        /*
         * 3. 已取消订单的资金必须已经处理完成。
         *
         * 避免出现：
         * 订单已经关闭，但支付状态仍然是已支付。
         */
        if (canceled) {
            boolean payStatusFinished =
                    OrderPayStatusEnum.REFUNDED
                            .getCode()
                            .equals(order.getPayStatus())
                            || OrderPayStatusEnum.PAY_CLOSED
                            .getCode()
                            .equals(order.getPayStatus());

            boolean fundStatusFinished =
                    OrderFundStatusEnum.REFUNDED
                            .getCode()
                            .equals(order.getFundStatus())
                            || OrderFundStatusEnum.CLOSED
                            .getCode()
                            .equals(order.getFundStatus());

            if (!payStatusFinished || !fundStatusFinished) {
                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "已取消订单资金尚未处理完成，不能关闭"
                );
            }
        }

        Integer fromStatus = order.getOrderStatus();
        Integer currentVersion = order.getVersion();

        if (currentVersion == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单版本号不能为空"
            );
        }

        Integer newPayStatus = order.getPayStatus();
        Integer newFundStatus = order.getFundStatus();

        /*
         * 待支付订单关闭时，同时关闭支付和资金状态。
         */
        if (waitPay) {
            newPayStatus =
                    OrderPayStatusEnum.PAY_CLOSED.getCode();

            newFundStatus =
                    OrderFundStatusEnum.CLOSED.getCode();
        }

        LocalDateTime now = LocalDateTime.now();

        /*
         * 4. 使用乐观锁更新。
         */
        LambdaUpdateWrapper<CampusOrder> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        wrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );

        wrapper.eq(
                CampusOrder::getOrderStatus,
                fromStatus
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.CLOSED.getCode()
        );

        wrapper.set(
                CampusOrder::getPayStatus,
                newPayStatus
        );

        wrapper.set(
                CampusOrder::getFundStatus,
                newFundStatus
        );

        wrapper.set(
                CampusOrder::getCloseReason,
                reason
        );

        wrapper.set(
                CampusOrder::getUpdateUser,
                adminUser.getId()
        );

        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        wrapper.setSql("version = version + 1");

        int rows = campusOrderMapper.update(
                null,
                wrapper
        );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，请刷新后重试"
            );
        }

        /*
         * 5. 查询更新后的订单。
         */
        CampusOrder updatedOrder =
                getExistingOrder(order.getId());

        /*
         * 6. 保存状态日志。
         */
        saveStatusLog(
                updatedOrder,
                fromStatus,
                OrderStatusEnum.CLOSED.getCode(),
                OrderEventTypeEnum.CLOSE.getCode(),
                OrderOperatorTypeEnum.ADMIN.getCode(),
                adminUser.getId(),
                "管理员关闭订单",
                reason
        );
        /*
         * P08 推荐生命周期：
         * 管理员关闭订单后，这个订单不能继续被推荐。
         *
         * 作用：
         * 1. 相关推荐记录改成“已过期”。
         * 2. 清理跑腿员推荐缓存。
         * 3. 清理订单候选缓存。
         * 4. 清理订单派单锁。
         */
        dispatchRecommendationLifecycleService.afterOrderNoLongerRecommendable(
                updatedOrder.getId()
        );
        return toAdminBasicOperationVO(
                updatedOrder,
                "管理员关闭订单成功"
        );
    }
}