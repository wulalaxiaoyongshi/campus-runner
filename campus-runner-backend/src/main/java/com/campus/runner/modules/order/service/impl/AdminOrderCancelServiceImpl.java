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
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.dto.AdminCancelRequestHandleDTO;
import com.campus.runner.modules.order.dto.AdminCancelRequestPageQueryDTO;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.entity.OrderCancelRequest;
import com.campus.runner.modules.order.entity.OrderFundRecord;
import com.campus.runner.modules.order.entity.OrderStatusLog;
import com.campus.runner.modules.order.enums.AdminCancelRequestHandleActionEnum;
import com.campus.runner.modules.order.enums.CancelReasonTypeEnum;
import com.campus.runner.modules.order.enums.CancelRequestStatusEnum;
import com.campus.runner.modules.order.enums.OrderEventTypeEnum;
import com.campus.runner.modules.order.enums.OrderFundStatusEnum;
import com.campus.runner.modules.order.enums.OrderOperatorTypeEnum;
import com.campus.runner.modules.order.enums.OrderPayStatusEnum;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.order.mapper.OrderCancelRequestMapper;
import com.campus.runner.modules.order.mapper.OrderFundRecordMapper;
import com.campus.runner.modules.order.mapper.OrderStatusLogMapper;
import com.campus.runner.modules.order.service.AdminOrderCancelService;
import com.campus.runner.modules.order.support.OrderNoGenerator;
import com.campus.runner.modules.order.vo.AdminCancelRequestHandleVO;
import com.campus.runner.modules.order.vo.AdminCancelRequestPageVO;
import com.campus.runner.modules.payment.entity.PaymentRecord;
import com.campus.runner.modules.payment.entity.RefundRecord;
import com.campus.runner.modules.payment.enums.PaymentChannelEnum;
import com.campus.runner.modules.payment.enums.PaymentStatusEnum;
import com.campus.runner.modules.payment.enums.RefundChannelEnum;
import com.campus.runner.modules.payment.enums.RefundStatusEnum;
import com.campus.runner.modules.payment.mapper.PaymentRecordMapper;
import com.campus.runner.modules.payment.mapper.RefundRecordMapper;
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
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 后台订单取消申请服务实现。
 *
 * 核心并发控制：
 *
 * 1. order_cancel_request 没有 version：
 *    使用 SELECT ... FOR UPDATE 锁定申请记录。
 *
 * 2. campus_order 有 version：
 *    使用原状态 + 原版本号条件更新。
 *
 * 3. order_fund_record 有 version：
 *    使用资金状态 + 原版本号条件更新。
 *
 * 4. 管理员写操作：
 *    使用 idempotent_record 实现请求幂等。
 */
@Service
@RequiredArgsConstructor
public class AdminOrderCancelServiceImpl
        implements AdminOrderCancelService {

    /**
     * 管理员正常状态。
     */
    private static final Integer ADMIN_STATUS_ENABLED = 1;

    /**
     * 超级管理员标识。
     */
    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final Long NOT_DELETED = 0L;

    /**
     * 处理取消申请幂等键前缀。
     */
    private static final String HANDLE_KEY_PREFIX =
            "ADMIN_ORDER_CANCEL:HANDLE:";

    /**
     * 请求摘要中的操作类型。
     */
    private static final String HANDLE_OPERATION =
            "ADMIN_ORDER_CANCEL_HANDLE";

    private final OrderCancelRequestMapper orderCancelRequestMapper;
    private final CampusOrderMapper campusOrderMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;
    private final OrderFundRecordMapper orderFundRecordMapper;

    private final PaymentRecordMapper paymentRecordMapper;
    private final RefundRecordMapper refundRecordMapper;

    private final AdminUserMapper adminUserMapper;

    private final IdempotentService idempotentService;
    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 分页查询取消申请
    // =========================================================

    @Override
    public PageResult<AdminCancelRequestPageVO>
    pageCancelRequests(
            AdminCancelRequestPageQueryDTO queryDTO) {

        /*
         * 1. 获取当前管理员，并校验管理员状态。
         */
        AdminUser admin =
                getCurrentEnabledAdmin();

        /*
         * 2. 规范化并校验分页参数。
         */
        normalizePageQuery(queryDTO);
        validatePageQuery(queryDTO);

        LambdaQueryWrapper<OrderCancelRequest> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * 3. 应用管理员数据权限。
         *
         * 普通管理员只能查询自己的学校和校区。
         * 超级管理员可以按条件查询全部数据。
         */
        applyAdminDataScope(
                wrapper,
                admin,
                queryDTO
        );

        if (StringUtils.hasText(
                queryDTO.getCancelNo())) {

            wrapper.like(
                    OrderCancelRequest::getCancelNo,
                    queryDTO.getCancelNo()
            );
        }

        if (StringUtils.hasText(
                queryDTO.getOrderNo())) {

            wrapper.like(
                    OrderCancelRequest::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getRequesterType() != null) {
            wrapper.eq(
                    OrderCancelRequest::getRequesterType,
                    queryDTO.getRequesterType()
            );
        }

        if (queryDTO.getRequesterId() != null) {
            wrapper.eq(
                    OrderCancelRequest::getRequesterId,
                    queryDTO.getRequesterId()
            );
        }

        if (queryDTO.getCancelReasonType() != null) {
            wrapper.eq(
                    OrderCancelRequest::getCancelReasonType,
                    queryDTO.getCancelReasonType()
            );
        }

        if (queryDTO.getCancelStatus() != null) {
            wrapper.eq(
                    OrderCancelRequest::getCancelStatus,
                    queryDTO.getCancelStatus()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    OrderCancelRequest::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    OrderCancelRequest::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        /*
         * 待处理状态优先显示，然后按创建时间倒序。
         */
        wrapper.orderByAsc(
                OrderCancelRequest::getCancelStatus
        );

        wrapper.orderByDesc(
                OrderCancelRequest::getCreateTime
        );

        wrapper.orderByDesc(
                OrderCancelRequest::getId
        );

        IPage<OrderCancelRequest> page =
                orderCancelRequestMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        /*
         * 4. 批量查询订单，避免一条申请查询一次订单产生 N+1。
         */
        Map<Long, CampusOrder> orderMap =
                batchGetOrderMap(
                        page.getRecords()
                );

        List<AdminCancelRequestPageVO> records =
                page.getRecords()
                        .stream()
                        .map(cancelRequest ->
                                toPageVO(
                                        cancelRequest,
                                        orderMap.get(
                                                cancelRequest.getOrderId()
                                        )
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
    // 2. 管理员处理取消申请
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminCancelRequestHandleVO handleCancelRequest(
            Long cancelRequestId,
            AdminCancelRequestHandleDTO handleDTO) {

        /*
         * 1. 校验当前管理员。
         */
        AdminUser admin =
                getCurrentEnabledAdmin();

        /*
         * 2. 规范化请求参数。
         */
        normalizeHandleDTO(handleDTO);
        validateHandleDTO(handleDTO);

        /*
         * 3. 先普通查询一次。
         *
         * 这里主要用于：
         * - 检查记录存在；
         * - 获取业务编号；
         * - 生成幂等键。
         *
         * 真正处理时还会通过 FOR UPDATE 再查询一次。
         */
        OrderCancelRequest cancelRequest =
                getExistingCancelRequest(
                        cancelRequestId
                );

        checkAdminDataScope(
                admin,
                cancelRequest.getSchoolId(),
                cancelRequest.getCampusId()
        );

        String idempotentKey =
                HANDLE_KEY_PREFIX
                        + admin.getId()
                        + ":"
                        + cancelRequest.getId()
                        + ":"
                        + handleDTO.getRequestId();

        Map<String, Object> requestParams =
                new TreeMap<>();

        requestParams.put(
                "operationType",
                HANDLE_OPERATION
        );

        requestParams.put(
                "adminId",
                admin.getId()
        );

        requestParams.put(
                "cancelRequestId",
                cancelRequest.getId()
        );

        requestParams.put(
                "handleAction",
                handleDTO.getHandleAction()
        );

        requestParams.put(
                "handleResult",
                handleDTO.getHandleResult()
        );

        String requestHash =
                buildRequestHash(requestParams);

        /*
         * 4. 在当前事务中执行幂等业务。
         */
        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .HANDLE_CANCEL_REQUEST
                        .getCode(),
                cancelRequest.getId(),
                cancelRequest.getCancelNo(),
                requestHash,
                null,
                admin.getId(),
                AdminCancelRequestHandleVO.class,
                () -> doHandleCancelRequest(
                        cancelRequest.getId(),
                        admin,
                        handleDTO
                )
        );
    }

    /**
     * 真正处理取消申请。
     */
    private AdminCancelRequestHandleVO doHandleCancelRequest(
            Long cancelRequestId,
            AdminUser admin,
            AdminCancelRequestHandleDTO handleDTO) {

        /*
         * 1. 锁定取消申请记录。
         *
         * 同一时刻只允许一个管理员处理。
         */
        OrderCancelRequest cancelRequest =
                orderCancelRequestMapper
                        .selectByIdForUpdate(
                                cancelRequestId
                        );

        if (cancelRequest == null
                || isDeleted(cancelRequest.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.CANCEL_REQUEST_NOT_FOUND,
                    "取消申请不存在"
            );
        }

        checkAdminDataScope(
                admin,
                cancelRequest.getSchoolId(),
                cancelRequest.getCampusId()
        );

        /*
         * 2. 管理员处理接口只允许处理跑腿员发起的申请。
         *
         * 用户直接取消订单时，取消申请已经由系统自动同意，
         * 不需要管理员再次处理。
         */
        if (!OrderOperatorTypeEnum.RUNNER
                .getCode()
                .equals(cancelRequest.getRequesterType())) {

            throw new BusinessException(
                    ErrorCodeEnum.CANCEL_REQUEST_STATUS_NOT_ALLOWED,
                    "只有跑腿员提交的取消申请需要管理员处理"
            );
        }

        /*
         * 3. 只有待处理申请可以操作。
         */
        if (!CancelRequestStatusEnum.PENDING
                .getCode()
                .equals(cancelRequest.getCancelStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.CANCEL_REQUEST_STATUS_NOT_ALLOWED,
                    "该取消申请已经处理，不能重复操作"
            );
        }

        /*
         * 4. 查询订单并校验申请与订单的关联关系。
         */
        CampusOrder order =
                getExistingOrder(
                        cancelRequest.getOrderId()
                );

        validateCancelRequestOrder(
                cancelRequest,
                order
        );

        AdminCancelRequestHandleActionEnum action =
                AdminCancelRequestHandleActionEnum
                        .fromCode(
                                handleDTO.getHandleAction()
                        );

        /*
         * 5. 根据管理员动作执行不同业务。
         */
        return switch (action) {
            case AGREE -> agreeCancelRequest(
                    cancelRequest,
                    order,
                    admin,
                    handleDTO
            );

            case REJECT -> rejectCancelRequest(
                    cancelRequest,
                    order,
                    admin,
                    handleDTO
            );
        };
    }

    // =========================================================
    // 3. 同意取消申请
    // =========================================================

    private AdminCancelRequestHandleVO agreeCancelRequest(
            OrderCancelRequest cancelRequest,
            CampusOrder order,
            AdminUser admin,
            AdminCancelRequestHandleDTO handleDTO) {

        /*
         * 订单进入平台处理前已经支付，
         * 正常情况下资金仍处于冻结状态。
         */
        PaymentRecord payment =
                getRequiredSuccessPayment(
                        order.getId()
                );

        /*
         * 如果已经有成功退款，说明存在数据异常或其他流程已处理。
         */
        if (findSuccessRefund(order.getId()) != null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单已经存在成功退款流水"
            );
        }

        OrderFundRecord fundRecord =
                getRequiredOrderFundRecord(
                        order.getId()
                );

        validateFrozenFundRecord(
                order,
                fundRecord
        );

        LocalDateTime now =
                LocalDateTime.now();

        /*
         * 1. 使用订单乐观锁：
         *
         * PLATFORM_PROCESSING + PAID + FROZEN + 原 version
         *
         * 更新为：
         *
         * CANCELED + REFUNDED + REFUNDED
         */
        updateOrderForAgreedCancel(
                cancelRequest,
                order,
                admin.getId(),
                handleDTO.getHandleResult(),
                now
        );

        /*
         * 2. 创建全额退款流水。
         */
        RefundRecord refund =
                createCancelRequestRefund(
                        cancelRequest,
                        order,
                        payment,
                        admin.getId(),
                        handleDTO.getRequestId(),
                        handleDTO.getHandleResult(),
                        now
                );

        /*
         * 3. 将订单资金记录从已冻结改为已退款。
         */
        refundOrderFundRecord(
                fundRecord,
                admin.getId(),
                now
        );

        /*
         * 4. 将取消申请改为已同意。
         */
        updateCancelRequestResult(
                cancelRequest,
                CancelRequestStatusEnum.AGREED.getCode(),
                admin.getId(),
                handleDTO.getHandleResult(),
                now
        );

        CampusOrder updatedOrder =
                getExistingOrder(
                        order.getId()
                );

        /*
         * 5. 写订单状态日志。
         */
        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.PLATFORM_PROCESSING.getCode(),
                OrderStatusEnum.CANCELED.getCode(),
                OrderEventTypeEnum.ADMIN_INTERVENE.getCode(),
                admin.getId(),
                "管理员同意跑腿员取消申请，订单已取消并退款",
                handleDTO.getHandleResult()
        );

        OrderCancelRequest updatedRequest =
                getExistingCancelRequest(
                        cancelRequest.getId()
                );

        return toHandleVO(
                updatedRequest,
                updatedOrder,
                AdminCancelRequestHandleActionEnum.AGREE,
                refund
        );
    }

    /**
     * 同意取消后更新订单主表。
     */
    private void updateOrderForAgreedCancel(
            OrderCancelRequest cancelRequest,
            CampusOrder order,
            Long adminId,
            String handleResult,
            LocalDateTime now) {

        Integer currentVersion =
                requireOrderVersion(order);

        LambdaUpdateWrapper<CampusOrder> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        wrapper.eq(
                CampusOrder::getRunnerId,
                cancelRequest.getRequesterId()
        );

        wrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );

        wrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.PLATFORM_PROCESSING.getCode()
        );

        wrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );

        wrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.CANCELED.getCode()
        );

        wrapper.set(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.REFUNDED.getCode()
        );

        wrapper.set(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.REFUNDED.getCode()
        );

        wrapper.set(
                CampusOrder::getCancelTime,
                now
        );

        wrapper.set(
                CampusOrder::getCancelReason,
                truncate(
                        "管理员同意跑腿员取消申请："
                                + handleResult,
                        500
                )
        );

        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        wrapper.set(
                CampusOrder::getUpdateUser,
                adminId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                campusOrderMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "订单状态已经发生变化，无法同意取消申请"
            );
        }
    }

    /**
     * 创建取消申请退款流水。
     */
    private RefundRecord createCancelRequestRefund(
            OrderCancelRequest cancelRequest,
            CampusOrder order,
            PaymentRecord payment,
            Long adminId,
            String requestId,
            String handleResult,
            LocalDateTime now) {

        BigDecimal refundAmount =
                normalizeMoney(
                        order.getOrderAmount()
                );

        if (refundAmount == null
                || refundAmount.compareTo(
                BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单退款金额不合法"
            );
        }

        Integer refundChannel =
                resolveRefundChannel(payment);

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

        refund.setUserId(
                order.getUserId()
        );

        refund.setRefundChannel(
                refundChannel
        );

        refund.setRefundAmount(
                refundAmount
        );

        refund.setRefundStatus(
                RefundStatusEnum.SUCCESS.getCode()
        );

        refund.setRefundReason(
                truncate(
                        "取消申请"
                                + cancelRequest.getCancelNo()
                                + "处理结果："
                                + handleResult,
                        500
                )
        );

        refund.setRequestId(
                requestId
        );

        refund.setSuccessKey(
                order.getOrderNo()
        );

        /*
         * 当前只有模拟支付退款实现。
         *
         * 真实微信支付退款时，不能在这里直接写成功，
         * 应当调用微信退款接口并等待异步回调。
         */
        refund.setTransactionRefundId(
                "MOCK-CANCEL-REFUND-"
                        + order.getOrderNo()
        );

        refund.setNotifyStatus(0);
        refund.setNotifyCount(0);

        refund.setRefundTime(now);

        refund.setCreateTime(now);
        refund.setUpdateTime(now);

        refund.setCreateUser(adminId);
        refund.setUpdateUser(adminId);

        refund.setDeleted(NOT_DELETED);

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
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单退款流水已经存在"
            );
        }

        return refund;
    }

    /**
     * 根据原支付渠道确定退款渠道。
     *
     * 当前项目已经实现的是模拟支付。
     * 微信支付退款需要另外接入微信退款接口。
     */
    private Integer resolveRefundChannel(
            PaymentRecord payment) {

        if (PaymentChannelEnum.MOCK
                .getCode()
                .equals(payment.getPayChannel())) {

            return RefundChannelEnum.MOCK.getCode();
        }

        throw new BusinessException(
                ErrorCodeEnum.SYSTEM_ERROR,
                "当前支付渠道退款尚未接入"
        );
    }

    /**
     * 将订单资金记录从已冻结改为已退款。
     */
    private void refundOrderFundRecord(
            OrderFundRecord fundRecord,
            Long adminId,
            LocalDateTime now) {

        Integer currentVersion =
                requireFundVersion(
                        fundRecord
                );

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
                now
        );

        wrapper.set(
                OrderFundRecord::getUpdateTime,
                now
        );

        wrapper.set(
                OrderFundRecord::getUpdateUser,
                adminId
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
                    "订单资金状态已经发生变化，无法退款"
            );
        }
    }

    // =========================================================
    // 4. 驳回取消申请
    // =========================================================

    private AdminCancelRequestHandleVO rejectCancelRequest(
            OrderCancelRequest cancelRequest,
            CampusOrder order,
            AdminUser admin,
            AdminCancelRequestHandleDTO handleDTO) {

        /*
         * 1. 从状态日志中找到跑腿员申请取消前的状态。
         *
         * AppRunnerOrderServiceImpl 在申请取消时写入：
         *
         * from_status = 申请前状态
         * to_status   = PLATFORM_PROCESSING
         * operator    = RUNNER
         */
        Integer restoreStatus =
                findOriginalOrderStatus(
                        cancelRequest
                );

        LocalDateTime now =
                LocalDateTime.now();

        /*
         * 2. 将订单恢复到申请取消前状态。
         *
         * 支付状态仍然是 PAID；
         * 资金状态仍然是 FROZEN。
         */
        updateOrderForRejectedCancel(
                cancelRequest,
                order,
                restoreStatus,
                admin.getId(),
                now
        );

        /*
         * 3. 将取消申请改为已驳回。
         */
        updateCancelRequestResult(
                cancelRequest,
                CancelRequestStatusEnum.REJECTED.getCode(),
                admin.getId(),
                handleDTO.getHandleResult(),
                now
        );

        CampusOrder updatedOrder =
                getExistingOrder(
                        order.getId()
                );

        /*
         * 4. 写状态恢复日志。
         */
        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.PLATFORM_PROCESSING.getCode(),
                restoreStatus,
                OrderEventTypeEnum.ADMIN_INTERVENE.getCode(),
                admin.getId(),
                "管理员驳回跑腿员取消申请，订单恢复原状态",
                handleDTO.getHandleResult()
        );

        OrderCancelRequest updatedRequest =
                getExistingCancelRequest(
                        cancelRequest.getId()
                );

        return toHandleVO(
                updatedRequest,
                updatedOrder,
                AdminCancelRequestHandleActionEnum.REJECT,
                null
        );
    }

    /**
     * 查找跑腿员申请取消前的订单状态。
     */
    private Integer findOriginalOrderStatus(
            OrderCancelRequest cancelRequest) {

        LambdaQueryWrapper<OrderStatusLog> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OrderStatusLog::getOrderId,
                cancelRequest.getOrderId()
        );

        /*
         * 申请取消时，订单会进入 PLATFORM_PROCESSING。
         */
        wrapper.eq(
                OrderStatusLog::getToStatus,
                OrderStatusEnum.PLATFORM_PROCESSING.getCode()
        );

        wrapper.eq(
                OrderStatusLog::getOperatorType,
                OrderOperatorTypeEnum.RUNNER.getCode()
        );

        wrapper.eq(
                OrderStatusLog::getOperatorId,
                cancelRequest.getRequesterId()
        );

        /*
         * AppRunnerOrderServiceImpl 申请取消时使用 CANCEL 事件。
         */
        wrapper.eq(
                OrderStatusLog::getEventType,
                OrderEventTypeEnum.CANCEL.getCode()
        );

        /*
         * 选择最近的一次申请取消状态日志。
         */
        wrapper.le(
                OrderStatusLog::getCreateTime,
                cancelRequest.getCreateTime()
                        .plusSeconds(5)
        );

        wrapper.orderByDesc(
                OrderStatusLog::getCreateTime
        );

        wrapper.orderByDesc(
                OrderStatusLog::getId
        );

        wrapper.last("LIMIT 1");

        OrderStatusLog applicationLog =
                orderStatusLogMapper.selectOne(
                        wrapper
                );

        if (applicationLog == null
                || applicationLog.getFromStatus() == null) {

            throw new BusinessException(
                    ErrorCodeEnum
                            .CANCEL_REQUEST_ORIGIN_STATUS_NOT_FOUND,
                    "未找到取消申请前的订单状态"
            );
        }

        Integer originalStatus =
                applicationLog.getFromStatus();

        /*
         * 跑腿员只有在以下状态才能申请取消。
         *
         * 禁止恢复成其他非法状态。
         */
        boolean validOriginalStatus =
                OrderStatusEnum.ACCEPTED
                        .getCode()
                        .equals(originalStatus)
                        || OrderStatusEnum.PICKED_UP
                        .getCode()
                        .equals(originalStatus)
                        || OrderStatusEnum.DELIVERING
                        .getCode()
                        .equals(originalStatus);

        if (!validOriginalStatus) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "取消申请前的订单状态不合法"
            );
        }

        return originalStatus;
    }

    /**
     * 驳回取消申请后恢复订单原状态。
     */
    private void updateOrderForRejectedCancel(
            OrderCancelRequest cancelRequest,
            CampusOrder order,
            Integer restoreStatus,
            Long adminId,
            LocalDateTime now) {

        Integer currentVersion =
                requireOrderVersion(order);

        LambdaUpdateWrapper<CampusOrder> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        wrapper.eq(
                CampusOrder::getRunnerId,
                cancelRequest.getRequesterId()
        );

        wrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );

        wrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.PLATFORM_PROCESSING.getCode()
        );

        wrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );

        wrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                restoreStatus
        );

        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        wrapper.set(
                CampusOrder::getUpdateUser,
                adminId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                campusOrderMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "订单状态已经发生变化，无法驳回取消申请"
            );
        }
    }

    // =========================================================
    // 5. 更新取消申请处理结果
    // =========================================================

    private void updateCancelRequestResult(
            OrderCancelRequest cancelRequest,
            Integer targetStatus,
            Long adminId,
            String handleResult,
            LocalDateTime now) {

        LambdaUpdateWrapper<OrderCancelRequest> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderCancelRequest::getId,
                cancelRequest.getId()
        );

        /*
         * 只有待处理状态才能更新。
         *
         * 即使已经通过 FOR UPDATE 锁定，
         * 这里仍增加状态条件作为第二层保护。
         */
        wrapper.eq(
                OrderCancelRequest::getCancelStatus,
                CancelRequestStatusEnum.PENDING.getCode()
        );

        wrapper.set(
                OrderCancelRequest::getCancelStatus,
                targetStatus
        );

        wrapper.set(
                OrderCancelRequest::getHandleUser,
                adminId
        );

        wrapper.set(
                OrderCancelRequest::getHandleTime,
                now
        );

        wrapper.set(
                OrderCancelRequest::getHandleResult,
                truncate(handleResult, 1000)
        );

        wrapper.set(
                OrderCancelRequest::getUpdateTime,
                now
        );

        wrapper.set(
                OrderCancelRequest::getUpdateUser,
                adminId
        );

        int rows =
                orderCancelRequestMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.CANCEL_REQUEST_STATUS_NOT_ALLOWED,
                    "取消申请状态已经变化，处理失败"
            );
        }
    }

    // =========================================================
    // 6. 申请、订单和资金校验
    // =========================================================

    /**
     * 校验取消申请与订单之间的关联和状态。
     */
    private void validateCancelRequestOrder(
            OrderCancelRequest cancelRequest,
            CampusOrder order) {

        if (!Objects.equals(
                cancelRequest.getOrderId(),
                order.getId())
                || !Objects.equals(
                cancelRequest.getOrderNo(),
                order.getOrderNo())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "取消申请与订单信息不一致"
            );
        }

        /*
         * 跑腿员申请取消后，订单必须处于平台处理中。
         */
        if (!OrderStatusEnum.PLATFORM_PROCESSING
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "订单当前不处于平台处理中"
            );
        }

        if (!Objects.equals(
                order.getRunnerId(),
                cancelRequest.getRequesterId())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "取消申请人不是当前订单跑腿员"
            );
        }

        if (!OrderPayStatusEnum.PAID
                .getCode()
                .equals(order.getPayStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "取消申请订单支付状态异常"
            );
        }

        if (!OrderFundStatusEnum.FROZEN
                .getCode()
                .equals(order.getFundStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "取消申请订单资金状态异常"
            );
        }
    }

    private OrderCancelRequest getExistingCancelRequest(
            Long cancelRequestId) {

        if (cancelRequestId == null
                || cancelRequestId <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消申请ID不合法"
            );
        }

        OrderCancelRequest cancelRequest =
                orderCancelRequestMapper.selectById(
                        cancelRequestId
                );

        if (cancelRequest == null
                || isDeleted(
                cancelRequest.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.CANCEL_REQUEST_NOT_FOUND,
                    "取消申请不存在"
            );
        }

        return cancelRequest;
    }

    private CampusOrder getExistingOrder(
            Long orderId) {

        CampusOrder order =
                campusOrderMapper.selectById(
                        orderId
                );

        if (order == null
                || isDeleted(order.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_NOT_FOUND,
                    "订单不存在"
            );
        }

        return order;
    }

    private OrderFundRecord getRequiredOrderFundRecord(
            Long orderId) {

        LambdaQueryWrapper<OrderFundRecord> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OrderFundRecord::getOrderId,
                orderId
        );

        wrapper.last("LIMIT 1");

        OrderFundRecord fundRecord =
                orderFundRecordMapper.selectOne(
                        wrapper
                );

        if (fundRecord == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录不存在"
            );
        }

        return fundRecord;
    }

    /**
     * 校验订单资金记录仍然处于完整冻结状态。
     */
    private void validateFrozenFundRecord(
            CampusOrder order,
            OrderFundRecord fundRecord) {

        if (!Objects.equals(
                fundRecord.getOrderId(),
                order.getId())
                || !Objects.equals(
                fundRecord.getOrderNo(),
                order.getOrderNo())
                || !Objects.equals(
                fundRecord.getUserId(),
                order.getUserId())
                || !Objects.equals(
                fundRecord.getRunnerId(),
                order.getRunnerId())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录关联信息不一致"
            );
        }

        if (!OrderFundStatusEnum.FROZEN
                .getCode()
                .equals(fundRecord.getFundStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金不是冻结状态"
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
                fundRecord.getFrozenAmount(),
                order.getOrderAmount())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单冻结金额与订单金额不一致"
            );
        }
    }

    private PaymentRecord getRequiredSuccessPayment(
            Long orderId) {

        PaymentRecord payment =
                findSuccessPayment(orderId);

        if (payment == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "未找到成功支付流水"
            );
        }

        return payment;
    }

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

    private Integer requireFundVersion(
            OrderFundRecord fundRecord) {

        if (fundRecord.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金版本号不能为空"
            );
        }

        return fundRecord.getVersion();
    }

    // =========================================================
    // 7. 管理员及数据权限
    // =========================================================

    private AdminUser getCurrentEnabledAdmin() {

        Object loginId =
                StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员未登录或登录已失效"
            );
        }

        Long adminId;

        try {
            adminId =
                    Long.valueOf(
                            loginId.toString()
                    );
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员登录身份不合法"
            );
        }

        AdminUser admin =
                adminUserMapper.selectById(
                        adminId
                );

        if (admin == null
                || isDeleted(admin.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_NOT_FOUND,
                    "管理员不存在"
            );
        }

        if (!ADMIN_STATUS_ENABLED.equals(
                admin.getAdminStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_DISABLED,
                    "管理员已被禁用"
            );
        }

        return admin;
    }

    private void checkAdminDataScope(
            AdminUser admin,
            Long schoolId,
            Long campusId) {

        if (SUPER_ADMIN_FLAG.equals(
                admin.getSuperAdminFlag())) {

            return;
        }

        if (!Objects.equals(
                admin.getSchoolId(),
                schoolId)
                || !Objects.equals(
                admin.getCampusId(),
                campusId)) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限访问其他学校或校区的数据"
            );
        }
    }

    private void applyAdminDataScope(
            LambdaQueryWrapper<OrderCancelRequest> wrapper,
            AdminUser admin,
            AdminCancelRequestPageQueryDTO queryDTO) {

        if (!SUPER_ADMIN_FLAG.equals(
                admin.getSuperAdminFlag())) {

            if (queryDTO.getSchoolId() != null
                    && !Objects.equals(
                    queryDTO.getSchoolId(),
                    admin.getSchoolId())) {

                throw new BusinessException(
                        ErrorCodeEnum.FORBIDDEN,
                        "无权限查询其他学校数据"
                );
            }

            if (queryDTO.getCampusId() != null
                    && !Objects.equals(
                    queryDTO.getCampusId(),
                    admin.getCampusId())) {

                throw new BusinessException(
                        ErrorCodeEnum.FORBIDDEN,
                        "无权限查询其他校区数据"
                );
            }

            wrapper.eq(
                    OrderCancelRequest::getSchoolId,
                    admin.getSchoolId()
            );

            wrapper.eq(
                    OrderCancelRequest::getCampusId,
                    admin.getCampusId()
            );

            return;
        }

        if (queryDTO.getSchoolId() != null) {
            wrapper.eq(
                    OrderCancelRequest::getSchoolId,
                    queryDTO.getSchoolId()
            );
        }

        if (queryDTO.getCampusId() != null) {
            wrapper.eq(
                    OrderCancelRequest::getCampusId,
                    queryDTO.getCampusId()
            );
        }
    }

    // =========================================================
    // 8. 分页批量查询与 VO 转换
    // =========================================================

    private Map<Long, CampusOrder> batchGetOrderMap(
            List<OrderCancelRequest> cancelRequests) {

        if (cancelRequests == null
                || cancelRequests.isEmpty()) {

            return Collections.emptyMap();
        }

        List<Long> orderIds =
                cancelRequests.stream()
                        .map(OrderCancelRequest::getOrderId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList();

        if (orderIds.isEmpty()) {
            return Collections.emptyMap();
        }

        List<CampusOrder> orders =
                campusOrderMapper.selectBatchIds(
                        orderIds
                );

        if (orders == null
                || orders.isEmpty()) {

            return Collections.emptyMap();
        }

        return orders.stream()
                .collect(
                        Collectors.toMap(
                                CampusOrder::getId,
                                Function.identity(),
                                (left, right) -> left,
                                HashMap::new
                        )
                );
    }

    private AdminCancelRequestPageVO toPageVO(
            OrderCancelRequest cancelRequest,
            CampusOrder order) {

        return AdminCancelRequestPageVO.builder()
                .cancelRequestId(
                        cancelRequest.getId()
                )
                .schoolId(
                        cancelRequest.getSchoolId()
                )
                .campusId(
                        cancelRequest.getCampusId()
                )
                .cancelNo(
                        cancelRequest.getCancelNo()
                )
                .orderId(
                        cancelRequest.getOrderId()
                )
                .orderNo(
                        cancelRequest.getOrderNo()
                )
                .requesterType(
                        cancelRequest.getRequesterType()
                )
                .requesterTypeText(
                        operatorTypeText(
                                cancelRequest.getRequesterType()
                        )
                )
                .requesterId(
                        cancelRequest.getRequesterId()
                )
                .cancelReasonType(
                        cancelRequest.getCancelReasonType()
                )
                .cancelReasonTypeText(
                        cancelReasonTypeText(
                                cancelRequest.getCancelReasonType()
                        )
                )
                .cancelReason(
                        cancelRequest.getCancelReason()
                )
                .cancelStatus(
                        cancelRequest.getCancelStatus()
                )
                .cancelStatusText(
                        cancelStatusText(
                                cancelRequest.getCancelStatus()
                        )
                )
                .handleUser(
                        cancelRequest.getHandleUser()
                )
                .handleTime(
                        cancelRequest.getHandleTime()
                )
                .handleResult(
                        cancelRequest.getHandleResult()
                )
                .orderStatus(
                        order == null
                                ? null
                                : order.getOrderStatus()
                )
                .orderStatusText(
                        order == null
                                ? "-"
                                : orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .payStatus(
                        order == null
                                ? null
                                : order.getPayStatus()
                )
                .payStatusText(
                        order == null
                                ? "-"
                                : payStatusText(
                                order.getPayStatus()
                        )
                )
                .fundStatus(
                        order == null
                                ? null
                                : order.getFundStatus()
                )
                .fundStatusText(
                        order == null
                                ? "-"
                                : fundStatusText(
                                order.getFundStatus()
                        )
                )
                .runnerId(
                        order == null
                                ? null
                                : order.getRunnerId()
                )
                .createTime(
                        cancelRequest.getCreateTime()
                )
                .updateTime(
                        cancelRequest.getUpdateTime()
                )
                .build();
    }

    private AdminCancelRequestHandleVO toHandleVO(
            OrderCancelRequest cancelRequest,
            CampusOrder order,
            AdminCancelRequestHandleActionEnum action,
            RefundRecord refund) {

        return AdminCancelRequestHandleVO.builder()
                .cancelRequestId(
                        cancelRequest.getId()
                )
                .cancelNo(
                        cancelRequest.getCancelNo()
                )
                .orderId(
                        order.getId()
                )
                .orderNo(
                        order.getOrderNo()
                )
                .handleAction(
                        action.getCode()
                )
                .cancelStatus(
                        cancelRequest.getCancelStatus()
                )
                .cancelStatusText(
                        cancelStatusText(
                                cancelRequest.getCancelStatus()
                        )
                )
                .orderStatus(
                        order.getOrderStatus()
                )
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .payStatus(
                        order.getPayStatus()
                )
                .payStatusText(
                        payStatusText(
                                order.getPayStatus()
                        )
                )
                .fundStatus(
                        order.getFundStatus()
                )
                .fundStatusText(
                        fundStatusText(
                                order.getFundStatus()
                        )
                )
                .refunded(
                        refund != null
                )
                .refundId(
                        refund == null
                                ? null
                                : refund.getId()
                )
                .refundNo(
                        refund == null
                                ? null
                                : refund.getRefundNo()
                )
                .refundAmount(
                        refund == null
                                ? null
                                : refund.getRefundAmount()
                )
                .handleUser(
                        cancelRequest.getHandleUser()
                )
                .handleTime(
                        cancelRequest.getHandleTime()
                )
                .handleResult(
                        cancelRequest.getHandleResult()
                )
                .build();
    }

    // =========================================================
    // 9. 参数规范化和校验
    // =========================================================

    private void normalizePageQuery(
            AdminCancelRequestPageQueryDTO queryDTO) {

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

        queryDTO.setCancelNo(
                trimToNull(
                        queryDTO.getCancelNo()
                )
        );

        queryDTO.setOrderNo(
                trimToNull(
                        queryDTO.getOrderNo()
                )
        );
    }

    private void validatePageQuery(
            AdminCancelRequestPageQueryDTO queryDTO) {

        if (queryDTO.getSchoolId() != null
                && queryDTO.getSchoolId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "学校ID不合法"
            );
        }

        if (queryDTO.getCampusId() != null
                && queryDTO.getCampusId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "校区ID不合法"
            );
        }

        if (queryDTO.getRequesterId() != null
                && queryDTO.getRequesterId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申请人ID不合法"
            );
        }

        if (queryDTO.getRequesterType() != null) {
            boolean validRequesterType =
                    OrderOperatorTypeEnum.USER
                            .getCode()
                            .equals(queryDTO.getRequesterType())
                            || OrderOperatorTypeEnum.RUNNER
                            .getCode()
                            .equals(queryDTO.getRequesterType())
                            || OrderOperatorTypeEnum.ADMIN
                            .getCode()
                            .equals(queryDTO.getRequesterType());

            if (!validRequesterType) {
                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "申请人类型不合法"
                );
            }
        }

        if (queryDTO.getCancelReasonType() != null
                && !CancelReasonTypeEnum.isValid(
                queryDTO.getCancelReasonType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消原因类型不合法"
            );
        }

        if (queryDTO.getCancelStatus() != null
                && !isValidCancelStatus(
                queryDTO.getCancelStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消申请状态不合法"
            );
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

    private void normalizeHandleDTO(
            AdminCancelRequestHandleDTO handleDTO) {

        handleDTO.setRequestId(
                trimToNull(
                        handleDTO.getRequestId()
                )
        );

        handleDTO.setHandleAction(
                trimToNull(
                        handleDTO.getHandleAction()
                )
        );

        if (handleDTO.getHandleAction() != null) {
            handleDTO.setHandleAction(
                    handleDTO.getHandleAction()
                            .toUpperCase()
            );
        }

        handleDTO.setHandleResult(
                trimToNull(
                        handleDTO.getHandleResult()
                )
        );
    }

    private void validateHandleDTO(
            AdminCancelRequestHandleDTO handleDTO) {

        if (!StringUtils.hasText(
                handleDTO.getRequestId())
                || handleDTO.getRequestId().length() < 8
                || handleDTO.getRequestId().length() > 64) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度必须在8至64位之间"
            );
        }

        if (!AdminCancelRequestHandleActionEnum
                .isValid(handleDTO.getHandleAction())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消申请处理动作不合法"
            );
        }

        if (!StringUtils.hasText(
                handleDTO.getHandleResult())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "处理结果不能为空"
            );
        }

        if (handleDTO.getHandleResult()
                .length() > 1000) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "处理结果不能超过1000位"
            );
        }
    }

    // =========================================================
    // 10. 状态日志
    // =========================================================

    private void saveStatusLog(
            CampusOrder order,
            Integer fromStatus,
            Integer toStatus,
            Integer eventType,
            Long adminId,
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
                OrderOperatorTypeEnum.ADMIN.getCode()
        );

        log.setOperatorId(
                adminId
        );

        log.setOperationDesc(
                truncate(operationDesc, 255)
        );

        log.setReason(
                truncate(reason, 255)
        );

        log.setCreateTime(
                LocalDateTime.now()
        );

        log.setUpdateTime(
                LocalDateTime.now()
        );

        log.setCreateUser(
                adminId
        );

        log.setUpdateUser(
                adminId
        );

        log.setDeleted(
                NOT_DELETED
        );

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

    // =========================================================
    // 11. 枚举文本转换
    // =========================================================

    private boolean isValidCancelStatus(
            Integer status) {

        if (status == null) {
            return false;
        }

        for (CancelRequestStatusEnum item
                : CancelRequestStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return true;
            }
        }

        return false;
    }

    private String cancelStatusText(
            Integer status) {

        if (status == null) {
            return "-";
        }

        for (CancelRequestStatusEnum item
                : CancelRequestStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String cancelReasonTypeText(
            Integer type) {

        if (type == null) {
            return "-";
        }

        for (CancelReasonTypeEnum item
                : CancelReasonTypeEnum.values()) {

            if (item.getCode().equals(type)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String operatorTypeText(
            Integer type) {

        if (type == null) {
            return "-";
        }

        for (OrderOperatorTypeEnum item
                : OrderOperatorTypeEnum.values()) {

            if (item.getCode().equals(type)) {
                return item.getDesc();
            }
        }

        return "-";
    }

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

    // =========================================================
    // 12. 金额与通用工具
    // =========================================================

    private boolean moneyEquals(
            BigDecimal left,
            BigDecimal right) {

        if (left == null || right == null) {
            return false;
        }

        return normalizeMoney(left)
                .compareTo(
                        normalizeMoney(right)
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

    private BigDecimal zeroMoney() {

        return BigDecimal.ZERO.setScale(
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

    private String truncate(
            String value,
            int maxLength) {

        String normalized =
                trimToNull(value);

        if (normalized == null) {
            return null;
        }

        if (normalized.length() <= maxLength) {
            return normalized;
        }

        return normalized.substring(
                0,
                maxLength
        );
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    /**
     * 生成请求参数摘要。
     */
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
                    "取消申请处理请求摘要生成失败"
            );
        }
    }
}