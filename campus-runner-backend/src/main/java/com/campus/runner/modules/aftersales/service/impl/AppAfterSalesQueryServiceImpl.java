package com.campus.runner.modules.aftersales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.aftersales.dto.AfterSalesCaseCreateCommand;
import com.campus.runner.modules.aftersales.dto.AfterSalesCasePageQueryDTO;
import com.campus.runner.modules.aftersales.dto.CancelRequestPageQueryDTO;
import com.campus.runner.modules.aftersales.dto.RefundRecordPageQueryDTO;
import com.campus.runner.modules.aftersales.entity.AfterSalesCase;
import com.campus.runner.modules.aftersales.enums.*;
import com.campus.runner.modules.aftersales.mapper.AfterSalesCaseMapper;
import com.campus.runner.modules.aftersales.service.AfterSalesCoreService;
import com.campus.runner.modules.aftersales.service.AppAfterSalesQueryService;
import com.campus.runner.modules.aftersales.vo.*;
import com.campus.runner.modules.order.entity.OrderCancelRequest;
import com.campus.runner.modules.order.entity.OrderComplaint;
import com.campus.runner.modules.order.mapper.OrderCancelRequestMapper;
import com.campus.runner.modules.order.mapper.OrderComplaintMapper;
import com.campus.runner.modules.payment.entity.RefundRecord;
import com.campus.runner.modules.payment.mapper.RefundRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * App 端售后进度查询服务实现。
 *
 * 企业级关键点：
 * 1. App 端只能看和自己有关的取消申请、退款、售后案件。
 * 2. 查询取消申请/退款时，会自动补建 after_sales_case，兼容历史数据。
 * 3. 统一售后中心只展示 applicant_id 或 respondent_id 等于当前用户的案件。
 * 4. 售后详情只返回用户可见时间线，不返回后台内部备注。
 */
@Service
@RequiredArgsConstructor
public class AppAfterSalesQueryServiceImpl
        implements AppAfterSalesQueryService {

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long NOT_DELETED = 0L;

    private static final int DEFAULT_PAGE_NO = 1;

    private static final int DEFAULT_PAGE_SIZE = 10;

    private static final int MAX_PAGE_SIZE = 100;

    /**
     * 取消申请状态：
     * 0待处理，1已同意，2已拒绝，3已撤销。
     */
    private static final Integer CANCEL_STATUS_PENDING = 0;

    private static final Integer CANCEL_STATUS_APPROVED = 1;

    private static final Integer CANCEL_STATUS_REJECTED = 2;

    private static final Integer CANCEL_STATUS_REVOKED = 3;

    /**
     * 退款状态：
     * 0处理中，1退款成功，2退款失败。
     */
    private static final Integer REFUND_STATUS_PROCESSING = 0;

    private static final Integer REFUND_STATUS_SUCCESS = 1;

    private static final Integer REFUND_STATUS_FAILED = 2;

    /**
     * 投诉状态：
     * 0待处理，1处理中，2已退款，3已结算，4已驳回，5已关闭。
     */
    private static final Integer COMPLAINT_STATUS_PENDING = 0;

    private static final Integer COMPLAINT_STATUS_PROCESSING = 1;

    private static final Integer COMPLAINT_STATUS_REFUNDED = 2;

    private static final Integer COMPLAINT_STATUS_SETTLED = 3;

    private static final Integer COMPLAINT_STATUS_REJECTED = 4;

    private static final Integer COMPLAINT_STATUS_CLOSED = 5;

    private final OrderCancelRequestMapper orderCancelRequestMapper;

    private final RefundRecordMapper refundRecordMapper;

    private final OrderComplaintMapper orderComplaintMapper;

    private final AfterSalesCaseMapper afterSalesCaseMapper;

    private final AfterSalesCoreService afterSalesCoreService;

    // =========================================================
    // 1. 我的订单取消申请分页
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PageResult<CancelRequestPageVO> pageMyCancelRequests(
            CancelRequestPageQueryDTO queryDTO) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeCancelRequestPageQuery(queryDTO);

        LambdaQueryWrapper<OrderCancelRequest> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OrderCancelRequest::getRequesterId,
                currentUserId
        );

        if (queryDTO.getOrderId() != null) {
            wrapper.eq(
                    OrderCancelRequest::getOrderId,
                    queryDTO.getOrderId()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    OrderCancelRequest::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getRequestStatus() != null) {
            wrapper.eq(
                    OrderCancelRequest::getCancelStatus,
                    queryDTO.getRequestStatus()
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

        List<CancelRequestPageVO> records =
                page.getRecords()
                        .stream()
                        .map(cancelRequest -> {
                            AfterSalesCase caseEntity =
                                    ensureCancelRequestAfterSalesCase(
                                            cancelRequest
                                    );

                            return toCancelRequestVO(
                                    cancelRequest,
                                    caseEntity,
                                    false
                            );
                        })
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 2. 我的订单取消申请详情
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CancelRequestPageVO getMyCancelRequestDetail(
            Long requestId) {

        Long currentUserId =
                getCurrentAppUserId();

        OrderCancelRequest cancelRequest =
                getMyCancelRequestOrThrow(
                        requestId,
                        currentUserId
                );

        AfterSalesCase caseEntity =
                ensureCancelRequestAfterSalesCase(
                        cancelRequest
                );

        return toCancelRequestVO(
                cancelRequest,
                caseEntity,
                true
        );
    }

    // =========================================================
    // 3. 我的退款分页
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PageResult<RefundRecordVO> pageMyRefunds(
            RefundRecordPageQueryDTO queryDTO) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeRefundPageQuery(queryDTO);

        LambdaQueryWrapper<RefundRecord> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RefundRecord::getUserId,
                currentUserId
        );

        if (queryDTO.getOrderId() != null) {
            wrapper.eq(
                    RefundRecord::getOrderId,
                    queryDTO.getOrderId()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    RefundRecord::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (StringUtils.hasText(queryDTO.getRefundNo())) {
            wrapper.like(
                    RefundRecord::getRefundNo,
                    queryDTO.getRefundNo()
            );
        }

        if (queryDTO.getRefundStatus() != null) {
            wrapper.eq(
                    RefundRecord::getRefundStatus,
                    queryDTO.getRefundStatus()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    RefundRecord::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    RefundRecord::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                RefundRecord::getCreateTime
        );

        wrapper.orderByDesc(
                RefundRecord::getId
        );

        IPage<RefundRecord> page =
                refundRecordMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<RefundRecordVO> records =
                page.getRecords()
                        .stream()
                        .map(refund -> {
                            AfterSalesCase caseEntity =
                                    ensureRefundAfterSalesCase(refund);

                            return toRefundRecordVO(
                                    refund,
                                    caseEntity,
                                    false
                            );
                        })
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 4. 我的退款详情
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RefundRecordVO getMyRefundDetail(
            Long refundId) {

        Long currentUserId =
                getCurrentAppUserId();

        RefundRecord refund =
                getMyRefundOrThrow(
                        refundId,
                        currentUserId
                );

        AfterSalesCase caseEntity =
                ensureRefundAfterSalesCase(refund);

        return toRefundRecordVO(
                refund,
                caseEntity,
                true
        );
    }

    // =========================================================
    // 5. 我的统一售后案件分页
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PageResult<AfterSalesCasePageVO> pageMyAfterSalesCases(
            AfterSalesCasePageQueryDTO queryDTO) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeAfterSalesCasePageQuery(queryDTO);

        /*
         * 兼容历史数据：
         * 进入售后中心时，先同步最近一批投诉/取消/退款为统一售后案件。
         */
        syncMyRecentAfterSalesSources(currentUserId);

        LambdaQueryWrapper<AfterSalesCase> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.and(w -> w
                .eq(
                        AfterSalesCase::getApplicantId,
                        currentUserId
                )
                .or()
                .eq(
                        AfterSalesCase::getRespondentId,
                        currentUserId
                )
        );

        if (StringUtils.hasText(queryDTO.getCaseNo())) {
            wrapper.like(
                    AfterSalesCase::getCaseNo,
                    queryDTO.getCaseNo()
            );
        }

        if (queryDTO.getCaseType() != null) {
            wrapper.eq(
                    AfterSalesCase::getCaseType,
                    queryDTO.getCaseType()
            );
        }

        if (StringUtils.hasText(queryDTO.getSourceType())) {
            wrapper.eq(
                    AfterSalesCase::getSourceType,
                    queryDTO.getSourceType()
            );
        }

        if (queryDTO.getSourceId() != null) {
            wrapper.eq(
                    AfterSalesCase::getSourceId,
                    queryDTO.getSourceId()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    AfterSalesCase::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getCaseStatus() != null) {
            wrapper.eq(
                    AfterSalesCase::getCaseStatus,
                    queryDTO.getCaseStatus()
            );
        }

        if (queryDTO.getPriority() != null) {
            wrapper.eq(
                    AfterSalesCase::getPriority,
                    queryDTO.getPriority()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    AfterSalesCase::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    AfterSalesCase::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                AfterSalesCase::getLastEventTime
        );

        wrapper.orderByDesc(
                AfterSalesCase::getCreateTime
        );

        wrapper.orderByDesc(
                AfterSalesCase::getId
        );

        IPage<AfterSalesCase> page =
                afterSalesCaseMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AfterSalesCasePageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toAfterSalesCasePageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 6. 我的统一售后案件详情
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AfterSalesCaseDetailVO getMyAfterSalesCaseDetail(
            Long caseId) {

        Long currentUserId =
                getCurrentAppUserId();

        if (caseId == null || caseId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件ID不合法"
            );
        }

        AfterSalesCase caseEntity =
                afterSalesCaseMapper.selectById(caseId);

        if (caseEntity == null
                || isDeleted(caseEntity.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_NOT_FOUND,
                    "售后案件不存在"
            );
        }

        checkAfterSalesCaseBelongsToCurrentUser(
                caseEntity,
                currentUserId
        );

        Object sourceDetail =
                buildSourceDetailForApp(
                        caseEntity,
                        currentUserId
                );

        return afterSalesCoreService.buildCaseDetail(
                caseEntity,
                false,
                true,
                sourceDetail
        );
    }

    // =========================================================
    // 历史数据同步
    // =========================================================

    private void syncMyRecentAfterSalesSources(
            Long currentUserId) {

        LambdaQueryWrapper<OrderComplaint> complaintWrapper =
                new LambdaQueryWrapper<>();

        complaintWrapper.eq(
                OrderComplaint::getUserId,
                currentUserId
        );

        complaintWrapper.orderByDesc(
                OrderComplaint::getCreateTime
        );

        complaintWrapper.last("LIMIT 50");

        orderComplaintMapper.selectList(complaintWrapper)
                .forEach(this::ensureComplaintAfterSalesCase);

        LambdaQueryWrapper<OrderCancelRequest> cancelWrapper =
                new LambdaQueryWrapper<>();

        cancelWrapper.eq(
                OrderCancelRequest::getRequesterId,
                currentUserId
        );

        cancelWrapper.orderByDesc(
                OrderCancelRequest::getCreateTime
        );

        cancelWrapper.last("LIMIT 50");

        orderCancelRequestMapper.selectList(cancelWrapper)
                .forEach(this::ensureCancelRequestAfterSalesCase);

        LambdaQueryWrapper<RefundRecord> refundWrapper =
                new LambdaQueryWrapper<>();

        refundWrapper.eq(
                RefundRecord::getUserId,
                currentUserId
        );

        refundWrapper.orderByDesc(
                RefundRecord::getCreateTime
        );

        refundWrapper.last("LIMIT 50");

        refundRecordMapper.selectList(refundWrapper)
                .forEach(this::ensureRefundAfterSalesCase);
    }

    // =========================================================
    // 售后案件同步：取消申请
    // =========================================================

    private AfterSalesCase ensureCancelRequestAfterSalesCase(
            OrderCancelRequest request) {

        AfterSalesCase existing =
                afterSalesCoreService.getCaseBySource(
                        AfterSalesSourceTypeEnum
                                .ORDER_CANCEL
                                .getCode(),
                        request.getId()
                );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {

            return existing;
        }

        AfterSalesCaseCreateCommand command =
                new AfterSalesCaseCreateCommand();

        command.setSchoolId(
                normalizeSchoolId(request.getSchoolId())
        );

        command.setCampusId(
                normalizeCampusId(request.getCampusId())
        );

        command.setCaseType(
                AfterSalesCaseTypeEnum.ORDER_CANCEL.getCode()
        );

        command.setSourceType(
                AfterSalesSourceTypeEnum
                        .ORDER_CANCEL
                        .getCode()
        );

        command.setSourceId(request.getId());
        command.setSourceNo(request.getCancelNo());

        command.setOrderId(request.getOrderId());
        command.setOrderNo(request.getOrderNo());

        command.setApplicantId(request.getRequesterId());
        command.setApplicantRole(
                normalizeOperatorType(
                        request.getRequesterType()
                )
        );

        command.setRespondentId(null);
        command.setRespondentRole(null);

        command.setTitle("订单取消申请");
        command.setDescription(request.getCancelReason());

        command.setCaseStatus(
                mapCancelStatusToCaseStatus(
                        request.getCancelStatus()
                )
        );

        command.setPriority(
                AfterSalesPriorityEnum.NORMAL.getCode()
        );

        command.setOperatorType(
                normalizeOperatorType(
                        request.getRequesterType()
                )
        );

        command.setOperatorId(request.getRequesterId());

        command.setOperatorNameSnapshot(
                roleText(request.getRequesterType())
                        + request.getRequesterId()
        );

        command.setVisibleToUser(true);

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put("cancelRequestId", request.getId());
        snapshot.put("cancelNo", request.getCancelNo());
        snapshot.put("orderId", request.getOrderId());
        snapshot.put("orderNo", request.getOrderNo());
        snapshot.put("requesterType", request.getRequesterType());
        snapshot.put("requesterId", request.getRequesterId());
        snapshot.put("cancelReasonType", request.getCancelReasonType());
        snapshot.put("cancelStatus", request.getCancelStatus());

        command.setSnapshot(snapshot);

        AfterSalesCaseCreateResultVO result =
                afterSalesCoreService.createOrGetCase(command);

        return afterSalesCaseMapper.selectById(
                result.getCaseId()
        );
    }

    // =========================================================
    // 售后案件同步：退款记录
    // =========================================================

    private AfterSalesCase ensureRefundAfterSalesCase(
            RefundRecord refund) {

        AfterSalesCase existing =
                afterSalesCoreService.getCaseBySource(
                        AfterSalesSourceTypeEnum
                                .REFUND
                                .getCode(),
                        refund.getId()
                );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {

            return existing;
        }

        AfterSalesCaseCreateCommand command =
                new AfterSalesCaseCreateCommand();

        command.setSchoolId(
                normalizeSchoolId(refund.getSchoolId())
        );

        command.setCampusId(
                normalizeCampusId(refund.getCampusId())
        );

        command.setCaseType(
                AfterSalesCaseTypeEnum.REFUND.getCode()
        );

        command.setSourceType(
                AfterSalesSourceTypeEnum.REFUND.getCode()
        );

        command.setSourceId(refund.getId());
        command.setSourceNo(refund.getRefundNo());

        command.setOrderId(refund.getOrderId());
        command.setOrderNo(refund.getOrderNo());

        command.setApplicantId(refund.getUserId());
        command.setApplicantRole(
                AfterSalesOperatorTypeEnum.USER.getCode()
        );

        command.setRespondentId(null);
        command.setRespondentRole(null);

        command.setTitle("订单退款");
        command.setDescription(refund.getRefundReason());

        command.setCaseStatus(
                mapRefundStatusToCaseStatus(
                        refund.getRefundStatus()
                )
        );

        command.setPriority(
                AfterSalesPriorityEnum.NORMAL.getCode()
        );

        command.setOperatorType(
                AfterSalesOperatorTypeEnum.SYSTEM.getCode()
        );

        command.setOperatorId(0L);
        command.setOperatorNameSnapshot("系统");

        command.setVisibleToUser(true);

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put("refundId", refund.getId());
        snapshot.put("refundNo", refund.getRefundNo());
        snapshot.put("outRefundNo", refund.getOutRefundNo());
        snapshot.put("orderId", refund.getOrderId());
        snapshot.put("orderNo", refund.getOrderNo());
        snapshot.put("userId", refund.getUserId());
        snapshot.put("refundAmount", refund.getRefundAmount());
        snapshot.put("refundStatus", refund.getRefundStatus());

        command.setSnapshot(snapshot);

        AfterSalesCaseCreateResultVO result =
                afterSalesCoreService.createOrGetCase(command);

        return afterSalesCaseMapper.selectById(
                result.getCaseId()
        );
    }

    // =========================================================
    // 售后案件同步：投诉
    // =========================================================

    private AfterSalesCase ensureComplaintAfterSalesCase(
            OrderComplaint complaint) {

        AfterSalesCase existing =
                afterSalesCoreService.getCaseBySource(
                        AfterSalesSourceTypeEnum
                                .COMPLAINT
                                .getCode(),
                        complaint.getId()
                );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {

            return existing;
        }

        AfterSalesCaseCreateCommand command =
                new AfterSalesCaseCreateCommand();

        command.setSchoolId(
                normalizeSchoolId(complaint.getSchoolId())
        );

        command.setCampusId(
                normalizeCampusId(complaint.getCampusId())
        );

        command.setCaseType(
                AfterSalesCaseTypeEnum.COMPLAINT.getCode()
        );

        command.setSourceType(
                AfterSalesSourceTypeEnum.COMPLAINT.getCode()
        );

        command.setSourceId(complaint.getId());
        command.setSourceNo(complaint.getComplaintNo());

        command.setOrderId(complaint.getOrderId());
        command.setOrderNo(complaint.getOrderNo());

        command.setApplicantId(complaint.getUserId());
        command.setApplicantRole(
                AfterSalesOperatorTypeEnum.USER.getCode()
        );

        command.setRespondentId(complaint.getRunnerId());
        command.setRespondentRole(
                complaint.getRunnerId() == null
                        ? null
                        : AfterSalesOperatorTypeEnum
                        .RUNNER
                        .getCode()
        );

        command.setTitle(
                "投诉："
                        + complaintTypeText(
                        complaint.getComplaintType()
                )
        );

        command.setDescription(
                complaint.getComplaintContent()
        );

        command.setCaseStatus(
                mapComplaintStatusToCaseStatus(
                        complaint.getComplaintStatus()
                )
        );

        command.setPriority(
                resolvePriorityByComplaintType(
                        complaint.getComplaintType()
                )
        );

        command.setOperatorType(
                AfterSalesOperatorTypeEnum.USER.getCode()
        );

        command.setOperatorId(complaint.getUserId());
        command.setOperatorNameSnapshot(
                "用户" + complaint.getUserId()
        );

        command.setVisibleToUser(true);

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put("complaintId", complaint.getId());
        snapshot.put("complaintNo", complaint.getComplaintNo());
        snapshot.put("orderId", complaint.getOrderId());
        snapshot.put("orderNo", complaint.getOrderNo());
        snapshot.put("userId", complaint.getUserId());
        snapshot.put("runnerId", complaint.getRunnerId());
        snapshot.put("complaintType", complaint.getComplaintType());
        snapshot.put("complaintStatus", complaint.getComplaintStatus());

        command.setSnapshot(snapshot);

        AfterSalesCaseCreateResultVO result =
                afterSalesCoreService.createOrGetCase(command);

        return afterSalesCaseMapper.selectById(
                result.getCaseId()
        );
    }

    // =========================================================
    // 详情权限校验
    // =========================================================

    private OrderCancelRequest getMyCancelRequestOrThrow(
            Long requestId,
            Long currentUserId) {

        if (requestId == null || requestId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消申请ID不合法"
            );
        }

        OrderCancelRequest request =
                orderCancelRequestMapper.selectById(requestId);

        if (request == null
                || isDeleted(request.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_CANCEL_REQUEST_NOT_FOUND,
                    "订单取消申请不存在"
            );
        }

        if (!currentUserId.equals(request.getRequesterId())) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_CANCEL_REQUEST_FORBIDDEN,
                    "无权查看该订单取消申请"
            );
        }

        return request;
    }

    private RefundRecord getMyRefundOrThrow(
            Long refundId,
            Long currentUserId) {

        if (refundId == null || refundId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "退款记录ID不合法"
            );
        }

        RefundRecord refund =
                refundRecordMapper.selectById(refundId);

        if (refund == null
                || isDeleted(refund.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.REFUND_RECORD_NOT_FOUND,
                    "退款记录不存在"
            );
        }

        if (!currentUserId.equals(refund.getUserId())) {
            throw new BusinessException(
                    ErrorCodeEnum.REFUND_RECORD_FORBIDDEN,
                    "无权查看该退款记录"
            );
        }

        return refund;
    }

    private void checkAfterSalesCaseBelongsToCurrentUser(
            AfterSalesCase caseEntity,
            Long currentUserId) {

        boolean applicant =
                currentUserId.equals(
                        caseEntity.getApplicantId()
                );

        boolean respondent =
                currentUserId.equals(
                        caseEntity.getRespondentId()
                );

        if (!applicant && !respondent) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权查看该售后案件"
            );
        }
    }

    // =========================================================
    // 源业务详情
    // =========================================================

    private Object buildSourceDetailForApp(
            AfterSalesCase caseEntity,
            Long currentUserId) {

        if (AfterSalesSourceTypeEnum.ORDER_CANCEL
                .getCode()
                .equals(caseEntity.getSourceType())) {

            OrderCancelRequest request =
                    orderCancelRequestMapper
                            .selectById(caseEntity.getSourceId());

            if (request == null
                    || isDeleted(request.getDeleted())
                    || !currentUserId.equals(request.getRequesterId())) {

                return null;
            }

            return toCancelRequestVO(
                    request,
                    caseEntity,
                    false
            );
        }

        if (AfterSalesSourceTypeEnum.REFUND
                .getCode()
                .equals(caseEntity.getSourceType())) {

            RefundRecord refund =
                    refundRecordMapper
                            .selectById(caseEntity.getSourceId());

            if (refund == null
                    || isDeleted(refund.getDeleted())
                    || !currentUserId.equals(refund.getUserId())) {

                return null;
            }

            return toRefundRecordVO(
                    refund,
                    caseEntity,
                    false
            );
        }

        if (AfterSalesSourceTypeEnum.COMPLAINT
                .getCode()
                .equals(caseEntity.getSourceType())) {

            OrderComplaint complaint =
                    orderComplaintMapper
                            .selectById(caseEntity.getSourceId());

            if (complaint == null
                    || isDeleted(complaint.getDeleted())
                    || !currentUserId.equals(complaint.getUserId())) {

                return null;
            }

            return toComplaintPageVO(
                    complaint,
                    caseEntity
            );
        }

        return null;
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private CancelRequestPageVO toCancelRequestVO(
            OrderCancelRequest request,
            AfterSalesCase caseEntity,
            boolean includeTimeline) {

        List<AfterSalesTimelineVO> timelines =
                includeTimeline && caseEntity != null
                        ? afterSalesCoreService
                        .buildCaseDetail(
                                caseEntity,
                                false,
                                true,
                                null
                        )
                        .getTimelines()
                        : List.of();

        return CancelRequestPageVO.builder()
                .id(request.getId())
                .cancelNo(request.getCancelNo())
                .requestNo(request.getCancelNo())
                .orderId(request.getOrderId())
                .orderNo(request.getOrderNo())
                .applicantId(request.getRequesterId())
                .applicantRole(request.getRequesterType())
                .applicantRoleText(
                        roleText(request.getRequesterType())
                )
                .requestStatus(request.getCancelStatus())
                .requestStatusText(
                        cancelStatusText(
                                request.getCancelStatus()
                        )
                )
                .cancelReasonType(
                        request.getCancelReasonType()
                )
                .cancelReasonTypeText(
                        cancelReasonTypeText(
                                request.getCancelReasonType()
                        )
                )
                .cancelReason(request.getCancelReason())
                .handleResult(request.getHandleResult())
                .handlerAdminId(request.getHandleUser())
                .handlerAdminName(
                        request.getHandleUser() == null
                                ? null
                                : "管理员" + request.getHandleUser()
                )
                .handleTime(request.getHandleTime())
                .createTime(request.getCreateTime())
                .updateTime(request.getUpdateTime())
                .afterSalesCaseId(
                        caseEntity == null
                                ? null
                                : caseEntity.getId()
                )
                .afterSalesCaseNo(
                        caseEntity == null
                                ? null
                                : caseEntity.getCaseNo()
                )
                .afterSalesCaseStatus(
                        caseEntity == null
                                ? null
                                : caseEntity.getCaseStatus()
                )
                .afterSalesCaseStatusText(
                        caseEntity == null
                                ? null
                                : AfterSalesCaseStatusEnum.getDesc(
                                caseEntity.getCaseStatus()
                        )
                )
                .timelines(timelines)
                .build();
    }

    private RefundRecordVO toRefundRecordVO(
            RefundRecord refund,
            AfterSalesCase caseEntity,
            boolean includeTimeline) {

        List<AfterSalesTimelineVO> timelines =
                includeTimeline && caseEntity != null
                        ? afterSalesCoreService
                        .buildCaseDetail(
                                caseEntity,
                                false,
                                true,
                                null
                        )
                        .getTimelines()
                        : List.of();

        return RefundRecordVO.builder()
                .id(refund.getId())
                .refundNo(refund.getRefundNo())
                .orderId(refund.getOrderId())
                .orderNo(refund.getOrderNo())
                .userId(refund.getUserId())
                .refundAmount(refund.getRefundAmount())
                .refundStatus(refund.getRefundStatus())
                .refundStatusText(
                        refundStatusText(
                                refund.getRefundStatus()
                        )
                )
                .refundReason(refund.getRefundReason())
                .failReason(
                        REFUND_STATUS_FAILED.equals(
                                refund.getRefundStatus()
                        )
                                ? refund.getCallbackContent()
                                : null
                )
                .applyTime(refund.getCreateTime())
                .successTime(refund.getRefundTime())
                .createTime(refund.getCreateTime())
                .afterSalesCaseId(
                        caseEntity == null
                                ? null
                                : caseEntity.getId()
                )
                .afterSalesCaseNo(
                        caseEntity == null
                                ? null
                                : caseEntity.getCaseNo()
                )
                .afterSalesCaseStatus(
                        caseEntity == null
                                ? null
                                : caseEntity.getCaseStatus()
                )
                .afterSalesCaseStatusText(
                        caseEntity == null
                                ? null
                                : AfterSalesCaseStatusEnum.getDesc(
                                caseEntity.getCaseStatus()
                        )
                )
                .timelines(timelines)
                .build();
    }

    private ComplaintPageVO toComplaintPageVO(
            OrderComplaint complaint,
            AfterSalesCase caseEntity) {

        return ComplaintPageVO.builder()
                .id(complaint.getId())
                .complaintNo(complaint.getComplaintNo())
                .orderId(complaint.getOrderId())
                .orderNo(complaint.getOrderNo())
                .complainantId(complaint.getUserId())
                .complainantRole(
                        AfterSalesOperatorTypeEnum.USER.getCode()
                )
                .complainantRoleText("用户")
                .respondentId(complaint.getRunnerId())
                .respondentRole(
                        complaint.getRunnerId() == null
                                ? null
                                : AfterSalesOperatorTypeEnum
                                .RUNNER
                                .getCode()
                )
                .respondentRoleText(
                        complaint.getRunnerId() == null
                                ? null
                                : "跑腿员"
                )
                .complaintType(complaint.getComplaintType())
                .complaintTypeText(
                        complaintTypeText(
                                complaint.getComplaintType()
                        )
                )
                .complaintStatus(
                        complaint.getComplaintStatus()
                )
                .complaintStatusText(
                        complaintStatusText(
                                complaint.getComplaintStatus()
                        )
                )
                .title(
                        "投诉："
                                + complaintTypeText(
                                complaint.getComplaintType()
                        )
                )
                .content(complaint.getComplaintContent())
                .afterSalesCaseId(caseEntity.getId())
                .afterSalesCaseNo(caseEntity.getCaseNo())
                .afterSalesCaseStatus(caseEntity.getCaseStatus())
                .afterSalesCaseStatusText(
                        AfterSalesCaseStatusEnum.getDesc(
                                caseEntity.getCaseStatus()
                        )
                )
                .createTime(complaint.getCreateTime())
                .updateTime(complaint.getUpdateTime())
                .build();
    }

    private AfterSalesCasePageVO toAfterSalesCasePageVO(
            AfterSalesCase entity) {

        return AfterSalesCasePageVO.builder()
                .id(entity.getId())
                .caseNo(entity.getCaseNo())
                .caseType(entity.getCaseType())
                .caseTypeText(
                        AfterSalesCaseTypeEnum.getDesc(
                                entity.getCaseType()
                        )
                )
                .sourceType(entity.getSourceType())
                .sourceTypeText(
                        AfterSalesSourceTypeEnum.getDesc(
                                entity.getSourceType()
                        )
                )
                .sourceId(entity.getSourceId())
                .sourceNo(entity.getSourceNo())
                .orderId(entity.getOrderId())
                .orderNo(entity.getOrderNo())
                .applicantId(entity.getApplicantId())
                .applicantRole(entity.getApplicantRole())
                .applicantRoleText(
                        AfterSalesOperatorTypeEnum.getDesc(
                                entity.getApplicantRole()
                        )
                )
                .applicantName(
                        "用户" + entity.getApplicantId()
                )
                .respondentId(entity.getRespondentId())
                .respondentRole(entity.getRespondentRole())
                .respondentRoleText(
                        AfterSalesOperatorTypeEnum.getDesc(
                                entity.getRespondentRole()
                        )
                )
                .respondentName(
                        entity.getRespondentId() == null
                                ? null
                                : "用户" + entity.getRespondentId()
                )
                .title(entity.getTitle())
                .description(entity.getDescription())
                .caseStatus(entity.getCaseStatus())
                .caseStatusText(
                        AfterSalesCaseStatusEnum.getDesc(
                                entity.getCaseStatus()
                        )
                )
                .priority(entity.getPriority())
                .priorityText(
                        AfterSalesPriorityEnum.getDesc(
                                entity.getPriority()
                        )
                )
                .assigneeAdminId(entity.getAssigneeAdminId())
                .assigneeAdminName(
                        entity.getAssigneeAdminId() == null
                                ? null
                                : "管理员"
                                + entity.getAssigneeAdminId()
                )
                .slaDeadline(entity.getSlaDeadline())
                .resolvedTime(entity.getResolvedTime())
                .closedTime(entity.getClosedTime())
                .closeReason(entity.getCloseReason())
                .lastEventType(entity.getLastEventType())
                .lastEventTime(entity.getLastEventTime())
                .version(entity.getVersion())
                .createTime(entity.getCreateTime())
                .updateTime(entity.getUpdateTime())
                .build();
    }

    // =========================================================
    // 参数处理
    // =========================================================

    private void normalizeCancelRequestPageQuery(
            CancelRequestPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消申请分页参数不能为空"
            );
        }

        normalizePage(queryDTO);
        queryDTO.setOrderNo(trimToNull(queryDTO.getOrderNo()));
    }

    private void normalizeRefundPageQuery(
            RefundRecordPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "退款分页参数不能为空"
            );
        }

        normalizePage(queryDTO);
        queryDTO.setOrderNo(trimToNull(queryDTO.getOrderNo()));
        queryDTO.setRefundNo(trimToNull(queryDTO.getRefundNo()));
    }

    private void normalizeAfterSalesCasePageQuery(
            AfterSalesCasePageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件分页参数不能为空"
            );
        }

        normalizePage(queryDTO);

        queryDTO.setCaseNo(trimToNull(queryDTO.getCaseNo()));
        queryDTO.setSourceType(trimToNull(queryDTO.getSourceType()));
        queryDTO.setSourceNo(trimToNull(queryDTO.getSourceNo()));
        queryDTO.setOrderNo(trimToNull(queryDTO.getOrderNo()));
    }

    private void normalizePage(CancelRequestPageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo((long) DEFAULT_PAGE_NO);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize((long) DEFAULT_PAGE_SIZE);
        }

        if (queryDTO.getPageSize() > MAX_PAGE_SIZE) {
            queryDTO.setPageSize((long) MAX_PAGE_SIZE);
        }
    }

    private void normalizePage(RefundRecordPageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo((long) DEFAULT_PAGE_NO);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize((long) DEFAULT_PAGE_SIZE);
        }

        if (queryDTO.getPageSize() > MAX_PAGE_SIZE) {
            queryDTO.setPageSize((long) MAX_PAGE_SIZE);
        }
    }

    private void normalizePage(AfterSalesCasePageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo((long) DEFAULT_PAGE_NO);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize((long) DEFAULT_PAGE_SIZE);
        }

        if (queryDTO.getPageSize() > MAX_PAGE_SIZE) {
            queryDTO.setPageSize((long) MAX_PAGE_SIZE);
        }
    }

    // =========================================================
    // 状态映射
    // =========================================================

    private Integer mapCancelStatusToCaseStatus(
            Integer cancelStatus) {

        if (CANCEL_STATUS_APPROVED.equals(cancelStatus)) {
            return AfterSalesCaseStatusEnum.RESOLVED.getCode();
        }

        if (CANCEL_STATUS_REJECTED.equals(cancelStatus)) {
            return AfterSalesCaseStatusEnum.REJECTED.getCode();
        }

        if (CANCEL_STATUS_REVOKED.equals(cancelStatus)) {
            return AfterSalesCaseStatusEnum.CANCELLED.getCode();
        }

        return AfterSalesCaseStatusEnum.SUBMITTED.getCode();
    }

    private Integer mapRefundStatusToCaseStatus(
            Integer refundStatus) {

        if (REFUND_STATUS_SUCCESS.equals(refundStatus)) {
            return AfterSalesCaseStatusEnum.RESOLVED.getCode();
        }

        if (REFUND_STATUS_FAILED.equals(refundStatus)) {
            return AfterSalesCaseStatusEnum.REJECTED.getCode();
        }

        return AfterSalesCaseStatusEnum.PROCESSING.getCode();
    }

    private Integer mapComplaintStatusToCaseStatus(
            Integer complaintStatus) {

        if (COMPLAINT_STATUS_CLOSED.equals(complaintStatus)) {
            return AfterSalesCaseStatusEnum.CLOSED.getCode();
        }

        if (COMPLAINT_STATUS_REJECTED.equals(complaintStatus)) {
            return AfterSalesCaseStatusEnum.REJECTED.getCode();
        }

        if (COMPLAINT_STATUS_REFUNDED.equals(complaintStatus)
                || COMPLAINT_STATUS_SETTLED.equals(complaintStatus)) {
            return AfterSalesCaseStatusEnum.RESOLVED.getCode();
        }

        if (COMPLAINT_STATUS_PROCESSING.equals(complaintStatus)) {
            return AfterSalesCaseStatusEnum.PROCESSING.getCode();
        }

        return AfterSalesCaseStatusEnum.SUBMITTED.getCode();
    }

    // =========================================================
    // 文案
    // =========================================================

    private String cancelStatusText(Integer status) {
        if (CANCEL_STATUS_PENDING.equals(status)) {
            return "待处理";
        }
        if (CANCEL_STATUS_APPROVED.equals(status)) {
            return "已同意";
        }
        if (CANCEL_STATUS_REJECTED.equals(status)) {
            return "已拒绝";
        }
        if (CANCEL_STATUS_REVOKED.equals(status)) {
            return "已撤销";
        }
        return "";
    }

    private String refundStatusText(Integer status) {
        if (REFUND_STATUS_PROCESSING.equals(status)) {
            return "处理中";
        }
        if (REFUND_STATUS_SUCCESS.equals(status)) {
            return "退款成功";
        }
        if (REFUND_STATUS_FAILED.equals(status)) {
            return "退款失败";
        }
        return "";
    }

    private String complaintStatusText(Integer status) {
        if (COMPLAINT_STATUS_PENDING.equals(status)) {
            return "待处理";
        }
        if (COMPLAINT_STATUS_PROCESSING.equals(status)) {
            return "处理中";
        }
        if (COMPLAINT_STATUS_REFUNDED.equals(status)) {
            return "已退款";
        }
        if (COMPLAINT_STATUS_SETTLED.equals(status)) {
            return "已结算";
        }
        if (COMPLAINT_STATUS_REJECTED.equals(status)) {
            return "已驳回";
        }
        if (COMPLAINT_STATUS_CLOSED.equals(status)) {
            return "已关闭";
        }
        return "";
    }

    private String cancelReasonTypeText(Integer type) {
        if (type == null) {
            return "其他";
        }

        return switch (type) {
            case 1 -> "不想要了";
            case 2 -> "信息填写错误";
            case 3 -> "等待时间过长";
            case 4 -> "跑腿员原因";
            case 5 -> "协商取消";
            default -> "其他";
        };
    }

    private String complaintTypeText(Integer type) {
        if (type == null) {
            return "其他";
        }

        return switch (type) {
            case 1 -> "未送达";
            case 2 -> "送达超时";
            case 3 -> "物品丢失";
            case 4 -> "取错物品";
            case 5 -> "服务态度问题";
            case 6 -> "联系不上跑腿员";
            case 7 -> "其他";
            default -> "其他";
        };
    }

    private String roleText(Integer role) {
        if (Integer.valueOf(1).equals(role)) {
            return "用户";
        }

        if (Integer.valueOf(2).equals(role)) {
            return "跑腿员";
        }

        if (Integer.valueOf(3).equals(role)) {
            return "管理员";
        }

        return "";
    }

    private Integer normalizeOperatorType(Integer role) {
        if (AfterSalesOperatorTypeEnum.isValid(role)) {
            return role;
        }

        return AfterSalesOperatorTypeEnum.USER.getCode();
    }

    private Integer resolvePriorityByComplaintType(
            Integer complaintType) {

        if (complaintType != null
                && (complaintType == 3
                || complaintType == 4)) {
            return AfterSalesPriorityEnum.HIGH.getCode();
        }

        return AfterSalesPriorityEnum.NORMAL.getCode();
    }

    // =========================================================
    // 工具方法
    // =========================================================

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

    private Long normalizeSchoolId(Long schoolId) {
        return schoolId == null || schoolId <= 0
                ? DEFAULT_SCHOOL_ID
                : schoolId;
    }

    private Long normalizeCampusId(Long campusId) {
        return campusId == null || campusId <= 0
                ? DEFAULT_CAMPUS_ID
                : campusId;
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
}