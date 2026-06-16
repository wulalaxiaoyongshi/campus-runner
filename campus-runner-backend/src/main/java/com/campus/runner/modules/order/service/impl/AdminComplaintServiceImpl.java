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
import com.campus.runner.modules.order.dto.AdminComplaintHandleDTO;
import com.campus.runner.modules.order.dto.AdminComplaintPageQueryDTO;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.entity.ComplaintEvidence;
import com.campus.runner.modules.order.entity.OrderComplaint;
import com.campus.runner.modules.order.entity.OrderFundRecord;
import com.campus.runner.modules.order.entity.OrderStatusLog;
import com.campus.runner.modules.order.entity.PlatformIncomeRecord;
import com.campus.runner.modules.order.enums.ComplaintEvidenceTypeEnum;
import com.campus.runner.modules.order.enums.ComplaintHandleActionEnum;
import com.campus.runner.modules.order.enums.ComplaintStatusEnum;
import com.campus.runner.modules.order.enums.ComplaintTypeEnum;
import com.campus.runner.modules.order.enums.OrderEventTypeEnum;
import com.campus.runner.modules.order.enums.OrderFundStatusEnum;
import com.campus.runner.modules.order.enums.OrderOperatorTypeEnum;
import com.campus.runner.modules.order.enums.OrderPayStatusEnum;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import com.campus.runner.modules.order.enums.PlatformIncomeStatusEnum;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.order.mapper.ComplaintEvidenceMapper;
import com.campus.runner.modules.order.mapper.OrderComplaintMapper;
import com.campus.runner.modules.order.mapper.OrderFundRecordMapper;
import com.campus.runner.modules.order.mapper.OrderStatusLogMapper;
import com.campus.runner.modules.order.mapper.PlatformIncomeRecordMapper;
import com.campus.runner.modules.order.service.AdminComplaintService;
import com.campus.runner.modules.order.support.OrderNoGenerator;
import com.campus.runner.modules.order.vo.AdminComplaintDetailVO;
import com.campus.runner.modules.order.vo.AdminComplaintHandleVO;
import com.campus.runner.modules.order.vo.AdminComplaintPageVO;
import com.campus.runner.modules.order.vo.ComplaintEvidenceVO;
import com.campus.runner.modules.payment.entity.PaymentRecord;
import com.campus.runner.modules.payment.entity.RefundRecord;
import com.campus.runner.modules.payment.enums.PaymentStatusEnum;
import com.campus.runner.modules.payment.enums.RefundChannelEnum;
import com.campus.runner.modules.payment.enums.RefundStatusEnum;
import com.campus.runner.modules.payment.mapper.PaymentRecordMapper;
import com.campus.runner.modules.payment.mapper.RefundRecordMapper;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import com.campus.runner.modules.runner.mapper.RunnerProfileMapper;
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
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 管理端投诉服务实现。
 *
 * 并发控制：
 * 1. order_complaint 没有 version，处理时使用 SELECT FOR UPDATE；
 * 2. campus_order 使用 version 乐观锁；
 * 3. order_fund_record 使用 version 乐观锁；
 * 4. wallet_account 使用 version 乐观锁；
 * 5. 幂等请求使用 idempotent_record。
 */
@Service
@RequiredArgsConstructor
public class AdminComplaintServiceImpl
        implements AdminComplaintService {

    private static final Integer ADMIN_STATUS_ENABLED = 1;
    private static final Integer SUPER_ADMIN = 1;

    private static final Long NOT_DELETED = 0L;

    private static final String ADMIN_COMPLAINT_HANDLE_KEY_PREFIX =
            "ADMIN_COMPLAINT:HANDLE:";

    private static final String ADMIN_COMPLAINT_HANDLE_OPERATION =
            "ADMIN_COMPLAINT_HANDLE";

    private static final String ADMIN_FILE_PREVIEW_PREFIX =
            "/admin-api/v1/files/";

    private final OrderComplaintMapper orderComplaintMapper;
    private final ComplaintEvidenceMapper complaintEvidenceMapper;

    private final CampusOrderMapper campusOrderMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;
    private final OrderFundRecordMapper orderFundRecordMapper;

    private final PaymentRecordMapper paymentRecordMapper;
    private final RefundRecordMapper refundRecordMapper;

    private final WalletAccountMapper walletAccountMapper;
    private final WalletFlowMapper walletFlowMapper;
    private final PlatformIncomeRecordMapper platformIncomeRecordMapper;
    private final RunnerProfileMapper runnerProfileMapper;

    private final AdminUserMapper adminUserMapper;

    private final IdempotentService idempotentService;
    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 投诉分页
    // =========================================================

    @Override
    public PageResult<AdminComplaintPageVO> pageComplaints(
            AdminComplaintPageQueryDTO queryDTO) {

        AdminUser admin =
                getCurrentEnabledAdmin();

        normalizePageQuery(queryDTO);
        validatePageQuery(queryDTO);

        LambdaQueryWrapper<OrderComplaint> wrapper =
                new LambdaQueryWrapper<>();

        applyAdminDataScope(
                wrapper,
                admin,
                queryDTO
        );

        if (StringUtils.hasText(
                queryDTO.getComplaintNo())) {

            wrapper.like(
                    OrderComplaint::getComplaintNo,
                    queryDTO.getComplaintNo().trim()
            );
        }

        if (StringUtils.hasText(
                queryDTO.getOrderNo())) {

            wrapper.like(
                    OrderComplaint::getOrderNo,
                    queryDTO.getOrderNo().trim()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    OrderComplaint::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getRunnerId() != null) {
            wrapper.eq(
                    OrderComplaint::getRunnerId,
                    queryDTO.getRunnerId()
            );
        }

        if (queryDTO.getComplaintType() != null) {
            wrapper.eq(
                    OrderComplaint::getComplaintType,
                    queryDTO.getComplaintType()
            );
        }

        if (queryDTO.getComplaintStatus() != null) {
            wrapper.eq(
                    OrderComplaint::getComplaintStatus,
                    queryDTO.getComplaintStatus()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    OrderComplaint::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    OrderComplaint::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByAsc(
                OrderComplaint::getComplaintStatus
        );

        wrapper.orderByDesc(
                OrderComplaint::getCreateTime
        );

        wrapper.orderByDesc(
                OrderComplaint::getId
        );

        IPage<OrderComplaint> page =
                orderComplaintMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AdminComplaintPageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toAdminComplaintPageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 2. 投诉详情
    // =========================================================

    @Override
    public AdminComplaintDetailVO getComplaintDetail(
            Long complaintId) {

        AdminUser admin =
                getCurrentEnabledAdmin();

        OrderComplaint complaint =
                getExistingComplaint(
                        complaintId
                );

        checkAdminDataScope(
                admin,
                complaint.getSchoolId(),
                complaint.getCampusId()
        );

        CampusOrder order =
                getExistingOrder(
                        complaint.getOrderId()
                );

        List<ComplaintEvidence> evidences =
                listComplaintEvidences(
                        complaint.getId()
                );

        return toAdminComplaintDetailVO(
                complaint,
                order,
                evidences
        );
    }

    // =========================================================
    // 3. 处理投诉
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminComplaintHandleVO handleComplaint(
            Long complaintId,
            AdminComplaintHandleDTO handleDTO) {

        AdminUser admin =
                getCurrentEnabledAdmin();

        normalizeHandleDTO(handleDTO);
        validateHandleDTO(handleDTO);

        /*
         * 先普通查询一次，用于生成幂等业务信息。
         * 真正处理时还会使用 FOR UPDATE 再查一次。
         */
        OrderComplaint complaint =
                getExistingComplaint(
                        complaintId
                );

        checkAdminDataScope(
                admin,
                complaint.getSchoolId(),
                complaint.getCampusId()
        );

        String idempotentKey =
                ADMIN_COMPLAINT_HANDLE_KEY_PREFIX
                        + admin.getId()
                        + ":"
                        + complaint.getId()
                        + ":"
                        + handleDTO.getRequestId();

        Map<String, Object> requestParams =
                new TreeMap<>();

        requestParams.put(
                "operationType",
                ADMIN_COMPLAINT_HANDLE_OPERATION
        );

        requestParams.put(
                "adminId",
                admin.getId()
        );

        requestParams.put(
                "complaintId",
                complaint.getId()
        );

        requestParams.put(
                "handleAction",
                handleDTO.getHandleAction()
        );

        requestParams.put(
                "refundAmount",
                normalizeMoney(
                        handleDTO.getRefundAmount()
                )
        );

        requestParams.put(
                "handleResult",
                handleDTO.getHandleResult()
        );

        String requestHash =
                buildRequestHash(requestParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .COMPLAINT_HANDLE
                        .getCode(),
                complaint.getId(),
                complaint.getComplaintNo(),
                requestHash,
                null,
                admin.getId(),
                AdminComplaintHandleVO.class,
                () -> doHandleComplaint(
                        complaint.getId(),
                        admin,
                        handleDTO
                )
        );
    }

    private AdminComplaintHandleVO doHandleComplaint(
            Long complaintId,
            AdminUser admin,
            AdminComplaintHandleDTO handleDTO) {

        /*
         * 投诉表没有 version，通过 FOR UPDATE 串行化处理。
         */
        OrderComplaint complaint =
                orderComplaintMapper.selectByIdForUpdate(
                        complaintId
                );

        if (complaint == null
                || isDeleted(complaint.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.COMPLAINT_NOT_FOUND,
                    "投诉记录不存在"
            );
        }

        checkAdminDataScope(
                admin,
                complaint.getSchoolId(),
                complaint.getCampusId()
        );

        if (!ComplaintStatusEnum.isActive(
                complaint.getComplaintStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.COMPLAINT_STATUS_NOT_ALLOWED,
                    "该投诉已经处理完成，不能重复处理"
            );
        }

        CampusOrder order =
                getExistingOrder(
                        complaint.getOrderId()
                );

        validateComplaintOrder(
                complaint,
                order
        );

        ComplaintHandleActionEnum action =
                ComplaintHandleActionEnum.fromCode(
                        handleDTO.getHandleAction()
                );

        return switch (action) {
            case REFUND -> handleRefund(
                    complaint,
                    order,
                    admin,
                    handleDTO,
                    false
            );

            case SETTLE -> handleSettle(
                    complaint,
                    order,
                    admin,
                    handleDTO
            );

            case REJECT -> handleReject(
                    complaint,
                    order,
                    admin,
                    handleDTO
            );

            case CLOSE -> handleRefund(
                    complaint,
                    order,
                    admin,
                    handleDTO,
                    true
            );
        };
    }

    // =========================================================
    // 处理动作：退款 / 关闭
    // =========================================================

    private AdminComplaintHandleVO handleRefund(
            OrderComplaint complaint,
            CampusOrder order,
            AdminUser admin,
            AdminComplaintHandleDTO handleDTO,
            boolean closeOrder) {

        BigDecimal refundAmount =
                resolveFullRefundAmount(
                        handleDTO.getRefundAmount(),
                        order.getOrderAmount()
                );

        PaymentRecord payment =
                getRequiredSuccessPayment(
                        order.getId()
                );

        /*
         * 正常情况下，一笔投诉处理前不应已有成功退款。
         */
        if (findSuccessRefund(order.getId())
                != null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单已存在成功退款流水，无法重复退款"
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

        Integer targetOrderStatus =
                closeOrder
                        ? OrderStatusEnum.CLOSED.getCode()
                        : OrderStatusEnum.CANCELED.getCode();

        LocalDateTime now =
                LocalDateTime.now();

        updateOrderForRefund(
                order,
                admin.getId(),
                targetOrderStatus,
                handleDTO.getHandleResult(),
                now
        );

        RefundRecord refund =
                createComplaintRefund(
                        complaint,
                        order,
                        payment,
                        refundAmount,
                        admin.getId(),
                        handleDTO.getRequestId(),
                        handleDTO.getHandleResult(),
                        now
                );

        refundOrderFundRecord(
                fundRecord,
                admin.getId(),
                now
        );

        Integer targetComplaintStatus =
                closeOrder
                        ? ComplaintStatusEnum.CLOSED.getCode()
                        : ComplaintStatusEnum.REFUNDED.getCode();

        updateComplaintResult(
                complaint,
                targetComplaintStatus,
                admin.getId(),
                handleDTO.getHandleResult(),
                refundAmount,
                now
        );

        CampusOrder updatedOrder =
                getExistingOrder(
                        order.getId()
                );

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.COMPLAINT_PROCESSING.getCode(),
                targetOrderStatus,
                closeOrder
                        ? OrderEventTypeEnum.CLOSE.getCode()
                        : OrderEventTypeEnum.ADMIN_INTERVENE.getCode(),
                admin.getId(),
                closeOrder
                        ? "管理员关闭投诉订单并全额退款"
                        : "管理员处理投诉并全额退款",
                handleDTO.getHandleResult()
        );

        OrderComplaint updatedComplaint =
                getExistingComplaint(
                        complaint.getId()
                );

        return toAdminComplaintHandleVO(
                updatedComplaint,
                updatedOrder,
                closeOrder
                        ? ComplaintHandleActionEnum.CLOSE
                        : ComplaintHandleActionEnum.REFUND,
                refund,
                null
        );
    }

    /**
     * 退款和关闭都先把订单资金退还。
     */
    private void updateOrderForRefund(
            CampusOrder order,
            Long adminId,
            Integer targetOrderStatus,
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
                CampusOrder::getVersion,
                currentVersion
        );

        wrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.COMPLAINT_PROCESSING.getCode()
        );

        wrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );

        wrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        wrapper.eq(
                CampusOrder::getRunnerId,
                order.getRunnerId()
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                targetOrderStatus
        );

        wrapper.set(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.REFUNDED.getCode()
        );

        wrapper.set(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.REFUNDED.getCode()
        );

        if (OrderStatusEnum.CANCELED
                .getCode()
                .equals(targetOrderStatus)) {

            wrapper.set(
                    CampusOrder::getCancelTime,
                    now
            );

            wrapper.set(
                    CampusOrder::getCancelReason,
                    truncate(
                            "投诉处理退款："
                                    + handleResult,
                            500
                    )
            );

        } else {
            wrapper.set(
                    CampusOrder::getCloseReason,
                    truncate(
                            "投诉处理关闭："
                                    + handleResult,
                            500
                    )
            );
        }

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
                    "订单状态已经发生变化，投诉退款失败"
            );
        }
    }

    private RefundRecord createComplaintRefund(
            OrderComplaint complaint,
            CampusOrder order,
            PaymentRecord payment,
            BigDecimal refundAmount,
            Long adminId,
            String requestId,
            String refundReason,
            LocalDateTime now) {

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
                RefundChannelEnum.MOCK.getCode()
        );

        refund.setRefundAmount(
                refundAmount
        );

        refund.setRefundStatus(
                RefundStatusEnum.SUCCESS.getCode()
        );

        refund.setRefundReason(
                truncate(
                        "投诉单"
                                + complaint.getComplaintNo()
                                + "："
                                + refundReason,
                        500
                )
        );

        refund.setRequestId(
                requestId
        );

        refund.setSuccessKey(
                order.getOrderNo()
        );

        refund.setTransactionRefundId(
                "MOCK-COMPLAINT-REFUND-"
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
                        "投诉退款流水保存失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单退款流水已存在，投诉处理失败"
            );
        }

        return refund;
    }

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
                    "订单资金状态已经变化，无法退款"
            );
        }
    }

    // =========================================================
    // 处理动作：结算
    // =========================================================

    private AdminComplaintHandleVO handleSettle(
            OrderComplaint complaint,
            CampusOrder order,
            AdminUser admin,
            AdminComplaintHandleDTO handleDTO) {

        rejectUnexpectedRefundAmount(
                handleDTO.getRefundAmount()
        );

        if (order.getRunnerId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "订单没有跑腿员，无法结算"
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

        if (!Objects.equals(
                fundRecord.getRunnerId(),
                order.getRunnerId())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录中的跑腿员不一致"
            );
        }

        SettlementResult existingSettlement =
                findExistingSettlement(order);

        if (existingSettlement.getWalletFlowId() != null
                || existingSettlement.getPlatformIncomeId() != null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单已经存在结算记录，无法重复结算"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        updateOrderForSettlement(
                order,
                admin.getId(),
                now
        );

        settleOrderFundRecord(
                fundRecord,
                order,
                admin.getId(),
                now
        );

        SettlementResult settlementResult =
                settleWalletAndPlatformIncome(
                        order,
                        admin.getId(),
                        now
                );

        updateRunnerCompletedStats(
                order.getRunnerId(),
                admin.getId(),
                now
        );

        updateComplaintResult(
                complaint,
                ComplaintStatusEnum.SETTLED.getCode(),
                admin.getId(),
                handleDTO.getHandleResult(),
                zeroMoney(),
                now
        );

        CampusOrder updatedOrder =
                getExistingOrder(
                        order.getId()
                );

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.COMPLAINT_PROCESSING.getCode(),
                OrderStatusEnum.COMPLETED.getCode(),
                OrderEventTypeEnum.ADMIN_INTERVENE.getCode(),
                admin.getId(),
                "管理员处理投诉并完成订单结算",
                handleDTO.getHandleResult()
        );

        OrderComplaint updatedComplaint =
                getExistingComplaint(
                        complaint.getId()
                );

        return toAdminComplaintHandleVO(
                updatedComplaint,
                updatedOrder,
                ComplaintHandleActionEnum.SETTLE,
                null,
                settlementResult
        );
    }

    private void updateOrderForSettlement(
            CampusOrder order,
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
                CampusOrder::getVersion,
                currentVersion
        );

        wrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.COMPLAINT_PROCESSING.getCode()
        );

        wrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );

        wrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        wrapper.eq(
                CampusOrder::getRunnerId,
                order.getRunnerId()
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
                    "订单状态已经变化，投诉结算失败"
            );
        }
    }

    private void settleOrderFundRecord(
            OrderFundRecord fundRecord,
            CampusOrder order,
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
                    "订单资金状态已经变化，无法结算"
            );
        }
    }

    private SettlementResult settleWalletAndPlatformIncome(
            CampusOrder order,
            Long adminId,
            LocalDateTime now) {

        BigDecimal runnerIncome =
                normalizeMoney(
                        order.getRunnerIncomeAmount()
                );

        BigDecimal platformIncome =
                normalizeMoney(
                        order.getPlatformCommissionAmount()
                );

        validateSettlementAmounts(
                order,
                runnerIncome,
                platformIncome
        );

        WalletAccount wallet =
                getOrCreateWallet(
                        order.getRunnerId(),
                        order.getSchoolId(),
                        order.getCampusId(),
                        adminId,
                        now
                );

        if (wallet.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "钱包版本号不能为空"
            );
        }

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

        LambdaUpdateWrapper<WalletAccount> walletWrapper =
                new LambdaUpdateWrapper<>();

        walletWrapper.eq(
                WalletAccount::getId,
                wallet.getId()
        );

        walletWrapper.eq(
                WalletAccount::getUserId,
                order.getRunnerId()
        );

        walletWrapper.eq(
                WalletAccount::getVersion,
                wallet.getVersion()
        );

        walletWrapper.set(
                WalletAccount::getAvailableBalance,
                availableAfter
        );

        walletWrapper.set(
                WalletAccount::getTotalIncome,
                totalIncomeAfter
        );

        walletWrapper.set(
                WalletAccount::getUpdateTime,
                now
        );

        walletWrapper.set(
                WalletAccount::getUpdateUser,
                adminId
        );

        walletWrapper.setSql(
                "version = version + 1"
        );

        int walletRows =
                walletAccountMapper.update(
                        null,
                        walletWrapper
                );

        if (walletRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "跑腿员钱包已经发生变化，请重试"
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
                "投诉处理完成，跑腿员收入入账"
        );

        walletFlow.setCreateTime(now);
        walletFlow.setUpdateTime(now);

        walletFlow.setCreateUser(adminId);
        walletFlow.setUpdateUser(adminId);

        walletFlow.setDeleted(NOT_DELETED);

        try {
            int rows =
                    walletFlowMapper.insert(
                            walletFlow
                    );

            if (rows != 1
                    || walletFlow.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "钱包流水保存失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单钱包流水已存在，无法重复结算"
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
                normalizeMoney(
                        order.getOrderAmount()
                )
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
                "投诉处理完成，平台抽成入账"
        );

        incomeRecord.setCreateTime(now);
        incomeRecord.setUpdateTime(now);

        incomeRecord.setCreateUser(adminId);
        incomeRecord.setUpdateUser(adminId);

        incomeRecord.setDeleted(NOT_DELETED);

        try {
            int rows =
                    platformIncomeRecordMapper.insert(
                            incomeRecord
                    );

            if (rows != 1
                    || incomeRecord.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "平台收入记录保存失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "平台收入记录已存在，无法重复结算"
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

    // =========================================================
    // 处理动作：驳回
    // =========================================================

    private AdminComplaintHandleVO handleReject(
            OrderComplaint complaint,
            CampusOrder order,
            AdminUser admin,
            AdminComplaintHandleDTO handleDTO) {

        rejectUnexpectedRefundAmount(
                handleDTO.getRefundAmount()
        );

        LocalDateTime now =
                LocalDateTime.now();

        Integer currentVersion =
                requireOrderVersion(order);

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
                OrderStatusEnum.COMPLAINT_PROCESSING.getCode()
        );

        wrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );

        wrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        wrapper.eq(
                CampusOrder::getRunnerId,
                order.getRunnerId()
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_CONFIRM.getCode()
        );

        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        wrapper.set(
                CampusOrder::getUpdateUser,
                admin.getId()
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
                    "订单状态已经发生变化，无法驳回投诉"
            );
        }

        updateComplaintResult(
                complaint,
                ComplaintStatusEnum.REJECTED.getCode(),
                admin.getId(),
                handleDTO.getHandleResult(),
                zeroMoney(),
                now
        );

        CampusOrder updatedOrder =
                getExistingOrder(
                        order.getId()
                );

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.COMPLAINT_PROCESSING.getCode(),
                OrderStatusEnum.WAIT_CONFIRM.getCode(),
                OrderEventTypeEnum.ADMIN_INTERVENE.getCode(),
                admin.getId(),
                "管理员驳回投诉，订单恢复待确认",
                handleDTO.getHandleResult()
        );

        OrderComplaint updatedComplaint =
                getExistingComplaint(
                        complaint.getId()
                );

        return toAdminComplaintHandleVO(
                updatedComplaint,
                updatedOrder,
                ComplaintHandleActionEnum.REJECT,
                null,
                null
        );
    }

    // =========================================================
    // 投诉记录更新
    // =========================================================

    private void updateComplaintResult(
            OrderComplaint complaint,
            Integer targetStatus,
            Long adminId,
            String handleResult,
            BigDecimal refundAmount,
            LocalDateTime now) {

        LambdaUpdateWrapper<OrderComplaint> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderComplaint::getId,
                complaint.getId()
        );

        wrapper.eq(
                OrderComplaint::getComplaintStatus,
                complaint.getComplaintStatus()
        );

        wrapper.in(
                OrderComplaint::getComplaintStatus,
                ComplaintStatusEnum.PENDING.getCode(),
                ComplaintStatusEnum.PROCESSING.getCode()
        );

        wrapper.eq(
                OrderComplaint::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                OrderComplaint::getComplaintStatus,
                targetStatus
        );

        wrapper.set(
                OrderComplaint::getHandleUser,
                adminId
        );

        wrapper.set(
                OrderComplaint::getHandleTime,
                now
        );

        wrapper.set(
                OrderComplaint::getHandleResult,
                truncate(handleResult, 1000)
        );

        wrapper.set(
                OrderComplaint::getRefundAmount,
                normalizeMoney(
                        refundAmount
                )
        );

        wrapper.set(
                OrderComplaint::getUpdateTime,
                now
        );

        wrapper.set(
                OrderComplaint::getUpdateUser,
                adminId
        );

        int rows =
                orderComplaintMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.COMPLAINT_STATUS_NOT_ALLOWED,
                    "投诉状态已经发生变化，处理失败"
            );
        }
    }

    // =========================================================
    // 订单、资金和支付校验
    // =========================================================

    private void validateComplaintOrder(
            OrderComplaint complaint,
            CampusOrder order) {

        if (!Objects.equals(
                complaint.getOrderId(),
                order.getId())
                || !Objects.equals(
                complaint.getOrderNo(),
                order.getOrderNo())
                || !Objects.equals(
                complaint.getUserId(),
                order.getUserId())
                || !Objects.equals(
                complaint.getRunnerId(),
                order.getRunnerId())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "投诉记录与订单信息不一致"
            );
        }

        if (!OrderStatusEnum.COMPLAINT_PROCESSING
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "订单当前不处于投诉处理中"
            );
        }

        if (!OrderPayStatusEnum.PAID
                .getCode()
                .equals(order.getPayStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "投诉订单支付状态异常"
            );
        }

        if (!OrderFundStatusEnum.FROZEN
                .getCode()
                .equals(order.getFundStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "投诉订单资金状态异常"
            );
        }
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
                order.getUserId())) {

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
                order.getOrderAmount())
                || !moneyEquals(
                fundRecord.getFrozenAmount(),
                order.getOrderAmount())
                || !moneyEquals(
                fundRecord.getRunnerIncomeAmount(),
                order.getRunnerIncomeAmount())
                || !moneyEquals(
                fundRecord.getPlatformCommissionAmount(),
                order.getPlatformCommissionAmount())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金金额快照不一致"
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
    // 钱包和平台收入辅助
    // =========================================================

    private SettlementResult findExistingSettlement(
            CampusOrder order) {

        SettlementResult result =
                new SettlementResult();

        LambdaQueryWrapper<WalletFlow> flowWrapper =
                new LambdaQueryWrapper<>();

        flowWrapper.eq(
                WalletFlow::getRelatedOrderId,
                order.getId()
        );

        flowWrapper.eq(
                WalletFlow::getFlowType,
                WalletFlowTypeEnum.ORDER_INCOME.getCode()
        );

        flowWrapper.eq(
                WalletFlow::getFlowStatus,
                WalletFlowStatusEnum.SUCCESS.getCode()
        );

        flowWrapper.orderByDesc(
                WalletFlow::getId
        );

        flowWrapper.last("LIMIT 1");

        WalletFlow walletFlow =
                walletFlowMapper.selectOne(
                        flowWrapper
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
            Long adminId,
            LocalDateTime now) {

        WalletAccount wallet =
                walletAccountMapper.selectByUserId(
                        runnerId
                );

        if (wallet != null) {
            return wallet;
        }

        WalletAccount newWallet =
                new WalletAccount();

        newWallet.setSchoolId(schoolId);
        newWallet.setCampusId(campusId);

        newWallet.setAccountNo(
                OrderNoGenerator.walletNo()
        );

        newWallet.setUserId(runnerId);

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

        newWallet.setCreateUser(adminId);
        newWallet.setUpdateUser(adminId);

        newWallet.setDeleted(NOT_DELETED);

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
                    walletAccountMapper.selectByUserId(
                            runnerId
                    );

            if (concurrentWallet == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "跑腿员钱包并发创建失败"
                );
            }

            return concurrentWallet;
        }
    }

    private void updateRunnerCompletedStats(
            Long runnerId,
            Long adminId,
            LocalDateTime now) {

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
                now
        );

        wrapper.set(
                RunnerProfile::getUpdateUser,
                adminId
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
    // 管理员和数据权限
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

        if (SUPER_ADMIN.equals(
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
            LambdaQueryWrapper<OrderComplaint> wrapper,
            AdminUser admin,
            AdminComplaintPageQueryDTO queryDTO) {

        if (!SUPER_ADMIN.equals(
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
                    OrderComplaint::getSchoolId,
                    admin.getSchoolId()
            );

            wrapper.eq(
                    OrderComplaint::getCampusId,
                    admin.getCampusId()
            );

            return;
        }

        if (queryDTO.getSchoolId() != null) {
            wrapper.eq(
                    OrderComplaint::getSchoolId,
                    queryDTO.getSchoolId()
            );
        }

        if (queryDTO.getCampusId() != null) {
            wrapper.eq(
                    OrderComplaint::getCampusId,
                    queryDTO.getCampusId()
            );
        }
    }

    // =========================================================
    // 查询和转换
    // =========================================================

    private OrderComplaint getExistingComplaint(
            Long complaintId) {

        if (complaintId == null
                || complaintId <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉ID不合法"
            );
        }

        OrderComplaint complaint =
                orderComplaintMapper.selectById(
                        complaintId
                );

        if (complaint == null
                || isDeleted(complaint.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.COMPLAINT_NOT_FOUND,
                    "投诉记录不存在"
            );
        }

        return complaint;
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

    private List<ComplaintEvidence> listComplaintEvidences(
            Long complaintId) {

        LambdaQueryWrapper<ComplaintEvidence> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                ComplaintEvidence::getComplaintId,
                complaintId
        );

        wrapper.orderByAsc(
                ComplaintEvidence::getCreateTime
        );

        wrapper.orderByAsc(
                ComplaintEvidence::getId
        );

        List<ComplaintEvidence> records =
                complaintEvidenceMapper.selectList(
                        wrapper
                );

        return records == null
                ? Collections.emptyList()
                : records;
    }

    private AdminComplaintPageVO toAdminComplaintPageVO(
            OrderComplaint complaint) {

        return AdminComplaintPageVO.builder()
                .complaintId(complaint.getId())
                .schoolId(complaint.getSchoolId())
                .campusId(complaint.getCampusId())
                .complaintNo(complaint.getComplaintNo())
                .orderId(complaint.getOrderId())
                .orderNo(complaint.getOrderNo())
                .userId(complaint.getUserId())
                .runnerId(complaint.getRunnerId())
                .complaintType(complaint.getComplaintType())
                .complaintTypeText(
                        complaintTypeText(
                                complaint.getComplaintType()
                        )
                )
                .complaintContent(
                        complaint.getComplaintContent()
                )
                .complaintStatus(
                        complaint.getComplaintStatus()
                )
                .complaintStatusText(
                        complaintStatusText(
                                complaint.getComplaintStatus()
                        )
                )
                .refundAmount(
                        complaint.getRefundAmount()
                )
                .penaltyAmount(
                        complaint.getPenaltyAmount()
                )
                .handleUser(
                        complaint.getHandleUser()
                )
                .handleTime(
                        complaint.getHandleTime()
                )
                .createTime(
                        complaint.getCreateTime()
                )
                .build();
    }

    private AdminComplaintDetailVO toAdminComplaintDetailVO(
            OrderComplaint complaint,
            CampusOrder order,
            List<ComplaintEvidence> evidences) {

        List<ComplaintEvidenceVO> evidenceVOs =
                evidences.stream()
                        .map(this::toComplaintEvidenceVO)
                        .toList();

        return AdminComplaintDetailVO.builder()
                .complaintId(complaint.getId())
                .schoolId(complaint.getSchoolId())
                .campusId(complaint.getCampusId())
                .complaintNo(complaint.getComplaintNo())
                .orderId(complaint.getOrderId())
                .orderNo(complaint.getOrderNo())
                .userId(complaint.getUserId())
                .runnerId(complaint.getRunnerId())
                .complaintType(complaint.getComplaintType())
                .complaintTypeText(
                        complaintTypeText(
                                complaint.getComplaintType()
                        )
                )
                .complaintContent(
                        complaint.getComplaintContent()
                )
                .complaintStatus(
                        complaint.getComplaintStatus()
                )
                .complaintStatusText(
                        complaintStatusText(
                                complaint.getComplaintStatus()
                        )
                )
                .handleUser(complaint.getHandleUser())
                .handleTime(complaint.getHandleTime())
                .handleResult(complaint.getHandleResult())
                .refundAmount(complaint.getRefundAmount())
                .penaltyAmount(complaint.getPenaltyAmount())
                .createTime(complaint.getCreateTime())
                .updateTime(complaint.getUpdateTime())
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
                .orderAmount(order.getOrderAmount())
                .runnerIncomeAmount(
                        order.getRunnerIncomeAmount()
                )
                .platformCommissionAmount(
                        order.getPlatformCommissionAmount()
                )
                .evidences(evidenceVOs)
                .build();
    }

    private ComplaintEvidenceVO toComplaintEvidenceVO(
            ComplaintEvidence evidence) {

        return ComplaintEvidenceVO.builder()
                .evidenceId(evidence.getId())
                .fileId(evidence.getFileId())
                .evidenceType(evidence.getEvidenceType())
                .evidenceTypeText(
                        evidenceTypeText(
                                evidence.getEvidenceType()
                        )
                )
                .uploaderId(evidence.getUploaderId())
                .uploaderType(evidence.getUploaderType())
                .evidenceRemark(evidence.getEvidenceRemark())
                .previewUrl(
                        ADMIN_FILE_PREVIEW_PREFIX
                                + evidence.getFileId()
                                + "/preview"
                )
                .createTime(evidence.getCreateTime())
                .build();
    }

    private AdminComplaintHandleVO toAdminComplaintHandleVO(
            OrderComplaint complaint,
            CampusOrder order,
            ComplaintHandleActionEnum action,
            RefundRecord refund,
            SettlementResult settlement) {

        return AdminComplaintHandleVO.builder()
                .complaintId(complaint.getId())
                .complaintNo(complaint.getComplaintNo())
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .complaintStatus(
                        complaint.getComplaintStatus()
                )
                .complaintStatusText(
                        complaintStatusText(
                                complaint.getComplaintStatus()
                        )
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
                .refunded(refund != null)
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
                                ? complaint.getRefundAmount()
                                : refund.getRefundAmount()
                )
                .walletFlowId(
                        settlement == null
                                ? null
                                : settlement.getWalletFlowId()
                )
                .platformIncomeId(
                        settlement == null
                                ? null
                                : settlement.getPlatformIncomeId()
                )
                .handleUser(
                        complaint.getHandleUser()
                )
                .handleTime(
                        complaint.getHandleTime()
                )
                .handleResult(
                        complaint.getHandleResult()
                )
                .handleAction(action.getCode())
                .build();
    }

    // =========================================================
    // 参数校验
    // =========================================================

    private void normalizePageQuery(
            AdminComplaintPageQueryDTO queryDTO) {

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

        queryDTO.setComplaintNo(
                trimToNull(
                        queryDTO.getComplaintNo()
                )
        );

        queryDTO.setOrderNo(
                trimToNull(
                        queryDTO.getOrderNo()
                )
        );
    }

    private void validatePageQuery(
            AdminComplaintPageQueryDTO queryDTO) {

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

        if (queryDTO.getUserId() != null
                && queryDTO.getUserId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "用户ID不合法"
            );
        }

        if (queryDTO.getRunnerId() != null
                && queryDTO.getRunnerId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "跑腿员ID不合法"
            );
        }

        if (queryDTO.getComplaintType() != null
                && !ComplaintTypeEnum.isValid(
                queryDTO.getComplaintType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉类型不合法"
            );
        }

        if (queryDTO.getComplaintStatus() != null
                && !ComplaintStatusEnum.isValid(
                queryDTO.getComplaintStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉状态不合法"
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
            AdminComplaintHandleDTO handleDTO) {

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

        handleDTO.setRefundAmount(
                normalizeMoney(
                        handleDTO.getRefundAmount()
                )
        );
    }

    private void validateHandleDTO(
            AdminComplaintHandleDTO handleDTO) {

        if (!StringUtils.hasText(
                handleDTO.getRequestId())
                || handleDTO.getRequestId().length() < 8
                || handleDTO.getRequestId().length() > 64) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度必须在8至64位之间"
            );
        }

        if (!ComplaintHandleActionEnum.isValid(
                handleDTO.getHandleAction())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉处理动作不合法"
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

    private BigDecimal resolveFullRefundAmount(
            BigDecimal requestAmount,
            BigDecimal orderAmount) {

        BigDecimal normalizedOrderAmount =
                normalizeMoney(orderAmount);

        if (normalizedOrderAmount == null
                || normalizedOrderAmount.compareTo(
                BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单金额不合法"
            );
        }

        if (requestAmount == null
                || requestAmount.compareTo(
                BigDecimal.ZERO) == 0) {

            return normalizedOrderAmount;
        }

        BigDecimal normalizedRequestAmount =
                normalizeMoney(requestAmount);

        if (normalizedRequestAmount.compareTo(
                normalizedOrderAmount) != 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "当前版本只支持全额退款"
            );
        }

        return normalizedRequestAmount;
    }

    private void rejectUnexpectedRefundAmount(
            BigDecimal refundAmount) {

        if (refundAmount != null
                && refundAmount.compareTo(
                BigDecimal.ZERO) != 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "当前处理动作不能填写退款金额"
            );
        }
    }

    // =========================================================
    // 状态日志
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

        log.setSchoolId(order.getSchoolId());
        log.setCampusId(order.getCampusId());

        log.setOrderId(order.getId());
        log.setOrderNo(order.getOrderNo());

        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);

        log.setEventType(eventType);

        log.setOperatorType(
                OrderOperatorTypeEnum.ADMIN.getCode()
        );

        log.setOperatorId(adminId);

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

        log.setCreateUser(adminId);
        log.setUpdateUser(adminId);

        log.setDeleted(NOT_DELETED);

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
    // 枚举文本
    // =========================================================

    private String complaintTypeText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (ComplaintTypeEnum item
                : ComplaintTypeEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String complaintStatusText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (ComplaintStatusEnum item
                : ComplaintStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String evidenceTypeText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (ComplaintEvidenceTypeEnum item
                : ComplaintEvidenceTypeEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String orderStatusText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (OrderStatusEnum item
                : OrderStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String payStatusText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (OrderPayStatusEnum item
                : OrderPayStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String fundStatusText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (OrderFundStatusEnum item
                : OrderFundStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    // =========================================================
    // 金额和通用工具
    // =========================================================

    private void validateSettlementAmounts(
            CampusOrder order,
            BigDecimal runnerIncome,
            BigDecimal platformIncome) {

        BigDecimal orderAmount =
                normalizeMoney(
                        order.getOrderAmount()
                );

        if (orderAmount == null
                || runnerIncome == null
                || platformIncome == null
                || runnerIncome.compareTo(
                BigDecimal.ZERO) < 0
                || platformIncome.compareTo(
                BigDecimal.ZERO) < 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单结算金额不合法"
            );
        }

        BigDecimal total =
                runnerIncome
                        .add(platformIncome)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        if (total.compareTo(orderAmount) != 0) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单结算金额拆分不一致"
            );
        }
    }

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

    private BigDecimal safeMoney(
            BigDecimal value) {

        return value == null
                ? zeroMoney()
                : normalizeMoney(value);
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

        return normalized.length() <= maxLength
                ? normalized
                : normalized.substring(
                0,
                maxLength
        );
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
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
                    "投诉处理请求摘要生成失败"
            );
        }
    }

    @Data
    private static class SettlementResult {

        private Long walletFlowId;

        private Long platformIncomeId;
    }
}