package com.campus.runner.modules.aftersales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.aftersales.config.AfterSalesMqProperties;
import com.campus.runner.modules.aftersales.dto.AfterSalesCancelRequest;
import com.campus.runner.modules.aftersales.dto.AfterSalesCaseCreateCommand;
import com.campus.runner.modules.aftersales.dto.AfterSalesTimelineCreateCommand;
import com.campus.runner.modules.aftersales.dto.ComplaintEvidenceAddRequest;
import com.campus.runner.modules.aftersales.dto.ComplaintPageQueryDTO;
import com.campus.runner.modules.aftersales.entity.AfterSalesCase;
import com.campus.runner.modules.aftersales.enums.AfterSalesAggregateTypeConstant;
import com.campus.runner.modules.aftersales.enums.AfterSalesCaseStatusEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesCaseTypeEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesOperatorTypeEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesOutboxEventTypeConstant;
import com.campus.runner.modules.aftersales.enums.AfterSalesPriorityEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesSourceTypeEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesTimelineEventTypeConstant;
import com.campus.runner.modules.aftersales.mapper.AfterSalesCaseMapper;
import com.campus.runner.modules.aftersales.service.AfterSalesCoreService;
import com.campus.runner.modules.aftersales.service.AppComplaintAfterSalesService;
import com.campus.runner.modules.aftersales.vo.AfterSalesCaseCreateResultVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesOperationResultVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesTimelineVO;
import com.campus.runner.modules.aftersales.vo.ComplaintDetailVO;
import com.campus.runner.modules.aftersales.vo.ComplaintEvidenceVO;
import com.campus.runner.modules.aftersales.vo.ComplaintPageVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.entity.OrderComplaint;
import com.campus.runner.modules.order.mapper.OrderComplaintMapper;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * App 端投诉售后服务实现。
 *
 * 按照当前真实的 order_complaint 表重构：
 *
 * order_complaint 字段：
 * 1. userId       = 投诉发起用户
 * 2. runnerId     = 被投诉跑腿员
 * 3. complaintContent = 投诉内容
 * 4. complaintStatus  = 0待处理，1处理中，2已退款，3已结算，4已驳回，5已关闭
 * 5. handleUser   = 处理人
 * 6. 没有 version 字段，所以投诉表更新不能用 version 乐观锁，只能用状态条件防并发。
 *
 * 注意：
 *  order_complaint 表里没有投诉证据表字段。
 * 所以“补充证据”这一版不再写 complaint_evidence 表，
 * 而是把 evidenceFileIds 写进 after_sales_timeline.snapshot_json 和 outbox_event.payload。
 */
@Service
@RequiredArgsConstructor
public class AppComplaintAfterSalesServiceImpl
        implements AppComplaintAfterSalesService {

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long NOT_DELETED = 0L;

    private static final int DEFAULT_PAGE_NO = 1;

    private static final int DEFAULT_PAGE_SIZE = 10;

    private static final int MAX_PAGE_SIZE = 100;

    /**
     * 你的真实投诉状态：
     * 0 待处理
     * 1 处理中
     * 2 已退款
     * 3 已结算
     * 4 已驳回
     * 5 已关闭
     */
    private static final Integer COMPLAINT_STATUS_PENDING = 0;

    private static final Integer COMPLAINT_STATUS_PROCESSING = 1;

    private static final Integer COMPLAINT_STATUS_REFUNDED = 2;

    private static final Integer COMPLAINT_STATUS_SETTLED = 3;

    private static final Integer COMPLAINT_STATUS_REJECTED = 4;

    private static final Integer COMPLAINT_STATUS_CLOSED = 5;

    private static final String ADD_EVIDENCE_KEY_PREFIX =
            "APP:COMPLAINT:EVIDENCE:";

    private static final String CANCEL_COMPLAINT_KEY_PREFIX =
            "APP:COMPLAINT:CANCEL:";

    private static final String OP_ADD_EVIDENCE =
            "APP_COMPLAINT_ADD_EVIDENCE";

    private static final String OP_CANCEL_COMPLAINT =
            "APP_COMPLAINT_CANCEL";

    private static final String EVIDENCE_ADDED_EVENT_KEY_PREFIX =
            "AFTER_SALES_EVIDENCE_ADDED:";

    private static final String CASE_CANCELLED_EVENT_KEY_PREFIX =
            "AFTER_SALES_CASE_CANCELLED:";

    private final OrderComplaintMapper orderComplaintMapper;

    private final AfterSalesCaseMapper afterSalesCaseMapper;

    private final AfterSalesCoreService afterSalesCoreService;

    private final IdempotentService idempotentService;

    private final OutboxEventCreateService outboxEventCreateService;

    private final AfterSalesMqProperties afterSalesMqProperties;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 分页查询我的投诉
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PageResult<ComplaintPageVO> pageMyComplaints(
            ComplaintPageQueryDTO queryDTO) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeComplaintPageQuery(queryDTO);

        LambdaQueryWrapper<OrderComplaint> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * App 端只能查自己的投诉。
         *
         * 你真实字段是 userId，不是 complainantId。
         */
        wrapper.eq(
                OrderComplaint::getUserId,
                currentUserId
        );

        if (StringUtils.hasText(queryDTO.getComplaintNo())) {
            wrapper.like(
                    OrderComplaint::getComplaintNo,
                    queryDTO.getComplaintNo()
            );
        }

        if (queryDTO.getOrderId() != null) {
            wrapper.eq(
                    OrderComplaint::getOrderId,
                    queryDTO.getOrderId()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    OrderComplaint::getOrderNo,
                    queryDTO.getOrderNo()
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

        List<ComplaintPageVO> records =
                page.getRecords()
                        .stream()
                        .map(complaint -> {
                            AfterSalesCase caseEntity =
                                    ensureComplaintAfterSalesCase(
                                            complaint
                                    );

                            return toComplaintPageVO(
                                    complaint,
                                    caseEntity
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
    // 2. 查询我的投诉详情
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ComplaintDetailVO getMyComplaintDetail(
            Long complaintId) {

        Long currentUserId =
                getCurrentAppUserId();

        OrderComplaint complaint =
                getMyComplaintOrThrow(
                        complaintId,
                        currentUserId
                );

        AfterSalesCase caseEntity =
                ensureComplaintAfterSalesCase(
                        complaint
                );

        /*
         * 你的 order_complaint 表结构里没有投诉证据表。
         * 所以详情里的 evidences 暂时返回空数组。
         *
         * 补充证据会进入 after_sales_timeline.snapshot_json，
         * App 端可以通过时间线看到补证记录。
         */
        List<ComplaintEvidenceVO> evidences =
                List.of();

        List<AfterSalesTimelineVO> timelines =
                afterSalesCoreService
                        .buildCaseDetail(
                                caseEntity,
                                false,
                                true,
                                null
                        )
                        .getTimelines();

        return toComplaintDetailVO(
                complaint,
                caseEntity,
                evidences,
                timelines
        );
    }

    // =========================================================
    // 3. 补充投诉证据
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AfterSalesOperationResultVO addComplaintEvidences(
            Long complaintId,
            ComplaintEvidenceAddRequest request) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeEvidenceRequest(request);
        validateEvidenceRequest(request);

        String idempotentKey =
                ADD_EVIDENCE_KEY_PREFIX
                        + currentUserId
                        + ":"
                        + complaintId
                        + ":"
                        + request.getRequestId();

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("operationType", OP_ADD_EVIDENCE);
        hashParams.put("userId", currentUserId);
        hashParams.put("complaintId", complaintId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("evidenceFileIds", request.getEvidenceFileIds());
        hashParams.put("remark", request.getRemark());

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AFTER_SALES_COMPLAINT_EVIDENCE
                        .getCode(),
                complaintId,
                String.valueOf(complaintId),
                requestHash,
                null,
                currentUserId,
                AfterSalesOperationResultVO.class,
                () -> doAddComplaintEvidences(
                        complaintId,
                        request,
                        currentUserId
                )
        );
    }

    private AfterSalesOperationResultVO doAddComplaintEvidences(
            Long complaintId,
            ComplaintEvidenceAddRequest request,
            Long currentUserId) {

        OrderComplaint complaint =
                getMyComplaintOrThrow(
                        complaintId,
                        currentUserId
                );

        if (!canAddEvidence(
                complaint.getComplaintStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.COMPLAINT_STATUS_NOT_ALLOWED,
                    "当前投诉状态不允许补充证据"
            );
        }

        AfterSalesCase caseEntity =
                ensureComplaintAfterSalesCase(
                        complaint
                );

        /*
         * 你的 order_complaint 表没有证据表。
         * 所以这里不再插 complaint_evidence。
         *
         * 证据文件 ID 会写入：
         * 1. after_sales_timeline.snapshot_json
         * 2. outbox_event.payload
         *
         * 后续如果你新增 complaint_evidence 表，再把插入证据表逻辑补回来即可。
         */
        afterSalesCoreService.addTimeline(
                buildEvidenceAddedTimelineCommand(
                        caseEntity,
                        request,
                        currentUserId
                )
        );

        createEvidenceAddedOutboxEvent(
                caseEntity,
                complaint,
                request,
                currentUserId
        );

        return AfterSalesOperationResultVO.builder()
                .caseId(caseEntity.getId())
                .caseNo(caseEntity.getCaseNo())
                .beforeStatus(caseEntity.getCaseStatus())
                .beforeStatusText(
                        AfterSalesCaseStatusEnum.getDesc(
                                caseEntity.getCaseStatus()
                        )
                )
                .afterStatus(caseEntity.getCaseStatus())
                .afterStatusText(
                        AfterSalesCaseStatusEnum.getDesc(
                                caseEntity.getCaseStatus()
                        )
                )
                .version(caseEntity.getVersion())
                .operationTime(LocalDateTime.now())
                .message("投诉证据补充成功")
                .build();
    }

    // =========================================================
    // 4. 撤回投诉
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AfterSalesOperationResultVO cancelComplaint(
            Long complaintId,
            AfterSalesCancelRequest request) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeCancelRequest(request);
        validateCancelRequest(request);

        String idempotentKey =
                CANCEL_COMPLAINT_KEY_PREFIX
                        + currentUserId
                        + ":"
                        + complaintId
                        + ":"
                        + request.getRequestId();

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("operationType", OP_CANCEL_COMPLAINT);
        hashParams.put("userId", currentUserId);
        hashParams.put("complaintId", complaintId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("cancelReason", request.getCancelReason());

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AFTER_SALES_COMPLAINT_CANCEL
                        .getCode(),
                complaintId,
                String.valueOf(complaintId),
                requestHash,
                null,
                currentUserId,
                AfterSalesOperationResultVO.class,
                () -> doCancelComplaint(
                        complaintId,
                        request,
                        currentUserId
                )
        );
    }

    private AfterSalesOperationResultVO doCancelComplaint(
            Long complaintId,
            AfterSalesCancelRequest request,
            Long currentUserId) {

        OrderComplaint complaint =
                getMyComplaintOrThrow(
                        complaintId,
                        currentUserId
                );

        if (!canCancelComplaint(
                complaint.getComplaintStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.COMPLAINT_STATUS_NOT_ALLOWED,
                    "当前投诉状态不允许撤回"
            );
        }

        AfterSalesCase caseEntity =
                ensureComplaintAfterSalesCase(
                        complaint
                );

        if (!AfterSalesCaseStatusEnum
                .canCancelByApplicant(
                        caseEntity.getCaseStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_STATUS_NOT_ALLOWED,
                    "当前售后案件状态不允许撤回"
            );
        }

        Integer beforeStatus =
                caseEntity.getCaseStatus();

        updateComplaintClosedByUser(
                complaint,
                request,
                currentUserId
        );

        AfterSalesCase updatedCase =
                updateAfterSalesCaseCancelled(
                        caseEntity,
                        request,
                        currentUserId
                );

        afterSalesCoreService.addTimeline(
                buildComplaintCancelledTimelineCommand(
                        updatedCase,
                        beforeStatus,
                        request,
                        currentUserId
                )
        );

        createCaseCancelledOutboxEvent(
                updatedCase,
                complaint,
                request,
                currentUserId
        );

        return AfterSalesOperationResultVO.builder()
                .caseId(updatedCase.getId())
                .caseNo(updatedCase.getCaseNo())
                .beforeStatus(beforeStatus)
                .beforeStatusText(
                        AfterSalesCaseStatusEnum.getDesc(
                                beforeStatus
                        )
                )
                .afterStatus(
                        AfterSalesCaseStatusEnum
                                .CANCELLED
                                .getCode()
                )
                .afterStatusText(
                        AfterSalesCaseStatusEnum.getDesc(
                                AfterSalesCaseStatusEnum
                                        .CANCELLED
                                        .getCode()
                        )
                )
                .version(updatedCase.getVersion())
                .operationTime(LocalDateTime.now())
                .message("投诉已撤回")
                .build();
    }

    /**
     * 撤回投诉时更新原投诉表。
     *
     * 你的 order_complaint 表没有 version 字段，
     * 所以这里用：
     * 1. id
     * 2. user_id
     * 3. complaint_status in (0,1)
     * 4. deleted = 0
     *
     * 做并发保护。
     *
     * 由于你的状态没有“已撤回”，这里映射为：
     * complaint_status = 5 已关闭。
     */
    private void updateComplaintClosedByUser(
            OrderComplaint complaint,
            AfterSalesCancelRequest request,
            Long currentUserId) {

        LocalDateTime now =
                LocalDateTime.now();

        String handleResult =
                StringUtils.hasText(request.getCancelReason())
                        ? request.getCancelReason()
                        : "用户撤回投诉";

        LambdaUpdateWrapper<OrderComplaint> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderComplaint::getId,
                complaint.getId()
        );

        wrapper.eq(
                OrderComplaint::getUserId,
                currentUserId
        );

        wrapper.eq(
                OrderComplaint::getDeleted,
                NOT_DELETED
        );

        wrapper.in(
                OrderComplaint::getComplaintStatus,
                COMPLAINT_STATUS_PENDING,
                COMPLAINT_STATUS_PROCESSING
        );

        wrapper.set(
                OrderComplaint::getComplaintStatus,
                COMPLAINT_STATUS_CLOSED
        );

        wrapper.set(
                OrderComplaint::getHandleUser,
                currentUserId
        );

        wrapper.set(
                OrderComplaint::getHandleTime,
                now
        );

        wrapper.set(
                OrderComplaint::getHandleResult,
                handleResult
        );

        wrapper.set(
                OrderComplaint::getUpdateTime,
                now
        );

        wrapper.set(
                OrderComplaint::getUpdateUser,
                currentUserId
        );

        int rows =
                orderComplaintMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.COMPLAINT_STATUS_NOT_ALLOWED,
                    "投诉状态已变化，无法撤回"
            );
        }
    }

    private AfterSalesCase updateAfterSalesCaseCancelled(
            AfterSalesCase caseEntity,
            AfterSalesCancelRequest request,
            Long currentUserId) {

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<AfterSalesCase> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                AfterSalesCase::getId,
                caseEntity.getId()
        );

        wrapper.eq(
                AfterSalesCase::getVersion,
                safeVersion(caseEntity.getVersion())
        );

        wrapper.eq(
                AfterSalesCase::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                AfterSalesCase::getCaseStatus,
                AfterSalesCaseStatusEnum.CANCELLED.getCode()
        );

        wrapper.set(
                AfterSalesCase::getClosedTime,
                now
        );

        wrapper.set(
                AfterSalesCase::getCloseReason,
                StringUtils.hasText(request.getCancelReason())
                        ? request.getCancelReason()
                        : "用户撤回投诉"
        );

        wrapper.set(
                AfterSalesCase::getUpdateTime,
                now
        );

        wrapper.set(
                AfterSalesCase::getUpdateUser,
                currentUserId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                afterSalesCaseMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_CONCURRENT_CHANGED,
                    "售后案件已发生变化，请刷新后重试"
            );
        }

        AfterSalesCase updated =
                afterSalesCaseMapper.selectById(
                        caseEntity.getId()
                );

        if (updated == null
                || isDeleted(updated.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_NOT_FOUND,
                    "售后案件不存在"
            );
        }

        return updated;
    }

    // =========================================================
    // 售后案件同步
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
                AfterSalesSourceTypeEnum
                        .COMPLAINT
                        .getCode()
        );

        command.setSourceId(
                complaint.getId()
        );

        command.setSourceNo(
                complaint.getComplaintNo()
        );

        command.setOrderId(
                complaint.getOrderId()
        );

        command.setOrderNo(
                complaint.getOrderNo()
        );

        command.setApplicantId(
                complaint.getUserId()
        );

        command.setApplicantRole(
                AfterSalesOperatorTypeEnum.USER.getCode()
        );

        command.setRespondentId(
                complaint.getRunnerId()
        );

        command.setRespondentRole(
                complaint.getRunnerId() == null
                        ? null
                        : AfterSalesOperatorTypeEnum.RUNNER.getCode()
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

        command.setOperatorId(
                complaint.getUserId()
        );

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
        snapshot.put("refundAmount", complaint.getRefundAmount());
        snapshot.put("penaltyAmount", complaint.getPenaltyAmount());

        command.setSnapshot(snapshot);

        AfterSalesCaseCreateResultVO result =
                afterSalesCoreService.createOrGetCase(
                        command
                );

        return afterSalesCaseMapper.selectById(
                result.getCaseId()
        );
    }

    // =========================================================
    // 时间线命令
    // =========================================================

    private AfterSalesTimelineCreateCommand buildEvidenceAddedTimelineCommand(
            AfterSalesCase caseEntity,
            ComplaintEvidenceAddRequest request,
            Long currentUserId) {

        AfterSalesTimelineCreateCommand command =
                new AfterSalesTimelineCreateCommand();

        command.setCaseId(caseEntity.getId());
        command.setEventType(
                AfterSalesTimelineEventTypeConstant
                        .EVIDENCE_ADDED
        );

        command.setEventTitle("已补充投诉证据");

        command.setEventContent(
                StringUtils.hasText(request.getRemark())
                        ? request.getRemark()
                        : "用户补充了投诉证据"
        );

        command.setFromStatus(caseEntity.getCaseStatus());
        command.setToStatus(caseEntity.getCaseStatus());

        command.setOperatorType(
                AfterSalesOperatorTypeEnum.USER.getCode()
        );

        command.setOperatorId(currentUserId);

        command.setOperatorNameSnapshot(
                "用户" + currentUserId
        );

        command.setVisibleToUser(true);

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put("evidenceFileIds",
                request.getEvidenceFileIds());
        snapshot.put("remark",
                defaultString(request.getRemark()));

        command.setSnapshot(snapshot);

        return command;
    }

    private AfterSalesTimelineCreateCommand buildComplaintCancelledTimelineCommand(
            AfterSalesCase caseEntity,
            Integer beforeStatus,
            AfterSalesCancelRequest request,
            Long currentUserId) {

        AfterSalesTimelineCreateCommand command =
                new AfterSalesTimelineCreateCommand();

        command.setCaseId(caseEntity.getId());

        command.setEventType(
                AfterSalesTimelineEventTypeConstant
                        .CASE_CANCELLED
        );

        command.setEventTitle("投诉已撤回");

        command.setEventContent(
                StringUtils.hasText(request.getCancelReason())
                        ? request.getCancelReason()
                        : "用户撤回了投诉"
        );

        command.setFromStatus(beforeStatus);

        command.setToStatus(
                AfterSalesCaseStatusEnum.CANCELLED.getCode()
        );

        command.setOperatorType(
                AfterSalesOperatorTypeEnum.USER.getCode()
        );

        command.setOperatorId(currentUserId);

        command.setOperatorNameSnapshot(
                "用户" + currentUserId
        );

        command.setVisibleToUser(true);

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put("cancelReason",
                defaultString(request.getCancelReason()));

        command.setSnapshot(snapshot);

        return command;
    }

    // =========================================================
    // Outbox 事件
    // =========================================================

    private void createEvidenceAddedOutboxEvent(
            AfterSalesCase caseEntity,
            OrderComplaint complaint,
            ComplaintEvidenceAddRequest request,
            Long currentUserId) {

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(caseEntity.getSchoolId());
        command.setCampusId(caseEntity.getCampusId());

        command.setEventKey(
                EVIDENCE_ADDED_EVENT_KEY_PREFIX
                        + caseEntity.getId()
                        + ":"
                        + request.getRequestId()
        );

        command.setEventType(
                AfterSalesOutboxEventTypeConstant
                        .EVIDENCE_ADDED
        );

        command.setAggregateType(
                AfterSalesAggregateTypeConstant
                        .AFTER_SALES_CASE
        );

        command.setAggregateId(caseEntity.getId());
        command.setAggregateNo(caseEntity.getCaseNo());

        command.setMqTopic(
                afterSalesMqProperties.getTopic()
        );

        command.setMqTag(
                afterSalesMqProperties.getEvidenceAddedTag()
        );

        command.setMqKeys(
                "AFTER_SALES_CASE:"
                        + caseEntity.getId()
                        + ":COMPLAINT:"
                        + complaint.getId()
        );

        Map<String, Object> payload =
                new TreeMap<>();

        payload.put("caseId", caseEntity.getId());
        payload.put("caseNo", caseEntity.getCaseNo());
        payload.put("complaintId", complaint.getId());
        payload.put("complaintNo", complaint.getComplaintNo());
        payload.put("orderId", complaint.getOrderId());
        payload.put("orderNo", complaint.getOrderNo());
        payload.put("evidenceFileIds", request.getEvidenceFileIds());
        payload.put("remark", request.getRemark());
        payload.put("operatorUserId", currentUserId);

        command.setPayload(payload);
        command.setScheduledTime(LocalDateTime.now());
        command.setMaxRetryCount(
                afterSalesMqProperties
                        .getMaxPublishRetryCount()
        );
        command.setOperatorId(currentUserId);

        outboxEventCreateService.createOrGetEvent(
                command
        );
    }

    private void createCaseCancelledOutboxEvent(
            AfterSalesCase caseEntity,
            OrderComplaint complaint,
            AfterSalesCancelRequest request,
            Long currentUserId) {

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(caseEntity.getSchoolId());
        command.setCampusId(caseEntity.getCampusId());

        command.setEventKey(
                CASE_CANCELLED_EVENT_KEY_PREFIX
                        + caseEntity.getId()
                        + ":"
                        + request.getRequestId()
        );

        command.setEventType(
                AfterSalesOutboxEventTypeConstant
                        .CASE_CANCELLED
        );

        command.setAggregateType(
                AfterSalesAggregateTypeConstant
                        .AFTER_SALES_CASE
        );

        command.setAggregateId(caseEntity.getId());
        command.setAggregateNo(caseEntity.getCaseNo());

        command.setMqTopic(
                afterSalesMqProperties.getTopic()
        );

        command.setMqTag(
                afterSalesMqProperties.getCaseCancelledTag()
        );

        command.setMqKeys(
                "AFTER_SALES_CASE:"
                        + caseEntity.getId()
                        + ":CANCELLED"
        );

        Map<String, Object> payload =
                new TreeMap<>();

        payload.put("caseId", caseEntity.getId());
        payload.put("caseNo", caseEntity.getCaseNo());
        payload.put("complaintId", complaint.getId());
        payload.put("complaintNo", complaint.getComplaintNo());
        payload.put("orderId", complaint.getOrderId());
        payload.put("orderNo", complaint.getOrderNo());
        payload.put("cancelReason", request.getCancelReason());
        payload.put("operatorUserId", currentUserId);

        command.setPayload(payload);
        command.setScheduledTime(LocalDateTime.now());
        command.setMaxRetryCount(
                afterSalesMqProperties
                        .getMaxPublishRetryCount()
        );
        command.setOperatorId(currentUserId);

        outboxEventCreateService.createOrGetEvent(
                command
        );
    }

    // =========================================================
    // VO 转换
    // =========================================================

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
                .createTime(complaint.getCreateTime())
                .updateTime(complaint.getUpdateTime())
                .build();
    }

    private ComplaintDetailVO toComplaintDetailVO(
            OrderComplaint complaint,
            AfterSalesCase caseEntity,
            List<ComplaintEvidenceVO> evidences,
            List<AfterSalesTimelineVO> timelines) {

        return ComplaintDetailVO.builder()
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
                .complaintStatus(complaint.getComplaintStatus())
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
                .handleResult(complaint.getHandleResult())
                .handlerAdminId(complaint.getHandleUser())
                .handlerAdminName(
                        complaint.getHandleUser() == null
                                ? null
                                : "管理员"
                                + complaint.getHandleUser()
                )
                .handleTime(complaint.getHandleTime())
                .afterSalesCaseId(caseEntity.getId())
                .afterSalesCaseNo(caseEntity.getCaseNo())
                .afterSalesCaseStatus(caseEntity.getCaseStatus())
                .afterSalesCaseStatusText(
                        AfterSalesCaseStatusEnum.getDesc(
                                caseEntity.getCaseStatus()
                        )
                )
                .evidences(evidences)
                .timelines(timelines)
                .createTime(complaint.getCreateTime())
                .updateTime(complaint.getUpdateTime())
                .build();
    }

    // =========================================================
    // 查询与权限校验
    // =========================================================

    private OrderComplaint getMyComplaintOrThrow(
            Long complaintId,
            Long currentUserId) {

        if (complaintId == null || complaintId <= 0) {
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

        if (!currentUserId.equals(
                complaint.getUserId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权查看该投诉"
            );
        }

        return complaint;
    }

    // =========================================================
    // 参数处理
    // =========================================================

    private void normalizeComplaintPageQuery(
            ComplaintPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉分页参数不能为空"
            );
        }

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {

            queryDTO.setPageNo(
                    (long) DEFAULT_PAGE_NO
            );
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {

            queryDTO.setPageSize(
                    (long) DEFAULT_PAGE_SIZE
            );
        }

        if (queryDTO.getPageSize() > MAX_PAGE_SIZE) {
            queryDTO.setPageSize(
                    (long) MAX_PAGE_SIZE
            );
        }

        queryDTO.setComplaintNo(
                trimToNull(queryDTO.getComplaintNo())
        );

        queryDTO.setOrderNo(
                trimToNull(queryDTO.getOrderNo())
        );
    }

    private void normalizeEvidenceRequest(
            ComplaintEvidenceAddRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "补充证据请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setRemark(
                trimToNull(request.getRemark())
        );

        if (request.getEvidenceFileIds() == null) {
            request.setEvidenceFileIds(List.of());
        }
    }

    private void validateEvidenceRequest(
            ComplaintEvidenceAddRequest request) {

        validateRequestId(request.getRequestId());

        if (request.getEvidenceFileIds().isEmpty()) {
            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_EVIDENCE_INVALID,
                    "补充证据不能为空"
            );
        }

        if (request.getEvidenceFileIds().size() > 9) {
            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_EVIDENCE_INVALID,
                    "补充证据不能超过9个"
            );
        }

        for (Long fileId : request.getEvidenceFileIds()) {
            if (fileId == null || fileId <= 0) {
                throw new BusinessException(
                        ErrorCodeEnum.AFTER_SALES_EVIDENCE_INVALID,
                        "证据文件ID不合法"
                );
            }
        }

        if (StringUtils.hasText(request.getRemark())
                && request.getRemark().length() > 500) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "补充说明长度不能超过500位"
            );
        }
    }

    private void normalizeCancelRequest(
            AfterSalesCancelRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "撤回投诉请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setCancelReason(
                trimToNull(request.getCancelReason())
        );
    }

    private void validateCancelRequest(
            AfterSalesCancelRequest request) {

        validateRequestId(request.getRequestId());

        if (StringUtils.hasText(request.getCancelReason())
                && request.getCancelReason().length() > 500) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "撤回原因长度不能超过500位"
            );
        }
    }

    private void validateRequestId(String requestId) {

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

    // =========================================================
    // 状态判断
    // =========================================================

    /**
     * 待处理、处理中允许补证。
     */
    private boolean canAddEvidence(
            Integer complaintStatus) {

        return COMPLAINT_STATUS_PENDING.equals(complaintStatus)
                || COMPLAINT_STATUS_PROCESSING.equals(complaintStatus);
    }

    /**
     * 待处理、处理中允许撤回。
     */
    private boolean canCancelComplaint(
            Integer complaintStatus) {

        return COMPLAINT_STATUS_PENDING.equals(complaintStatus)
                || COMPLAINT_STATUS_PROCESSING.equals(complaintStatus);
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

    private Integer resolvePriorityByComplaintType(
            Integer complaintType) {

        /*
         * 物品丢失、取错物品、费用争议优先级较高。
         */
        if (complaintType != null
                && (complaintType == 3
                || complaintType == 4)) {

            return AfterSalesPriorityEnum.HIGH.getCode();
        }

        return AfterSalesPriorityEnum.NORMAL.getCode();
    }

    // =========================================================
    // 文案映射
    // =========================================================

    private String complaintStatusText(
            Integer status) {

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

    private String complaintTypeText(
            Integer type) {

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

            return HexFormat.of().formatHex(hash);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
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

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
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