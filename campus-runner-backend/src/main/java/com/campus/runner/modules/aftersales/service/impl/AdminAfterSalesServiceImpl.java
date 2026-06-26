package com.campus.runner.modules.aftersales.service.impl;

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
import com.campus.runner.modules.aftersales.config.AfterSalesMqProperties;
import com.campus.runner.modules.aftersales.dto.AfterSalesAssignRequest;
import com.campus.runner.modules.aftersales.dto.AfterSalesCasePageQueryDTO;
import com.campus.runner.modules.aftersales.dto.AfterSalesCloseRequest;
import com.campus.runner.modules.aftersales.dto.AfterSalesNoteCreateCommand;
import com.campus.runner.modules.aftersales.dto.AfterSalesNoteRequest;
import com.campus.runner.modules.aftersales.dto.AfterSalesTimelineCreateCommand;
import com.campus.runner.modules.aftersales.entity.AfterSalesCase;
import com.campus.runner.modules.aftersales.enums.AfterSalesAggregateTypeConstant;
import com.campus.runner.modules.aftersales.enums.AfterSalesCaseStatusEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesCaseTypeEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesNoteTypeEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesNoteVisibilityEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesOperatorTypeEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesOutboxEventTypeConstant;
import com.campus.runner.modules.aftersales.enums.AfterSalesPriorityEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesSourceTypeEnum;
import com.campus.runner.modules.aftersales.enums.AfterSalesTimelineEventTypeConstant;
import com.campus.runner.modules.aftersales.mapper.AfterSalesCaseMapper;
import com.campus.runner.modules.aftersales.service.AdminAfterSalesService;
import com.campus.runner.modules.aftersales.service.AfterSalesCoreService;
import com.campus.runner.modules.aftersales.vo.AfterSalesCaseDetailVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesCasePageVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesNoteVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesOperationResultVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.log.service.AdminOperationLogService;
import com.campus.runner.modules.order.entity.OrderCancelRequest;
import com.campus.runner.modules.order.entity.OrderComplaint;
import com.campus.runner.modules.order.mapper.OrderCancelRequestMapper;
import com.campus.runner.modules.order.mapper.OrderComplaintMapper;
import com.campus.runner.modules.payment.entity.RefundRecord;
import com.campus.runner.modules.payment.mapper.RefundRecordMapper;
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
import java.util.Map;
import java.util.TreeMap;

/**
 * 后台统一售后管理服务实现。
 *
 * 企业级关键点：
 * 1. 后台接口统一使用 StpKit.ADMIN。
 * 2. 权限校验放 Controller，Service 做数据权限和业务校验。
 * 3. 超级管理员 superAdminFlag = 1 可以看全部。
 * 4. 普通管理员只能看自己 schoolId + campusId 范围内的数据。
 * 5. 分派、备注、关闭全部走 requestId 幂等。
 * 6. 分派、关闭更新 after_sales_case 时使用 version 乐观锁。
 * 7. 备注复用 AfterSalesCoreService.addNote。
 * 8. 重要操作写 after_sales_timeline、outbox_event、admin_operation_log。
 */
@Service
@RequiredArgsConstructor
public class AdminAfterSalesServiceImpl
        implements AdminAfterSalesService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer ADMIN_STATUS_NORMAL = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final int DEFAULT_PAGE_NO = 1;

    private static final int DEFAULT_PAGE_SIZE = 10;

    private static final int MAX_PAGE_SIZE = 100;

    private static final String MODULE_NAME =
            "统一售后管理";

    private static final String OPERATION_ASSIGN =
            "AFTER_SALES_ASSIGN";

    private static final String OPERATION_NOTE =
            "AFTER_SALES_NOTE";

    private static final String OPERATION_CLOSE =
            "AFTER_SALES_CLOSE";

    private static final String ASSIGN_KEY_PREFIX =
            "ADMIN:AFTER_SALES:ASSIGN:";

    private static final String NOTE_KEY_PREFIX =
            "ADMIN:AFTER_SALES:NOTE:";

    private static final String CLOSE_KEY_PREFIX =
            "ADMIN:AFTER_SALES:CLOSE:";

    private static final String CASE_ASSIGNED_EVENT_KEY_PREFIX =
            "AFTER_SALES_CASE_ASSIGNED:";

    private static final String CASE_CLOSED_EVENT_KEY_PREFIX =
            "AFTER_SALES_CASE_CLOSED:";

    private final AfterSalesCaseMapper afterSalesCaseMapper;

    private final AfterSalesCoreService afterSalesCoreService;

    private final IdempotentService idempotentService;

    private final OutboxEventCreateService outboxEventCreateService;

    private final AfterSalesMqProperties afterSalesMqProperties;

    private final AdminUserMapper adminUserMapper;

    private final AdminOperationLogService adminOperationLogService;

    private final OrderComplaintMapper orderComplaintMapper;

    private final OrderCancelRequestMapper orderCancelRequestMapper;

    private final RefundRecordMapper refundRecordMapper;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 后台分页查询售后案件
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<AfterSalesCasePageVO> pageAfterSalesCases(
            AfterSalesCasePageQueryDTO queryDTO) {

        AdminUser currentAdmin =
                getCurrentAdminUser();

        normalizePageQuery(queryDTO);

        LambdaQueryWrapper<AfterSalesCase> wrapper =
                new LambdaQueryWrapper<>();

        applyAdminDataScope(
                wrapper,
                currentAdmin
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

        if (StringUtils.hasText(queryDTO.getSourceNo())) {
            wrapper.like(
                    AfterSalesCase::getSourceNo,
                    queryDTO.getSourceNo()
            );
        }

        if (queryDTO.getOrderId() != null) {
            wrapper.eq(
                    AfterSalesCase::getOrderId,
                    queryDTO.getOrderId()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    AfterSalesCase::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getApplicantId() != null) {
            wrapper.eq(
                    AfterSalesCase::getApplicantId,
                    queryDTO.getApplicantId()
            );
        }

        if (queryDTO.getApplicantRole() != null) {
            wrapper.eq(
                    AfterSalesCase::getApplicantRole,
                    queryDTO.getApplicantRole()
            );
        }

        if (queryDTO.getRespondentId() != null) {
            wrapper.eq(
                    AfterSalesCase::getRespondentId,
                    queryDTO.getRespondentId()
            );
        }

        if (queryDTO.getRespondentRole() != null) {
            wrapper.eq(
                    AfterSalesCase::getRespondentRole,
                    queryDTO.getRespondentRole()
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

        if (queryDTO.getAssigneeAdminId() != null) {
            wrapper.eq(
                    AfterSalesCase::getAssigneeAdminId,
                    queryDTO.getAssigneeAdminId()
            );
        }

        if (Boolean.TRUE.equals(queryDTO.getOnlyMine())) {
            wrapper.eq(
                    AfterSalesCase::getAssigneeAdminId,
                    currentAdmin.getId()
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

        if (queryDTO.getLastEventBeginTime() != null) {
            wrapper.ge(
                    AfterSalesCase::getLastEventTime,
                    queryDTO.getLastEventBeginTime()
            );
        }

        if (queryDTO.getLastEventEndTime() != null) {
            wrapper.le(
                    AfterSalesCase::getLastEventTime,
                    queryDTO.getLastEventEndTime()
            );
        }

        wrapper.orderByAsc(
                AfterSalesCase::getCaseStatus
        );

        wrapper.orderByDesc(
                AfterSalesCase::getPriority
        );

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

        return PageResult.of(
                page.getRecords()
                        .stream()
                        .map(this::toPageVO)
                        .toList(),
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 2. 后台查询售后详情
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public AfterSalesCaseDetailVO getAfterSalesCaseDetail(
            Long caseId) {

        AdminUser currentAdmin =
                getCurrentAdminUser();

        AfterSalesCase caseEntity =
                getCaseOrThrow(caseId);

        checkCaseDataScope(
                currentAdmin,
                caseEntity
        );

        Object sourceDetail =
                buildSourceDetail(caseEntity);

        return afterSalesCoreService.buildCaseDetail(
                caseEntity,
                true,
                false,
                sourceDetail
        );
    }

    // =========================================================
    // 3. 分派售后案件
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AfterSalesOperationResultVO assignAfterSalesCase(
            Long caseId,
            AfterSalesAssignRequest request) {

        AdminUser currentAdmin =
                getCurrentAdminUser();

        normalizeAssignRequest(request);
        validateAssignRequest(request);

        String idempotentKey =
                ASSIGN_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + caseId
                        + ":"
                        + request.getRequestId();

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("operationType", OPERATION_ASSIGN);
        hashParams.put("adminId", currentAdmin.getId());
        hashParams.put("caseId", caseId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("assigneeAdminId", request.getAssigneeAdminId());
        hashParams.put("remark", request.getRemark());

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AFTER_SALES_ADMIN_ASSIGN
                        .getCode(),
                caseId,
                String.valueOf(caseId),
                requestHash,
                null,
                currentAdmin.getId(),
                AfterSalesOperationResultVO.class,
                () -> doAssignAfterSalesCase(
                        caseId,
                        request,
                        currentAdmin,
                        hashParams
                )
        );
    }

    private AfterSalesOperationResultVO doAssignAfterSalesCase(
            Long caseId,
            AfterSalesAssignRequest request,
            AdminUser currentAdmin,
            Map<String, Object> logParam) {

        AfterSalesCase caseEntity =
                afterSalesCoreService.getCaseForUpdate(caseId);

        checkCaseDataScope(
                currentAdmin,
                caseEntity
        );

        if (!AfterSalesCaseStatusEnum.canAssign(
                caseEntity.getCaseStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_STATUS_NOT_ALLOWED,
                    "当前售后案件状态不允许分派"
            );
        }

        AdminUser assignee =
                getAssignableAdminOrThrow(
                        request.getAssigneeAdminId(),
                        caseEntity
                );

        Integer beforeStatus =
                caseEntity.getCaseStatus();

        Integer afterStatus =
                AfterSalesCaseStatusEnum.SUBMITTED
                        .getCode()
                        .equals(beforeStatus)
                        ? AfterSalesCaseStatusEnum.PROCESSING
                        .getCode()
                        : beforeStatus;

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
                AfterSalesCase::getAssigneeAdminId,
                assignee.getId()
        );

        wrapper.set(
                AfterSalesCase::getCaseStatus,
                afterStatus
        );

        wrapper.set(
                AfterSalesCase::getUpdateTime,
                now
        );

        wrapper.set(
                AfterSalesCase::getUpdateUser,
                currentAdmin.getId()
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

        AfterSalesCase updatedCase =
                getCaseOrThrow(caseId);

        afterSalesCoreService.addTimeline(
                buildAssignTimelineCommand(
                        updatedCase,
                        beforeStatus,
                        afterStatus,
                        currentAdmin,
                        assignee,
                        request
                )
        );

        createAssignedOutboxEvent(
                updatedCase,
                currentAdmin,
                assignee,
                request
        );

        AfterSalesCase latestCase =
                getCaseOrThrow(caseId);

        AfterSalesOperationResultVO result =
                AfterSalesOperationResultVO.builder()
                        .caseId(latestCase.getId())
                        .caseNo(latestCase.getCaseNo())
                        .beforeStatus(beforeStatus)
                        .beforeStatusText(
                                AfterSalesCaseStatusEnum.getDesc(
                                        beforeStatus
                                )
                        )
                        .afterStatus(latestCase.getCaseStatus())
                        .afterStatusText(
                                AfterSalesCaseStatusEnum.getDesc(
                                        latestCase.getCaseStatus()
                                )
                        )
                        .version(latestCase.getVersion())
                        .operationTime(LocalDateTime.now())
                        .message("售后案件分派成功")
                        .build();

        recordAdminOperationLog(
                currentAdmin,
                OPERATION_ASSIGN,
                latestCase.getId(),
                latestCase.getCaseNo(),
                logParam,
                result
        );

        return result;
    }

    // =========================================================
    // 4. 添加售后备注
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AfterSalesNoteVO addAfterSalesNote(
            Long caseId,
            AfterSalesNoteRequest request) {

        AdminUser currentAdmin =
                getCurrentAdminUser();

        normalizeNoteRequest(request);
        validateNoteRequest(request);

        String idempotentKey =
                NOTE_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + caseId
                        + ":"
                        + request.getRequestId();

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("operationType", OPERATION_NOTE);
        hashParams.put("adminId", currentAdmin.getId());
        hashParams.put("caseId", caseId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("noteType", request.getNoteType());
        hashParams.put("visibility", request.getVisibility());
        hashParams.put("content", request.getContent());

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AFTER_SALES_ADMIN_NOTE
                        .getCode(),
                caseId,
                String.valueOf(caseId),
                requestHash,
                null,
                currentAdmin.getId(),
                AfterSalesNoteVO.class,
                () -> doAddAfterSalesNote(
                        caseId,
                        request,
                        currentAdmin,
                        hashParams
                )
        );
    }

    private AfterSalesNoteVO doAddAfterSalesNote(
            Long caseId,
            AfterSalesNoteRequest request,
            AdminUser currentAdmin,
            Map<String, Object> logParam) {

        AfterSalesCase caseEntity =
                afterSalesCoreService.getCaseForUpdate(caseId);

        checkCaseDataScope(
                currentAdmin,
                caseEntity
        );

        AfterSalesNoteCreateCommand command =
                new AfterSalesNoteCreateCommand();

        command.setCaseId(caseEntity.getId());
        command.setAdminId(currentAdmin.getId());
        command.setNoteType(request.getNoteType());
        command.setVisibility(request.getVisibility());
        command.setContent(request.getContent());
        command.setCreateTimeline(true);

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put("adminId", currentAdmin.getId());
        snapshot.put("adminName", currentAdmin.getRealName());
        snapshot.put("noteType", request.getNoteType());
        snapshot.put("visibility", request.getVisibility());

        command.setSnapshot(snapshot);

        AfterSalesNoteVO result =
                afterSalesCoreService.addNote(command);

        recordAdminOperationLog(
                currentAdmin,
                OPERATION_NOTE,
                caseEntity.getId(),
                caseEntity.getCaseNo(),
                logParam,
                result
        );

        return result;
    }

    // =========================================================
    // 5. 关闭售后案件
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AfterSalesOperationResultVO closeAfterSalesCase(
            Long caseId,
            AfterSalesCloseRequest request) {

        AdminUser currentAdmin =
                getCurrentAdminUser();

        normalizeCloseRequest(request);
        validateCloseRequest(request);

        String idempotentKey =
                CLOSE_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + caseId
                        + ":"
                        + request.getRequestId();

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("operationType", OPERATION_CLOSE);
        hashParams.put("adminId", currentAdmin.getId());
        hashParams.put("caseId", caseId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("closeStatus", request.getCloseStatus());
        hashParams.put("closeReason", request.getCloseReason());
        hashParams.put("visibleToUser", request.getVisibleToUser());

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AFTER_SALES_ADMIN_CLOSE
                        .getCode(),
                caseId,
                String.valueOf(caseId),
                requestHash,
                null,
                currentAdmin.getId(),
                AfterSalesOperationResultVO.class,
                () -> doCloseAfterSalesCase(
                        caseId,
                        request,
                        currentAdmin,
                        hashParams
                )
        );
    }

    private AfterSalesOperationResultVO doCloseAfterSalesCase(
            Long caseId,
            AfterSalesCloseRequest request,
            AdminUser currentAdmin,
            Map<String, Object> logParam) {

        AfterSalesCase caseEntity =
                afterSalesCoreService.getCaseForUpdate(caseId);

        checkCaseDataScope(
                currentAdmin,
                caseEntity
        );

        if (!AfterSalesCaseStatusEnum.canClose(
                caseEntity.getCaseStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_STATUS_NOT_ALLOWED,
                    "当前售后案件状态不允许关闭"
            );
        }

        Integer beforeStatus =
                caseEntity.getCaseStatus();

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
                request.getCloseStatus()
        );

        wrapper.set(
                AfterSalesCase::getCloseReason,
                request.getCloseReason()
        );

        if (AfterSalesCaseStatusEnum.RESOLVED
                .getCode()
                .equals(request.getCloseStatus())) {

            wrapper.set(
                    AfterSalesCase::getResolvedTime,
                    now
            );
        }

        if (AfterSalesCaseStatusEnum.CLOSED
                .getCode()
                .equals(request.getCloseStatus())
                || AfterSalesCaseStatusEnum.REJECTED
                .getCode()
                .equals(request.getCloseStatus())) {

            wrapper.set(
                    AfterSalesCase::getClosedTime,
                    now
            );
        }

        wrapper.set(
                AfterSalesCase::getUpdateTime,
                now
        );

        wrapper.set(
                AfterSalesCase::getUpdateUser,
                currentAdmin.getId()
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

        AfterSalesCase updatedCase =
                getCaseOrThrow(caseId);

        afterSalesCoreService.addTimeline(
                buildCloseTimelineCommand(
                        updatedCase,
                        beforeStatus,
                        request,
                        currentAdmin
                )
        );

        createClosedOutboxEvent(
                updatedCase,
                currentAdmin,
                request
        );

        AfterSalesCase latestCase =
                getCaseOrThrow(caseId);

        AfterSalesOperationResultVO result =
                AfterSalesOperationResultVO.builder()
                        .caseId(latestCase.getId())
                        .caseNo(latestCase.getCaseNo())
                        .beforeStatus(beforeStatus)
                        .beforeStatusText(
                                AfterSalesCaseStatusEnum.getDesc(
                                        beforeStatus
                                )
                        )
                        .afterStatus(latestCase.getCaseStatus())
                        .afterStatusText(
                                AfterSalesCaseStatusEnum.getDesc(
                                        latestCase.getCaseStatus()
                                )
                        )
                        .version(latestCase.getVersion())
                        .operationTime(LocalDateTime.now())
                        .message("售后案件处理完成")
                        .build();

        recordAdminOperationLog(
                currentAdmin,
                OPERATION_CLOSE,
                latestCase.getId(),
                latestCase.getCaseNo(),
                logParam,
                result
        );

        return result;
    }

    // =========================================================
    // 时间线命令
    // =========================================================

    private AfterSalesTimelineCreateCommand buildAssignTimelineCommand(
            AfterSalesCase caseEntity,
            Integer beforeStatus,
            Integer afterStatus,
            AdminUser currentAdmin,
            AdminUser assignee,
            AfterSalesAssignRequest request) {

        AfterSalesTimelineCreateCommand command =
                new AfterSalesTimelineCreateCommand();

        command.setCaseId(caseEntity.getId());
        command.setEventType(
                AfterSalesTimelineEventTypeConstant.CASE_ASSIGNED
        );
        command.setEventTitle("售后案件已分派");
        command.setEventContent(
                StringUtils.hasText(request.getRemark())
                        ? request.getRemark()
                        : "售后案件已分派给管理员处理"
        );
        command.setFromStatus(beforeStatus);
        command.setToStatus(afterStatus);
        command.setOperatorType(
                AfterSalesOperatorTypeEnum.ADMIN.getCode()
        );
        command.setOperatorId(currentAdmin.getId());
        command.setOperatorNameSnapshot(
                adminDisplayName(currentAdmin)
        );

        /*
         * 分派属于后台内部动作。
         * 第一版不对用户展示，避免暴露内部管理员流转。
         */
        command.setVisibleToUser(false);

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put("assignAdminId", currentAdmin.getId());
        snapshot.put("assignAdminName", adminDisplayName(currentAdmin));
        snapshot.put("assigneeAdminId", assignee.getId());
        snapshot.put("assigneeAdminName", adminDisplayName(assignee));
        snapshot.put("remark", request.getRemark());

        command.setSnapshot(snapshot);

        return command;
    }

    private AfterSalesTimelineCreateCommand buildCloseTimelineCommand(
            AfterSalesCase caseEntity,
            Integer beforeStatus,
            AfterSalesCloseRequest request,
            AdminUser currentAdmin) {

        AfterSalesTimelineCreateCommand command =
                new AfterSalesTimelineCreateCommand();

        command.setCaseId(caseEntity.getId());
        command.setEventType(
                AfterSalesTimelineEventTypeConstant.CASE_CLOSED
        );
        command.setEventTitle(
                closeEventTitle(request.getCloseStatus())
        );
        command.setEventContent(
                request.getCloseReason()
        );
        command.setFromStatus(beforeStatus);
        command.setToStatus(request.getCloseStatus());
        command.setOperatorType(
                AfterSalesOperatorTypeEnum.ADMIN.getCode()
        );
        command.setOperatorId(currentAdmin.getId());
        command.setOperatorNameSnapshot(
                adminDisplayName(currentAdmin)
        );
        command.setVisibleToUser(
                Boolean.TRUE.equals(
                        request.getVisibleToUser()
                )
        );

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put("adminId", currentAdmin.getId());
        snapshot.put("adminName", adminDisplayName(currentAdmin));
        snapshot.put("closeStatus", request.getCloseStatus());
        snapshot.put("closeReason", request.getCloseReason());

        command.setSnapshot(snapshot);

        return command;
    }

    // =========================================================
    // Outbox
    // =========================================================

    private void createAssignedOutboxEvent(
            AfterSalesCase caseEntity,
            AdminUser currentAdmin,
            AdminUser assignee,
            AfterSalesAssignRequest request) {

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(caseEntity.getSchoolId());
        command.setCampusId(caseEntity.getCampusId());
        command.setEventKey(
                CASE_ASSIGNED_EVENT_KEY_PREFIX
                        + caseEntity.getId()
                        + ":"
                        + request.getRequestId()
        );
        command.setEventType(
                AfterSalesOutboxEventTypeConstant.CASE_ASSIGNED
        );
        command.setAggregateType(
                AfterSalesAggregateTypeConstant.AFTER_SALES_CASE
        );
        command.setAggregateId(caseEntity.getId());
        command.setAggregateNo(caseEntity.getCaseNo());
        command.setMqTopic(afterSalesMqProperties.getTopic());
        command.setMqTag(
                afterSalesMqProperties.getCaseAssignedTag()
        );
        command.setMqKeys(
                "AFTER_SALES_CASE:"
                        + caseEntity.getId()
                        + ":ASSIGNED:"
                        + assignee.getId()
        );

        Map<String, Object> payload =
                new TreeMap<>();

        payload.put("caseId", caseEntity.getId());
        payload.put("caseNo", caseEntity.getCaseNo());
        payload.put("assigneeAdminId", assignee.getId());
        payload.put("assigneeAdminName", adminDisplayName(assignee));
        payload.put("operatorAdminId", currentAdmin.getId());
        payload.put("remark", request.getRemark());

        command.setPayload(payload);
        command.setScheduledTime(LocalDateTime.now());
        command.setMaxRetryCount(
                afterSalesMqProperties.getMaxPublishRetryCount()
        );
        command.setOperatorId(currentAdmin.getId());

        outboxEventCreateService.createOrGetEvent(command);
    }

    private void createClosedOutboxEvent(
            AfterSalesCase caseEntity,
            AdminUser currentAdmin,
            AfterSalesCloseRequest request) {

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(caseEntity.getSchoolId());
        command.setCampusId(caseEntity.getCampusId());
        command.setEventKey(
                CASE_CLOSED_EVENT_KEY_PREFIX
                        + caseEntity.getId()
                        + ":"
                        + request.getRequestId()
        );
        command.setEventType(
                AfterSalesOutboxEventTypeConstant.CASE_CLOSED
        );
        command.setAggregateType(
                AfterSalesAggregateTypeConstant.AFTER_SALES_CASE
        );
        command.setAggregateId(caseEntity.getId());
        command.setAggregateNo(caseEntity.getCaseNo());
        command.setMqTopic(afterSalesMqProperties.getTopic());
        command.setMqTag(
                afterSalesMqProperties.getCaseClosedTag()
        );
        command.setMqKeys(
                "AFTER_SALES_CASE:"
                        + caseEntity.getId()
                        + ":CLOSED"
        );

        Map<String, Object> payload =
                new TreeMap<>();

        payload.put("caseId", caseEntity.getId());
        payload.put("caseNo", caseEntity.getCaseNo());
        payload.put("closeStatus", request.getCloseStatus());
        payload.put("closeReason", request.getCloseReason());
        payload.put("operatorAdminId", currentAdmin.getId());

        command.setPayload(payload);
        command.setScheduledTime(LocalDateTime.now());
        command.setMaxRetryCount(
                afterSalesMqProperties.getMaxPublishRetryCount()
        );
        command.setOperatorId(currentAdmin.getId());

        outboxEventCreateService.createOrGetEvent(command);
    }

    // =========================================================
    // 源业务详情
    // =========================================================

    private Object buildSourceDetail(
            AfterSalesCase caseEntity) {

        if (AfterSalesSourceTypeEnum.COMPLAINT
                .getCode()
                .equals(caseEntity.getSourceType())) {

            OrderComplaint complaint =
                    orderComplaintMapper.selectById(
                            caseEntity.getSourceId()
                    );

            if (complaint == null
                    || isDeleted(complaint.getDeleted())) {
                return null;
            }

            Map<String, Object> detail =
                    new TreeMap<>();

            detail.put("id", complaint.getId());
            detail.put("complaintNo", complaint.getComplaintNo());
            detail.put("orderId", complaint.getOrderId());
            detail.put("orderNo", complaint.getOrderNo());
            detail.put("userId", complaint.getUserId());
            detail.put("runnerId", complaint.getRunnerId());
            detail.put("complaintType", complaint.getComplaintType());
            detail.put("complaintTypeText",
                    complaintTypeText(complaint.getComplaintType()));
            detail.put("complaintContent",
                    complaint.getComplaintContent());
            detail.put("complaintStatus",
                    complaint.getComplaintStatus());
            detail.put("complaintStatusText",
                    complaintStatusText(
                            complaint.getComplaintStatus()
                    ));
            detail.put("handleUser", complaint.getHandleUser());
            detail.put("handleTime", complaint.getHandleTime());
            detail.put("handleResult", complaint.getHandleResult());
            detail.put("refundAmount", complaint.getRefundAmount());
            detail.put("penaltyAmount", complaint.getPenaltyAmount());
            detail.put("createTime", complaint.getCreateTime());
            detail.put("updateTime", complaint.getUpdateTime());

            return detail;
        }

        if (AfterSalesSourceTypeEnum.ORDER_CANCEL
                .getCode()
                .equals(caseEntity.getSourceType())) {

            OrderCancelRequest cancelRequest =
                    orderCancelRequestMapper.selectById(
                            caseEntity.getSourceId()
                    );

            if (cancelRequest == null
                    || isDeleted(cancelRequest.getDeleted())) {
                return null;
            }

            Map<String, Object> detail =
                    new TreeMap<>();

            detail.put("id", cancelRequest.getId());
            detail.put("cancelNo", cancelRequest.getCancelNo());
            detail.put("orderId", cancelRequest.getOrderId());
            detail.put("orderNo", cancelRequest.getOrderNo());
            detail.put("requesterType",
                    cancelRequest.getRequesterType());
            detail.put("requesterTypeText",
                    roleText(cancelRequest.getRequesterType()));
            detail.put("requesterId",
                    cancelRequest.getRequesterId());
            detail.put("cancelReasonType",
                    cancelRequest.getCancelReasonType());
            detail.put("cancelReasonTypeText",
                    cancelReasonTypeText(
                            cancelRequest.getCancelReasonType()
                    ));
            detail.put("cancelReason",
                    cancelRequest.getCancelReason());
            detail.put("cancelStatus",
                    cancelRequest.getCancelStatus());
            detail.put("cancelStatusText",
                    cancelStatusText(
                            cancelRequest.getCancelStatus()
                    ));
            detail.put("handleUser",
                    cancelRequest.getHandleUser());
            detail.put("handleTime",
                    cancelRequest.getHandleTime());
            detail.put("handleResult",
                    cancelRequest.getHandleResult());
            detail.put("createTime",
                    cancelRequest.getCreateTime());
            detail.put("updateTime",
                    cancelRequest.getUpdateTime());

            return detail;
        }

        if (AfterSalesSourceTypeEnum.REFUND
                .getCode()
                .equals(caseEntity.getSourceType())) {

            RefundRecord refund =
                    refundRecordMapper.selectById(
                            caseEntity.getSourceId()
                    );

            if (refund == null
                    || isDeleted(refund.getDeleted())) {
                return null;
            }

            Map<String, Object> detail =
                    new TreeMap<>();

            detail.put("id", refund.getId());
            detail.put("refundNo", refund.getRefundNo());
            detail.put("outRefundNo", refund.getOutRefundNo());
            detail.put("orderId", refund.getOrderId());
            detail.put("orderNo", refund.getOrderNo());
            detail.put("paymentId", refund.getPaymentId());
            detail.put("payNo", refund.getPayNo());
            detail.put("userId", refund.getUserId());
            detail.put("refundChannel", refund.getRefundChannel());
            detail.put("refundAmount", refund.getRefundAmount());
            detail.put("refundStatus", refund.getRefundStatus());
            detail.put("refundStatusText",
                    refundStatusText(refund.getRefundStatus()));
            detail.put("refundReason", refund.getRefundReason());
            detail.put("transactionRefundId",
                    refund.getTransactionRefundId());
            detail.put("notifyStatus", refund.getNotifyStatus());
            detail.put("notifyCount", refund.getNotifyCount());
            detail.put("lastNotifyTime", refund.getLastNotifyTime());
            detail.put("refundTime", refund.getRefundTime());
            detail.put("callbackContent", refund.getCallbackContent());
            detail.put("createTime", refund.getCreateTime());
            detail.put("updateTime", refund.getUpdateTime());

            return detail;
        }

        /*
         * REVIEW_APPEAL 来源后续如果你要纳入 P04 后台详情，
         * 再把 ReviewAppeal 实体和 Mapper 贴给我，我单独补。
         */
        return null;
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private AfterSalesCasePageVO toPageVO(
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
                        userDisplayName(entity.getApplicantId())
                )
                .respondentId(entity.getRespondentId())
                .respondentRole(entity.getRespondentRole())
                .respondentRoleText(
                        AfterSalesOperatorTypeEnum.getDesc(
                                entity.getRespondentRole()
                        )
                )
                .respondentName(
                        userDisplayName(entity.getRespondentId())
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
                        adminDisplayName(
                                entity.getAssigneeAdminId()
                        )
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
    // 管理员、数据权限
    // =========================================================

    private AdminUser getCurrentAdminUser() {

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

        Long adminId;

        try {
            adminId =
                    Long.valueOf(loginId.toString());
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员登录ID不合法"
            );
        }

        AdminUser adminUser =
                adminUserMapper.selectById(adminId);

        if (adminUser == null
                || isDeleted(adminUser.getDeleted())
                || !ADMIN_STATUS_NORMAL.equals(
                adminUser.getAdminStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员账号不存在或已禁用"
            );
        }

        return adminUser;
    }

    private void applyAdminDataScope(
            LambdaQueryWrapper<AfterSalesCase> wrapper,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        wrapper.eq(
                AfterSalesCase::getSchoolId,
                adminUser.getSchoolId()
        );

        wrapper.eq(
                AfterSalesCase::getCampusId,
                adminUser.getCampusId()
        );
    }

    private void checkCaseDataScope(
            AdminUser adminUser,
            AfterSalesCase caseEntity) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        boolean sameSchool =
                safeEquals(
                        adminUser.getSchoolId(),
                        caseEntity.getSchoolId()
                );

        boolean sameCampus =
                safeEquals(
                        adminUser.getCampusId(),
                        caseEntity.getCampusId()
                );

        if (!sameSchool || !sameCampus) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权操作该校区售后案件"
            );
        }
    }

    private AdminUser getAssignableAdminOrThrow(
            Long assigneeAdminId,
            AfterSalesCase caseEntity) {

        if (assigneeAdminId == null
                || assigneeAdminId <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_ASSIGN_ADMIN_INVALID,
                    "分派管理员不合法"
            );
        }

        AdminUser assignee =
                adminUserMapper.selectById(assigneeAdminId);

        if (assignee == null
                || isDeleted(assignee.getDeleted())
                || !ADMIN_STATUS_NORMAL.equals(
                assignee.getAdminStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_ASSIGN_ADMIN_INVALID,
                    "分派管理员不存在或已禁用"
            );
        }

        /*
         * 超级管理员可以处理所有校区。
         * 普通管理员只能处理自己校区的售后。
         */
        if (!isSuperAdmin(assignee)) {
            boolean sameSchool =
                    safeEquals(
                            assignee.getSchoolId(),
                            caseEntity.getSchoolId()
                    );

            boolean sameCampus =
                    safeEquals(
                            assignee.getCampusId(),
                            caseEntity.getCampusId()
                    );

            if (!sameSchool || !sameCampus) {
                throw new BusinessException(
                        ErrorCodeEnum.AFTER_SALES_ASSIGN_ADMIN_INVALID,
                        "不能分派给其他校区管理员"
                );
            }
        }

        return assignee;
    }

    private boolean isSuperAdmin(AdminUser adminUser) {
        return adminUser != null
                && SUPER_ADMIN_FLAG.equals(
                adminUser.getSuperAdminFlag()
        );
    }

    // =========================================================
    // 查询案件
    // =========================================================

    private AfterSalesCase getCaseOrThrow(
            Long caseId) {

        if (caseId == null || caseId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件ID不合法"
            );
        }

        AfterSalesCase entity =
                afterSalesCaseMapper.selectById(caseId);

        if (entity == null
                || isDeleted(entity.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_NOT_FOUND,
                    "售后案件不存在"
            );
        }

        return entity;
    }

    // =========================================================
    // 参数标准化与校验
    // =========================================================

    private void normalizePageQuery(
            AfterSalesCasePageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件分页参数不能为空"
            );
        }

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

        queryDTO.setCaseNo(trimToNull(queryDTO.getCaseNo()));
        queryDTO.setSourceType(trimToNull(queryDTO.getSourceType()));
        queryDTO.setSourceNo(trimToNull(queryDTO.getSourceNo()));
        queryDTO.setOrderNo(trimToNull(queryDTO.getOrderNo()));
    }

    private void normalizeAssignRequest(
            AfterSalesAssignRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分派请求不能为空"
            );
        }

        request.setRequestId(trimToNull(request.getRequestId()));
        request.setRemark(trimToNull(request.getRemark()));
    }

    private void validateAssignRequest(
            AfterSalesAssignRequest request) {

        validateRequestId(request.getRequestId());

        if (request.getAssigneeAdminId() == null
                || request.getAssigneeAdminId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_ASSIGN_ADMIN_INVALID,
                    "处理管理员ID不能为空"
            );
        }

        if (StringUtils.hasText(request.getRemark())
                && request.getRemark().length() > 500) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分派备注长度不能超过500位"
            );
        }
    }

    private void normalizeNoteRequest(
            AfterSalesNoteRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后备注请求不能为空"
            );
        }

        request.setRequestId(trimToNull(request.getRequestId()));
        request.setContent(trimToNull(request.getContent()));
    }

    private void validateNoteRequest(
            AfterSalesNoteRequest request) {

        validateRequestId(request.getRequestId());

        if (!AfterSalesNoteTypeEnum.isValid(
                request.getNoteType())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "备注类型不合法"
            );
        }

        if (!AfterSalesNoteVisibilityEnum.isValid(
                request.getVisibility())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "备注可见性不合法"
            );
        }

        if (!StringUtils.hasText(request.getContent())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "备注内容不能为空"
            );
        }

        if (request.getContent().length() > 1000) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "备注内容长度不能超过1000位"
            );
        }
    }

    private void normalizeCloseRequest(
            AfterSalesCloseRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "关闭售后请求不能为空"
            );
        }

        request.setRequestId(trimToNull(request.getRequestId()));
        request.setCloseReason(trimToNull(request.getCloseReason()));

        if (request.getVisibleToUser() == null) {
            request.setVisibleToUser(true);
        }
    }

    private void validateCloseRequest(
            AfterSalesCloseRequest request) {

        validateRequestId(request.getRequestId());

        boolean validCloseStatus =
                AfterSalesCaseStatusEnum.RESOLVED
                        .getCode()
                        .equals(request.getCloseStatus())
                        || AfterSalesCaseStatusEnum.CLOSED
                        .getCode()
                        .equals(request.getCloseStatus())
                        || AfterSalesCaseStatusEnum.REJECTED
                        .getCode()
                        .equals(request.getCloseStatus());

        if (!validCloseStatus) {
            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_STATUS_NOT_ALLOWED,
                    "关闭状态只能是已解决、已关闭或已驳回"
            );
        }

        if (!StringUtils.hasText(request.getCloseReason())) {
            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CLOSE_REASON_REQUIRED,
                    "关闭原因不能为空"
            );
        }

        if (request.getCloseReason().length() > 500) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "关闭原因长度不能超过500位"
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
    // 文案
    // =========================================================

    private String closeEventTitle(Integer closeStatus) {
        if (AfterSalesCaseStatusEnum.RESOLVED
                .getCode()
                .equals(closeStatus)) {
            return "售后案件已解决";
        }

        if (AfterSalesCaseStatusEnum.REJECTED
                .getCode()
                .equals(closeStatus)) {
            return "售后案件已驳回";
        }

        return "售后案件已关闭";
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

    private String complaintStatusText(Integer status) {
        if (Integer.valueOf(0).equals(status)) {
            return "待处理";
        }
        if (Integer.valueOf(1).equals(status)) {
            return "处理中";
        }
        if (Integer.valueOf(2).equals(status)) {
            return "已退款";
        }
        if (Integer.valueOf(3).equals(status)) {
            return "已结算";
        }
        if (Integer.valueOf(4).equals(status)) {
            return "已驳回";
        }
        if (Integer.valueOf(5).equals(status)) {
            return "已关闭";
        }
        return "";
    }

    private String cancelStatusText(Integer status) {
        if (Integer.valueOf(0).equals(status)) {
            return "待处理";
        }
        if (Integer.valueOf(1).equals(status)) {
            return "已同意";
        }
        if (Integer.valueOf(2).equals(status)) {
            return "已拒绝";
        }
        if (Integer.valueOf(3).equals(status)) {
            return "已撤销";
        }
        return "";
    }

    private String refundStatusText(Integer status) {
        if (Integer.valueOf(0).equals(status)) {
            return "处理中";
        }
        if (Integer.valueOf(1).equals(status)) {
            return "退款成功";
        }
        if (Integer.valueOf(2).equals(status)) {
            return "退款失败";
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

        if (Integer.valueOf(4).equals(role)) {
            return "系统";
        }

        return "";
    }

    private String adminDisplayName(Long adminId) {
        if (adminId == null) {
            return null;
        }

        AdminUser adminUser =
                adminUserMapper.selectById(adminId);

        if (adminUser == null
                || isDeleted(adminUser.getDeleted())) {
            return "管理员" + adminId;
        }

        return adminDisplayName(adminUser);
    }

    private String adminDisplayName(AdminUser adminUser) {
        if (adminUser == null) {
            return null;
        }

        if (StringUtils.hasText(adminUser.getRealName())) {
            return adminUser.getRealName();
        }

        if (StringUtils.hasText(adminUser.getUsername())) {
            return adminUser.getUsername();
        }

        return "管理员" + adminUser.getId();
    }

    private String userDisplayName(Long userId) {
        if (userId == null) {
            return null;
        }

        return "用户" + userId;
    }

    // =========================================================
    // 日志、工具
    // =========================================================

    private void recordAdminOperationLog(
            AdminUser adminUser,
            String operationType,
            Long bizId,
            String bizNo,
            Object requestParam,
            Object responseResult) {

        adminOperationLogService.recordSuccess(
                adminUser,
                MODULE_NAME,
                operationType,
                bizId,
                bizNo,
                toJsonSilently(requestParam),
                toJsonSilently(responseResult)
        );
    }

    private String toJsonSilently(Object value) {
        if (value == null) {
            return null;
        }

        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            return String.valueOf(value);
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
                    MessageDigest.getInstance("SHA-256");

            byte[] hash =
                    digest.digest(
                            json.getBytes(StandardCharsets.UTF_8)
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

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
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

    private boolean safeEquals(Long left, Long right) {
        if (left == null || right == null) {
            return false;
        }

        return left.equals(right);
    }
}