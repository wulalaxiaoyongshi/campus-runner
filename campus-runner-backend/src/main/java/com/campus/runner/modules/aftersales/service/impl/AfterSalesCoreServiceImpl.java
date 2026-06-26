package com.campus.runner.modules.aftersales.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.aftersales.config.AfterSalesMqProperties;
import com.campus.runner.modules.aftersales.dto.AfterSalesCaseCreateCommand;
import com.campus.runner.modules.aftersales.dto.AfterSalesNoteCreateCommand;
import com.campus.runner.modules.aftersales.dto.AfterSalesTimelineCreateCommand;
import com.campus.runner.modules.aftersales.entity.AfterSalesCase;
import com.campus.runner.modules.aftersales.entity.AfterSalesNote;
import com.campus.runner.modules.aftersales.entity.AfterSalesTimeline;
import com.campus.runner.modules.aftersales.enums.*;
import com.campus.runner.modules.aftersales.mapper.AfterSalesCaseMapper;
import com.campus.runner.modules.aftersales.mapper.AfterSalesNoteMapper;
import com.campus.runner.modules.aftersales.mapper.AfterSalesTimelineMapper;
import com.campus.runner.modules.aftersales.service.AfterSalesCoreService;
import com.campus.runner.modules.aftersales.support.AfterSalesNoGenerator;
import com.campus.runner.modules.aftersales.vo.AfterSalesCaseCreateResultVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesCaseDetailVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesNoteVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesTimelineVO;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 售后案件核心服务实现。
 *
 * 企业级关键点：
 * 1. sourceType + sourceId 防重复创建统一售后案件。
 * 2. 创建案件、时间线、Outbox 放在同一个事务中。
 * 3. 时间线只追加，不覆盖。
 * 4. 案件 last_event_type / last_event_time 每次时间线更新时同步刷新。
 * 5. Outbox 复用 P02 的可靠事件发布机制。
 */
@Service
@RequiredArgsConstructor
public class AfterSalesCoreServiceImpl
        implements AfterSalesCoreService {

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    private static final Long NOT_DELETED = 0L;

    private static final int MAX_CASE_TITLE_LENGTH = 128;

    private static final int MAX_CASE_DESC_LENGTH = 1000;

    private static final int MAX_EVENT_TITLE_LENGTH = 128;

    private static final int MAX_EVENT_CONTENT_LENGTH = 1000;

    private static final int MAX_NOTE_CONTENT_LENGTH = 1000;

    private static final String CASE_CREATED_EVENT_KEY_PREFIX =
            "AFTER_SALES_CASE_CREATED:";

    private static final String NOTE_ADDED_EVENT_KEY_PREFIX =
            "AFTER_SALES_NOTE_ADDED:";

    private final AfterSalesCaseMapper afterSalesCaseMapper;

    private final AfterSalesTimelineMapper afterSalesTimelineMapper;

    private final AfterSalesNoteMapper afterSalesNoteMapper;

    private final AfterSalesNoGenerator afterSalesNoGenerator;

    private final AfterSalesMqProperties afterSalesMqProperties;

    private final OutboxEventCreateService outboxEventCreateService;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 创建或获取统一售后案件
    // =========================================================

    @Override
    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public AfterSalesCaseCreateResultVO createOrGetCase(
            AfterSalesCaseCreateCommand command) {

        normalizeCaseCreateCommand(command);
        validateCaseCreateCommand(command);

        /*
         * 1. 根据来源业务加锁查询。
         *
         * 例如：
         * COMPLAINT + complaint.id
         * REFUND + refund_record.id
         *
         * 一个来源业务只能对应一个统一售后案件。
         */
        AfterSalesCase existing =
                afterSalesCaseMapper.selectBySourceForUpdate(
                        command.getSourceType(),
                        command.getSourceId()
                );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {

            return buildCreateResult(
                    existing,
                    false,
                    true,
                    "售后案件已存在，本次直接返回已有案件"
            );
        }

        AfterSalesCase created =
                createCaseEntity(command);

        /*
         * 2. 写用户可见的案件创建时间线。
         */
        addTimeline(
                buildCaseCreatedTimelineCommand(
                        created,
                        command
                )
        );

        /*
         * 3. 写 Outbox 事件。
         */
        createCaseCreatedOutboxEvent(created);

        /*
         * 4. 重新查询一次，拿到 last_event/version 的最新值。
         */
        AfterSalesCase reloaded =
                afterSalesCaseMapper.selectById(
                        created.getId()
                );

        return buildCreateResult(
                reloaded == null ? created : reloaded,
                true,
                false,
                "售后案件创建成功"
        );
    }

    private AfterSalesCase createCaseEntity(
            AfterSalesCaseCreateCommand command) {

        LocalDateTime now =
                LocalDateTime.now();

        AfterSalesCase entity =
                new AfterSalesCase();

        entity.setSchoolId(command.getSchoolId());
        entity.setCampusId(command.getCampusId());

        entity.setCaseNo(
                afterSalesNoGenerator.afterSalesCaseNo()
        );

        entity.setCaseType(command.getCaseType());

        entity.setSourceType(command.getSourceType());
        entity.setSourceId(command.getSourceId());
        entity.setSourceNo(command.getSourceNo());

        entity.setOrderId(command.getOrderId());
        entity.setOrderNo(command.getOrderNo());

        entity.setApplicantId(command.getApplicantId());
        entity.setApplicantRole(command.getApplicantRole());

        entity.setRespondentId(command.getRespondentId());
        entity.setRespondentRole(command.getRespondentRole());

        entity.setTitle(command.getTitle());
        entity.setDescription(command.getDescription());

        entity.setCaseStatus(command.getCaseStatus());
        entity.setPriority(command.getPriority());

        entity.setAssigneeAdminId(command.getAssigneeAdminId());

        entity.setSlaDeadline(command.getSlaDeadline());
        entity.setResolvedTime(null);
        entity.setClosedTime(null);
        entity.setCloseReason(null);

        entity.setLastEventType(null);
        entity.setLastEventTime(null);

        entity.setVersion(0);

        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        entity.setCreateUser(command.getOperatorId());
        entity.setUpdateUser(command.getOperatorId());
        entity.setDeleted(0L);

        try {
            int rows =
                    afterSalesCaseMapper.insert(entity);

            if (rows != 1 || entity.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "售后案件创建失败"
                );
            }

            return entity;

        } catch (DuplicateKeyException exception) {

            AfterSalesCase existing =
                    afterSalesCaseMapper.selectBySourceForUpdate(
                            command.getSourceType(),
                            command.getSourceId()
                    );

            if (existing != null
                    && !isDeleted(existing.getDeleted())) {

                return existing;
            }

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_SOURCE_DUPLICATED,
                    "售后案件来源重复"
            );
        }
    }

    // =========================================================
    // 2. 查询案件
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public AfterSalesCase getCaseBySource(
            String sourceType,
            Long sourceId) {

        String normalizedSourceType =
                trimToNull(sourceType);

        if (!StringUtils.hasText(normalizedSourceType)
                || sourceId == null
                || sourceId <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后来源参数不合法"
            );
        }

        return afterSalesCaseMapper.selectBySource(
                normalizedSourceType,
                sourceId
        );
    }

    @Override
    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public AfterSalesCase getCaseForUpdate(
            Long caseId) {

        validateCaseId(caseId);

        AfterSalesCase entity =
                afterSalesCaseMapper.selectByIdForUpdate(
                        caseId
                );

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
    // 3. 添加时间线
    // =========================================================

    @Override
    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public AfterSalesTimelineVO addTimeline(
            AfterSalesTimelineCreateCommand command) {

        normalizeTimelineCommand(command);
        validateTimelineCommand(command);

        AfterSalesCase caseEntity =
                afterSalesCaseMapper.selectByIdForUpdate(
                        command.getCaseId()
                );

        if (caseEntity == null
                || isDeleted(caseEntity.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_NOT_FOUND,
                    "售后案件不存在"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        AfterSalesTimeline timeline =
                new AfterSalesTimeline();

        timeline.setSchoolId(caseEntity.getSchoolId());
        timeline.setCampusId(caseEntity.getCampusId());

        timeline.setCaseId(caseEntity.getId());
        timeline.setCaseNo(caseEntity.getCaseNo());

        timeline.setEventType(command.getEventType());
        timeline.setEventTitle(command.getEventTitle());
        timeline.setEventContent(command.getEventContent());

        timeline.setFromStatus(command.getFromStatus());
        timeline.setToStatus(command.getToStatus());

        timeline.setOperatorType(command.getOperatorType());
        timeline.setOperatorId(command.getOperatorId());
        timeline.setOperatorNameSnapshot(
                command.getOperatorNameSnapshot()
        );

        timeline.setVisibleToUser(
                Boolean.TRUE.equals(command.getVisibleToUser())
                        ? 1
                        : 0
        );

        timeline.setSnapshotJson(
                serializeSnapshot(command.getSnapshot())
        );

        timeline.setCreateTime(now);
        timeline.setUpdateTime(now);
        timeline.setCreateUser(command.getOperatorId());
        timeline.setUpdateUser(command.getOperatorId());
        timeline.setDeleted(0L);

        int rows =
                afterSalesTimelineMapper.insert(timeline);

        if (rows != 1 || timeline.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_TIMELINE_SAVE_FAILED,
                    "售后时间线保存失败"
            );
        }

        touchCaseLastEvent(
                caseEntity,
                command.getEventType(),
                now,
                command.getOperatorId()
        );

        return toTimelineVO(timeline);
    }

    private void touchCaseLastEvent(
            AfterSalesCase caseEntity,
            String eventType,
            LocalDateTime eventTime,
            Long operatorId) {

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
                AfterSalesCase::getLastEventType,
                eventType
        );

        wrapper.set(
                AfterSalesCase::getLastEventTime,
                eventTime
        );

        wrapper.set(
                AfterSalesCase::getUpdateTime,
                eventTime
        );

        wrapper.set(
                AfterSalesCase::getUpdateUser,
                normalizeOperatorId(operatorId)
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
    }

    // =========================================================
    // 4. 添加备注
    // =========================================================

    @Override
    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public AfterSalesNoteVO addNote(
            AfterSalesNoteCreateCommand command) {

        normalizeNoteCommand(command);
        validateNoteCommand(command);

        AfterSalesCase caseEntity =
                afterSalesCaseMapper.selectByIdForUpdate(
                        command.getCaseId()
                );

        if (caseEntity == null
                || isDeleted(caseEntity.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_NOT_FOUND,
                    "售后案件不存在"
            );
        }

        if (!AfterSalesCaseStatusEnum.canAddNote(
                caseEntity.getCaseStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_STATUS_NOT_ALLOWED,
                    "当前售后案件状态不允许添加备注"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        AfterSalesNote note =
                new AfterSalesNote();

        note.setSchoolId(caseEntity.getSchoolId());
        note.setCampusId(caseEntity.getCampusId());

        note.setCaseId(caseEntity.getId());
        note.setCaseNo(caseEntity.getCaseNo());

        note.setAdminId(command.getAdminId());

        note.setNoteType(command.getNoteType());
        note.setVisibility(command.getVisibility());
        note.setContent(command.getContent());

        note.setCreateTime(now);
        note.setUpdateTime(now);
        note.setCreateUser(command.getAdminId());
        note.setUpdateUser(command.getAdminId());
        note.setDeleted(0L);

        int rows =
                afterSalesNoteMapper.insert(note);

        if (rows != 1 || note.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_NOTE_SAVE_FAILED,
                    "售后备注保存失败"
            );
        }

        if (Boolean.TRUE.equals(command.getCreateTimeline())) {
            addTimeline(
                    buildNoteAddedTimelineCommand(
                            caseEntity,
                            note,
                            command
                    )
            );
        }

        createNoteAddedOutboxEvent(
                caseEntity,
                note
        );

        return toNoteVO(note);
    }

    // =========================================================
    // 5. 构建详情
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public AfterSalesCaseDetailVO buildCaseDetail(
            AfterSalesCase caseEntity,
            boolean includeAdminNotes,
            boolean userVisibleOnly,
            Object sourceDetail) {

        if (caseEntity == null
                || isDeleted(caseEntity.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.AFTER_SALES_CASE_NOT_FOUND,
                    "售后案件不存在"
            );
        }

        List<AfterSalesTimelineVO> timelines =
                (userVisibleOnly
                        ? afterSalesTimelineMapper
                        .selectUserVisibleByCaseId(caseEntity.getId())
                        : afterSalesTimelineMapper
                        .selectByCaseId(caseEntity.getId()))
                        .stream()
                        .map(this::toTimelineVO)
                        .toList();

        List<AfterSalesNoteVO> notes =
                includeAdminNotes
                        ? afterSalesNoteMapper
                        .selectByCaseId(caseEntity.getId())
                        .stream()
                        .map(this::toNoteVO)
                        .toList()
                        : List.of();

        return toCaseDetailVO(
                caseEntity,
                timelines,
                notes,
                sourceDetail
        );
    }

    // =========================================================
    // 6. Outbox 事件
    // =========================================================

    private void createCaseCreatedOutboxEvent(
            AfterSalesCase caseEntity) {

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(caseEntity.getSchoolId());
        command.setCampusId(caseEntity.getCampusId());

        command.setEventKey(
                CASE_CREATED_EVENT_KEY_PREFIX
                        + caseEntity.getId()
        );

        command.setEventType(
                AfterSalesOutboxEventTypeConstant.CASE_CREATED
        );

        command.setAggregateType(
                AfterSalesAggregateTypeConstant.AFTER_SALES_CASE
        );

        command.setAggregateId(caseEntity.getId());
        command.setAggregateNo(caseEntity.getCaseNo());

        command.setMqTopic(
                afterSalesMqProperties.getTopic()
        );

        command.setMqTag(
                afterSalesMqProperties.getCaseCreatedTag()
        );

        command.setMqKeys(
                "AFTER_SALES_CASE:"
                        + caseEntity.getId()
                        + ":SOURCE:"
                        + caseEntity.getSourceType()
                        + ":"
                        + caseEntity.getSourceId()
        );

        Map<String, Object> payload =
                new TreeMap<>();

        payload.put("caseId", caseEntity.getId());
        payload.put("caseNo", caseEntity.getCaseNo());
        payload.put("caseType", caseEntity.getCaseType());
        payload.put("sourceType", caseEntity.getSourceType());
        payload.put("sourceId", caseEntity.getSourceId());
        payload.put("sourceNo", caseEntity.getSourceNo());
        payload.put("orderId", caseEntity.getOrderId());
        payload.put("orderNo", caseEntity.getOrderNo());
        payload.put("applicantId", caseEntity.getApplicantId());
        payload.put("applicantRole", caseEntity.getApplicantRole());
        payload.put("caseStatus", caseEntity.getCaseStatus());
        payload.put("priority", caseEntity.getPriority());

        command.setPayload(payload);

        command.setScheduledTime(LocalDateTime.now());

        command.setMaxRetryCount(
                afterSalesMqProperties.getMaxPublishRetryCount()
        );

        command.setOperatorId(caseEntity.getCreateUser());

        outboxEventCreateService.createOrGetEvent(command);
    }

    private void createNoteAddedOutboxEvent(
            AfterSalesCase caseEntity,
            AfterSalesNote note) {

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(caseEntity.getSchoolId());
        command.setCampusId(caseEntity.getCampusId());

        command.setEventKey(
                NOTE_ADDED_EVENT_KEY_PREFIX
                        + note.getId()
        );

        command.setEventType(
                AfterSalesOutboxEventTypeConstant.NOTE_ADDED
        );

        command.setAggregateType(
                AfterSalesAggregateTypeConstant.AFTER_SALES_CASE
        );

        command.setAggregateId(caseEntity.getId());
        command.setAggregateNo(caseEntity.getCaseNo());

        command.setMqTopic(
                afterSalesMqProperties.getTopic()
        );

        command.setMqTag(
                afterSalesMqProperties.getNoteAddedTag()
        );

        command.setMqKeys(
                "AFTER_SALES_CASE:"
                        + caseEntity.getId()
                        + ":NOTE:"
                        + note.getId()
        );

        Map<String, Object> payload =
                new TreeMap<>();

        payload.put("caseId", caseEntity.getId());
        payload.put("caseNo", caseEntity.getCaseNo());
        payload.put("noteId", note.getId());
        payload.put("noteType", note.getNoteType());
        payload.put("visibility", note.getVisibility());
        payload.put("adminId", note.getAdminId());

        command.setPayload(payload);

        command.setScheduledTime(LocalDateTime.now());

        command.setMaxRetryCount(
                afterSalesMqProperties.getMaxPublishRetryCount()
        );

        command.setOperatorId(note.getAdminId());

        outboxEventCreateService.createOrGetEvent(command);
    }

    // =========================================================
    // 7. 构造时间线命令
    // =========================================================

    private AfterSalesTimelineCreateCommand buildCaseCreatedTimelineCommand(
            AfterSalesCase caseEntity,
            AfterSalesCaseCreateCommand sourceCommand) {

        AfterSalesTimelineCreateCommand command =
                new AfterSalesTimelineCreateCommand();

        command.setCaseId(caseEntity.getId());
        command.setEventType(
                AfterSalesTimelineEventTypeConstant.CASE_CREATED
        );
        command.setEventTitle("售后案件已创建");
        command.setEventContent(
                "售后案件已提交，平台将尽快处理"
        );
        command.setFromStatus(null);
        command.setToStatus(caseEntity.getCaseStatus());
        command.setOperatorType(sourceCommand.getOperatorType());
        command.setOperatorId(sourceCommand.getOperatorId());
        command.setOperatorNameSnapshot(
                sourceCommand.getOperatorNameSnapshot()
        );
        command.setVisibleToUser(
                sourceCommand.getVisibleToUser()
        );
        command.setSnapshot(
                sourceCommand.getSnapshot()
        );

        return command;
    }

    private AfterSalesTimelineCreateCommand buildNoteAddedTimelineCommand(
            AfterSalesCase caseEntity,
            AfterSalesNote note,
            AfterSalesNoteCreateCommand sourceCommand) {

        AfterSalesTimelineCreateCommand command =
                new AfterSalesTimelineCreateCommand();

        command.setCaseId(caseEntity.getId());
        command.setEventType(
                AfterSalesTimelineEventTypeConstant.NOTE_ADDED
        );
        command.setEventTitle("平台新增处理记录");

        if (AfterSalesNoteVisibilityEnum.USER_VISIBLE
                .getCode()
                .equals(note.getVisibility())) {
            command.setEventContent(note.getContent());
        } else {
            command.setEventContent("平台已更新内部处理记录");
        }

        command.setFromStatus(caseEntity.getCaseStatus());
        command.setToStatus(caseEntity.getCaseStatus());
        command.setOperatorType(
                AfterSalesOperatorTypeEnum.ADMIN.getCode()
        );
        command.setOperatorId(note.getAdminId());
        command.setOperatorNameSnapshot(
                "管理员" + note.getAdminId()
        );
        command.setVisibleToUser(
                AfterSalesNoteVisibilityEnum.USER_VISIBLE
                        .getCode()
                        .equals(note.getVisibility())
        );
        command.setSnapshot(sourceCommand.getSnapshot());

        return command;
    }

    // =========================================================
    // 8. VO 转换
    // =========================================================

    private AfterSalesCaseCreateResultVO buildCreateResult(
            AfterSalesCase entity,
            boolean created,
            boolean existed,
            String message) {

        return AfterSalesCaseCreateResultVO.builder()
                .caseId(entity.getId())
                .caseNo(entity.getCaseNo())
                .caseType(entity.getCaseType())
                .caseTypeText(
                        AfterSalesCaseTypeEnum.getDesc(
                                entity.getCaseType()
                        )
                )
                .sourceType(entity.getSourceType())
                .sourceId(entity.getSourceId())
                .sourceNo(entity.getSourceNo())
                .orderId(entity.getOrderId())
                .orderNo(entity.getOrderNo())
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
                .created(created)
                .existed(existed)
                .createTime(entity.getCreateTime())
                .message(message)
                .build();
    }

    private AfterSalesCaseDetailVO toCaseDetailVO(
            AfterSalesCase entity,
            List<AfterSalesTimelineVO> timelines,
            List<AfterSalesNoteVO> notes,
            Object sourceDetail) {

        return AfterSalesCaseDetailVO.builder()
                .id(entity.getId())
                .schoolId(entity.getSchoolId())
                .campusId(entity.getCampusId())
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
                                : "管理员" + entity.getAssigneeAdminId()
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
                .timelines(timelines)
                .notes(notes)
                .sourceDetail(sourceDetail)
                .build();
    }

    private AfterSalesTimelineVO toTimelineVO(
            AfterSalesTimeline timeline) {

        return AfterSalesTimelineVO.builder()
                .id(timeline.getId())
                .caseId(timeline.getCaseId())
                .caseNo(timeline.getCaseNo())
                .eventType(timeline.getEventType())
                .eventTitle(timeline.getEventTitle())
                .eventContent(timeline.getEventContent())
                .fromStatus(timeline.getFromStatus())
                .fromStatusText(
                        AfterSalesCaseStatusEnum.getDesc(
                                timeline.getFromStatus()
                        )
                )
                .toStatus(timeline.getToStatus())
                .toStatusText(
                        AfterSalesCaseStatusEnum.getDesc(
                                timeline.getToStatus()
                        )
                )
                .operatorType(timeline.getOperatorType())
                .operatorTypeText(
                        AfterSalesOperatorTypeEnum.getDesc(
                                timeline.getOperatorType()
                        )
                )
                .operatorId(timeline.getOperatorId())
                .operatorNameSnapshot(
                        timeline.getOperatorNameSnapshot()
                )
                .visibleToUser(timeline.getVisibleToUser())
                .userVisible(
                        Integer.valueOf(1)
                                .equals(timeline.getVisibleToUser())
                )
                .snapshotJson(timeline.getSnapshotJson())
                .createTime(timeline.getCreateTime())
                .build();
    }

    private AfterSalesNoteVO toNoteVO(
            AfterSalesNote note) {

        return AfterSalesNoteVO.builder()
                .id(note.getId())
                .caseId(note.getCaseId())
                .caseNo(note.getCaseNo())
                .adminId(note.getAdminId())
                .adminName(
                        "管理员" + note.getAdminId()
                )
                .noteType(note.getNoteType())
                .noteTypeText(
                        AfterSalesNoteTypeEnum.getDesc(
                                note.getNoteType()
                        )
                )
                .visibility(note.getVisibility())
                .visibilityText(
                        AfterSalesNoteVisibilityEnum.getDesc(
                                note.getVisibility()
                        )
                )
                .content(note.getContent())
                .createTime(note.getCreateTime())
                .build();
    }

    // =========================================================
    // 9. 参数标准化与校验
    // =========================================================

    private void normalizeCaseCreateCommand(
            AfterSalesCaseCreateCommand command) {

        if (command == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件创建命令不能为空"
            );
        }

        command.setSchoolId(
                normalizeSchoolId(command.getSchoolId())
        );

        command.setCampusId(
                normalizeCampusId(command.getCampusId())
        );

        command.setSourceType(
                trimToNull(command.getSourceType())
        );

        command.setSourceNo(
                trimToNull(command.getSourceNo())
        );

        command.setOrderNo(
                trimToNull(command.getOrderNo())
        );

        command.setTitle(
                trimToNull(command.getTitle())
        );

        command.setDescription(
                trimToNull(command.getDescription())
        );

        if (command.getCaseStatus() == null) {
            command.setCaseStatus(
                    AfterSalesCaseStatusEnum.SUBMITTED.getCode()
            );
        }

        if (command.getPriority() == null) {
            command.setPriority(
                    AfterSalesPriorityEnum.NORMAL.getCode()
            );
        }

        if (command.getOperatorType() == null) {
            command.setOperatorType(
                    AfterSalesOperatorTypeEnum.SYSTEM.getCode()
            );
        }

        if (command.getOperatorId() == null) {
            command.setOperatorId(SYSTEM_OPERATOR_ID);
        }

        if (command.getVisibleToUser() == null) {
            command.setVisibleToUser(true);
        }

        command.setOperatorNameSnapshot(
                trimToNull(command.getOperatorNameSnapshot())
        );
    }

    private void validateCaseCreateCommand(
            AfterSalesCaseCreateCommand command) {

        if (!AfterSalesCaseTypeEnum.isValid(
                command.getCaseType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件类型不合法"
            );
        }

        if (!AfterSalesSourceTypeEnum.isValid(
                command.getSourceType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后来源类型不合法"
            );
        }

        if (command.getSourceId() == null
                || command.getSourceId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后来源ID不合法"
            );
        }

        if (command.getApplicantId() == null
                || command.getApplicantId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后申请人ID不合法"
            );
        }

        if (!AfterSalesOperatorTypeEnum.isValid(
                command.getApplicantRole())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后申请人角色不合法"
            );
        }

        if (command.getRespondentRole() != null
                && !AfterSalesOperatorTypeEnum.isValid(
                command.getRespondentRole())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后被处理对象角色不合法"
            );
        }

        if (!StringUtils.hasText(command.getTitle())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件标题不能为空"
            );
        }

        if (command.getTitle().length()
                > MAX_CASE_TITLE_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件标题长度不能超过128位"
            );
        }

        if (StringUtils.hasText(command.getDescription())
                && command.getDescription().length()
                > MAX_CASE_DESC_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件描述长度不能超过1000位"
            );
        }

        if (!AfterSalesCaseStatusEnum.isValid(
                command.getCaseStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件状态不合法"
            );
        }

        if (!AfterSalesPriorityEnum.isValid(
                command.getPriority())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后优先级不合法"
            );
        }

        if (!AfterSalesOperatorTypeEnum.isValid(
                command.getOperatorType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后操作人类型不合法"
            );
        }
    }

    private void normalizeTimelineCommand(
            AfterSalesTimelineCreateCommand command) {

        if (command == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后时间线命令不能为空"
            );
        }

        command.setEventType(
                trimToNull(command.getEventType())
        );

        command.setEventTitle(
                trimToNull(command.getEventTitle())
        );

        command.setEventContent(
                trimToNull(command.getEventContent())
        );

        if (command.getOperatorType() == null) {
            command.setOperatorType(
                    AfterSalesOperatorTypeEnum.SYSTEM.getCode()
            );
        }

        if (command.getOperatorId() == null) {
            command.setOperatorId(SYSTEM_OPERATOR_ID);
        }

        if (command.getVisibleToUser() == null) {
            command.setVisibleToUser(true);
        }

        command.setOperatorNameSnapshot(
                trimToNull(command.getOperatorNameSnapshot())
        );
    }

    private void validateTimelineCommand(
            AfterSalesTimelineCreateCommand command) {

        validateCaseId(command.getCaseId());

        if (!StringUtils.hasText(command.getEventType())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后时间线事件类型不能为空"
            );
        }

        if (!StringUtils.hasText(command.getEventTitle())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后时间线标题不能为空"
            );
        }

        if (command.getEventTitle().length()
                > MAX_EVENT_TITLE_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后时间线标题长度不能超过128位"
            );
        }

        if (StringUtils.hasText(command.getEventContent())
                && command.getEventContent().length()
                > MAX_EVENT_CONTENT_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后时间线内容长度不能超过1000位"
            );
        }

        if (command.getFromStatus() != null
                && !AfterSalesCaseStatusEnum.isValid(
                command.getFromStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后变更前状态不合法"
            );
        }

        if (command.getToStatus() != null
                && !AfterSalesCaseStatusEnum.isValid(
                command.getToStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后变更后状态不合法"
            );
        }

        if (!AfterSalesOperatorTypeEnum.isValid(
                command.getOperatorType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后时间线操作人类型不合法"
            );
        }
    }

    private void normalizeNoteCommand(
            AfterSalesNoteCreateCommand command) {

        if (command == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后备注命令不能为空"
            );
        }

        command.setContent(
                trimToNull(command.getContent())
        );

        if (command.getCreateTimeline() == null) {
            command.setCreateTimeline(true);
        }
    }

    private void validateNoteCommand(
            AfterSalesNoteCreateCommand command) {

        validateCaseId(command.getCaseId());

        if (command.getAdminId() == null
                || command.getAdminId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "备注管理员ID不合法"
            );
        }

        if (!AfterSalesNoteTypeEnum.isValid(
                command.getNoteType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后备注类型不合法"
            );
        }

        if (!AfterSalesNoteVisibilityEnum.isValid(
                command.getVisibility())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后备注可见性不合法"
            );
        }

        if (!StringUtils.hasText(command.getContent())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后备注内容不能为空"
            );
        }

        if (command.getContent().length()
                > MAX_NOTE_CONTENT_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后备注内容长度不能超过1000位"
            );
        }
    }

    private void validateCaseId(Long caseId) {
        if (caseId == null || caseId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "售后案件ID不合法"
            );
        }
    }

    // =========================================================
    // 10. 工具方法
    // =========================================================

    private String serializeSnapshot(Object snapshot) {

        if (snapshot == null) {
            return null;
        }

        if (snapshot instanceof String stringSnapshot) {
            return stringSnapshot;
        }

        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "售后事件快照序列化失败"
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

    private Long normalizeOperatorId(Long operatorId) {
        return operatorId == null || operatorId < 0
                ? SYSTEM_OPERATOR_ID
                : operatorId;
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
}