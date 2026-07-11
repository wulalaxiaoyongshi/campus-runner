package com.campus.runner.modules.realtime.service.impl;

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
import com.campus.runner.modules.log.service.AdminOperationLogService;
import com.campus.runner.modules.realtime.dto.AdminConversationPageQueryDTO;
import com.campus.runner.modules.realtime.dto.ChatMessageCursorQueryDTO;
import com.campus.runner.modules.realtime.dto.RealtimeModerationRequest;
import com.campus.runner.modules.realtime.entity.RealtimeConversation;
import com.campus.runner.modules.realtime.entity.RealtimeConversationParticipant;
import com.campus.runner.modules.realtime.entity.RealtimeMessage;
import com.campus.runner.modules.realtime.entity.RealtimeModerationRecord;
import com.campus.runner.modules.realtime.enums.RealtimeConversationStatusEnum;
import com.campus.runner.modules.realtime.enums.RealtimeConversationTypeEnum;
import com.campus.runner.modules.realtime.enums.RealtimeMessageAuditStatusEnum;
import com.campus.runner.modules.realtime.enums.RealtimeMessageStatusEnum;
import com.campus.runner.modules.realtime.enums.RealtimeMessageTypeEnum;
import com.campus.runner.modules.realtime.enums.RealtimeModerationTypeEnum;
import com.campus.runner.modules.realtime.enums.RealtimeParticipantTypeEnum;
import com.campus.runner.modules.realtime.enums.RealtimeWsEventTypeConstant;
import com.campus.runner.modules.realtime.mapper.RealtimeConversationMapper;
import com.campus.runner.modules.realtime.mapper.RealtimeConversationParticipantMapper;
import com.campus.runner.modules.realtime.mapper.RealtimeMessageMapper;
import com.campus.runner.modules.realtime.mapper.RealtimeModerationRecordMapper;
import com.campus.runner.modules.realtime.service.AdminRealtimeConversationService;
import com.campus.runner.modules.realtime.vo.ChatMessageCursorPageVO;
import com.campus.runner.modules.realtime.vo.ChatMessageVO;
import com.campus.runner.modules.realtime.vo.RealtimeConversationDetailVO;
import com.campus.runner.modules.realtime.vo.RealtimeConversationPageVO;
import com.campus.runner.modules.realtime.vo.RealtimeModerationRecordVO;
import com.campus.runner.modules.realtime.vo.RealtimeOperationResultVO;
import com.campus.runner.modules.realtime.vo.RealtimeParticipantVO;
import com.campus.runner.modules.realtime.websocket.RealtimeSessionManager;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Admin 后台实时会话监管服务实现。
 *
 * 企业级关键点：
 * 1. 后台接口统一使用 StpKit.ADMIN。
 * 2. 超级管理员可以看全部。
 * 3. 普通管理员只能看自己 schoolId + campusId 范围。
 * 4. 处置操作全部使用 requestId 幂等。
 * 5. 会话状态修改使用 version 乐观锁。
 * 6. 消息隐藏/恢复加行锁，防止并发处置。
 * 7. 所有处置写 realtime_moderation_record。
 * 8. 所有处置写 admin_operation_log。
 * 9. 处置成功后通过 WebSocket 推送给会话双方。
 */
@Service
@RequiredArgsConstructor
public class AdminRealtimeConversationServiceImpl
        implements AdminRealtimeConversationService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer ADMIN_STATUS_NORMAL = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final int DEFAULT_PAGE_NO = 1;

    private static final int DEFAULT_PAGE_SIZE = 10;

    private static final int MAX_PAGE_SIZE = 100;

    private static final long DEFAULT_MESSAGE_PAGE_SIZE = 20L;

    private static final long MAX_MESSAGE_PAGE_SIZE = 100L;

    private static final String READ_DIRECTION_BEFORE = "BEFORE";

    private static final String READ_DIRECTION_AFTER = "AFTER";

    private static final String MODULE_NAME = "实时会话监管";

    private static final String IDEMPOTENT_ADMIN_MODERATION_PREFIX =
            "REALTIME:ADMIN:MODERATION:";

    private final RealtimeConversationMapper realtimeConversationMapper;

    private final RealtimeConversationParticipantMapper participantMapper;

    private final RealtimeMessageMapper realtimeMessageMapper;

    private final RealtimeModerationRecordMapper moderationRecordMapper;

    private final SysUserMapper sysUserMapper;

    private final AdminUserMapper adminUserMapper;

    private final IdempotentService idempotentService;

    private final AdminOperationLogService adminOperationLogService;

    private final RealtimeSessionManager realtimeSessionManager;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 后台分页查询实时会话
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<RealtimeConversationPageVO> pageConversations(
            AdminConversationPageQueryDTO queryDTO) {

        AdminUser currentAdmin = getCurrentAdminUser();

        normalizeAdminConversationPageQuery(queryDTO);

        LambdaQueryWrapper<RealtimeConversation> wrapper =
                new LambdaQueryWrapper<>();

        applyAdminDataScope(wrapper, currentAdmin, queryDTO);

        if (StringUtils.hasText(queryDTO.getConversationNo())) {
            wrapper.like(
                    RealtimeConversation::getConversationNo,
                    queryDTO.getConversationNo()
            );
        }

        if (StringUtils.hasText(queryDTO.getConversationType())) {
            wrapper.eq(
                    RealtimeConversation::getConversationType,
                    queryDTO.getConversationType()
            );
        }

        if (StringUtils.hasText(queryDTO.getConversationStatus())) {
            wrapper.eq(
                    RealtimeConversation::getConversationStatus,
                    queryDTO.getConversationStatus()
            );
        }

        if (queryDTO.getOrderId() != null) {
            wrapper.eq(
                    RealtimeConversation::getOrderId,
                    queryDTO.getOrderId()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    RealtimeConversation::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    RealtimeConversation::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getRunnerId() != null) {
            wrapper.eq(
                    RealtimeConversation::getRunnerId,
                    queryDTO.getRunnerId()
            );
        }

        if (StringUtils.hasText(queryDTO.getKeyword())) {
            wrapper.and(w -> w
                    .like(
                            RealtimeConversation::getTitle,
                            queryDTO.getKeyword()
                    )
                    .or()
                    .like(
                            RealtimeConversation::getOrderNo,
                            queryDTO.getKeyword()
                    )
                    .or()
                    .like(
                            RealtimeConversation::getLastMessagePreview,
                            queryDTO.getKeyword()
                    )
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    RealtimeConversation::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    RealtimeConversation::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        if (queryDTO.getLastMessageBeginTime() != null) {
            wrapper.ge(
                    RealtimeConversation::getLastMessageTime,
                    queryDTO.getLastMessageBeginTime()
            );
        }

        if (queryDTO.getLastMessageEndTime() != null) {
            wrapper.le(
                    RealtimeConversation::getLastMessageTime,
                    queryDTO.getLastMessageEndTime()
            );
        }

        wrapper.orderByDesc(
                RealtimeConversation::getLastMessageTime
        );
        wrapper.orderByDesc(
                RealtimeConversation::getCreateTime
        );
        wrapper.orderByDesc(
                RealtimeConversation::getId
        );

        IPage<RealtimeConversation> page =
                realtimeConversationMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<RealtimeConversationPageVO> records =
                page.getRecords()
                        .stream()
                        .map(entity -> toConversationPageVO(entity))
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 2. 后台会话详情
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public RealtimeConversationDetailVO getConversationDetail(
            Long conversationId) {

        AdminUser currentAdmin = getCurrentAdminUser();

        RealtimeConversation conversation =
                getConversationOrThrow(conversationId);

        checkAdminDataScope(
                currentAdmin,
                conversation
        );

        return buildConversationDetail(
                conversation,
                true
        );
    }

    // =========================================================
    // 3. 后台消息分页
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public ChatMessageCursorPageVO pageMessages(
            Long conversationId,
            ChatMessageCursorQueryDTO queryDTO) {

        AdminUser currentAdmin = getCurrentAdminUser();

        RealtimeConversation conversation =
                getConversationOrThrow(conversationId);

        checkAdminDataScope(
                currentAdmin,
                conversation
        );

        normalizeMessageCursorQuery(queryDTO);

        long limit = queryDTO.getPageSize() + 1;

        LambdaQueryWrapper<RealtimeMessage> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RealtimeMessage::getConversationId,
                conversationId
        );

        /*
         * 后台审计要能看到被隐藏的消息，
         * 所以这里不排除 HIDDEN。
         */
        if (queryDTO.getCursorMessageId() != null) {
            if (READ_DIRECTION_AFTER.equals(
                    queryDTO.getDirection())) {

                wrapper.gt(
                        RealtimeMessage::getId,
                        queryDTO.getCursorMessageId()
                );
                wrapper.orderByAsc(
                        RealtimeMessage::getId
                );

            } else {
                wrapper.lt(
                        RealtimeMessage::getId,
                        queryDTO.getCursorMessageId()
                );
                wrapper.orderByDesc(
                        RealtimeMessage::getId
                );
            }
        } else {
            wrapper.orderByDesc(
                    RealtimeMessage::getId
            );
        }

        wrapper.last("LIMIT " + limit);

        List<RealtimeMessage> list =
                realtimeMessageMapper.selectList(wrapper);

        boolean hasMore =
                list.size() > queryDTO.getPageSize();

        if (hasMore) {
            list = new ArrayList<>(
                    list.subList(
                            0,
                            queryDTO.getPageSize().intValue()
                    )
            );
        }

        if (!READ_DIRECTION_AFTER.equals(
                queryDTO.getDirection())) {
            Collections.reverse(list);
        }

        List<ChatMessageVO> records =
                list.stream()
                        .map(this::toChatMessageVOForAdmin)
                        .toList();

        Long nextCursor =
                records.isEmpty()
                        ? null
                        : records.get(0).getId();

        Long prevCursor =
                records.isEmpty()
                        ? null
                        : records.get(records.size() - 1).getId();

        return ChatMessageCursorPageVO.builder()
                .records(records)
                .pageSize(queryDTO.getPageSize())
                .nextCursorMessageId(nextCursor)
                .prevCursorMessageId(prevCursor)
                .hasMore(hasMore)
                .build();
    }

    // =========================================================
    // 4. 后台处置
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RealtimeOperationResultVO moderateConversation(
            Long conversationId,
            RealtimeModerationRequest request) {

        AdminUser currentAdmin = getCurrentAdminUser();

        normalizeModerationRequest(request);

        Map<String, Object> hashParams = new TreeMap<>();

        hashParams.put("operation", "REALTIME_ADMIN_MODERATION");
        hashParams.put("adminId", currentAdmin.getId());
        hashParams.put("conversationId", conversationId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("moderationType", request.getModerationType());
        hashParams.put("messageId", request.getMessageId());
        hashParams.put("reason", request.getReason());

        String idempotentKey =
                IDEMPOTENT_ADMIN_MODERATION_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + conversationId
                        + ":"
                        + request.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .REALTIME_ADMIN_MODERATION
                        .getCode(),
                conversationId,
                String.valueOf(conversationId),
                buildRequestHash(hashParams),
                null,
                currentAdmin.getId(),
                RealtimeOperationResultVO.class,
                () -> doModerateConversation(
                        conversationId,
                        request,
                        currentAdmin,
                        hashParams
                )
        );
    }

    private RealtimeOperationResultVO doModerateConversation(
            Long conversationId,
            RealtimeModerationRequest request,
            AdminUser currentAdmin,
            Map<String, Object> logParam) {

        RealtimeConversation conversation =
                realtimeConversationMapper
                        .selectByIdForUpdate(conversationId);

        if (conversation == null
                || isDeleted(conversation.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_CONVERSATION_NOT_FOUND,
                    "会话不存在"
            );
        }

        checkAdminDataScope(
                currentAdmin,
                conversation
        );

        String moderationType =
                request.getModerationType();

        RealtimeOperationResultVO result;

        if (RealtimeModerationTypeEnum.MUTE
                .getCode()
                .equals(moderationType)) {

            result = muteConversation(
                    conversation,
                    request,
                    currentAdmin
            );

        } else if (RealtimeModerationTypeEnum.UNMUTE
                .getCode()
                .equals(moderationType)) {

            result = unmuteConversation(
                    conversation,
                    request,
                    currentAdmin
            );

        } else if (RealtimeModerationTypeEnum.CLOSE
                .getCode()
                .equals(moderationType)) {

            result = closeConversation(
                    conversation,
                    request,
                    currentAdmin
            );

        } else if (RealtimeModerationTypeEnum.HIDE_MESSAGE
                .getCode()
                .equals(moderationType)) {

            result = hideMessage(
                    conversation,
                    request,
                    currentAdmin
            );

        } else if (RealtimeModerationTypeEnum.RESTORE_MESSAGE
                .getCode()
                .equals(moderationType)) {

            result = restoreMessage(
                    conversation,
                    request,
                    currentAdmin
            );

        } else if (RealtimeModerationTypeEnum.WARN
                .getCode()
                .equals(moderationType)) {

            result = warnConversation(
                    conversation,
                    request,
                    currentAdmin
            );

        } else {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MODERATION_NOT_ALLOWED,
                    "不支持的实时会话处置类型"
            );
        }

        recordAdminOperationLog(
                currentAdmin,
                moderationType,
                conversation.getId(),
                conversation.getConversationNo(),
                logParam,
                result
        );

        pushModerationAfterCommit(
                conversation,
                result
        );

        return result;
    }

    private RealtimeOperationResultVO muteConversation(
            RealtimeConversation conversation,
            RealtimeModerationRequest request,
            AdminUser adminUser) {

        if (!RealtimeConversationStatusEnum.ACTIVE
                .getCode()
                .equals(conversation.getConversationStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MODERATION_NOT_ALLOWED,
                    "只有正常会话可以禁言"
            );
        }

        String beforeStatus =
                conversation.getConversationStatus();

        String afterStatus =
                RealtimeConversationStatusEnum.MUTED.getCode();

        updateConversationStatus(
                conversation,
                afterStatus,
                request.getReason(),
                adminUser
        );

        createModerationRecord(
                conversation,
                null,
                request,
                beforeStatus,
                afterStatus,
                adminUser
        );

        return buildOperationResult(
                conversation,
                null,
                beforeStatus,
                afterStatus,
                "会话已禁言"
        );
    }

    private RealtimeOperationResultVO unmuteConversation(
            RealtimeConversation conversation,
            RealtimeModerationRequest request,
            AdminUser adminUser) {

        if (!RealtimeConversationStatusEnum.MUTED
                .getCode()
                .equals(conversation.getConversationStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MODERATION_NOT_ALLOWED,
                    "只有已禁言会话可以解除禁言"
            );
        }

        String beforeStatus =
                conversation.getConversationStatus();

        String afterStatus =
                RealtimeConversationStatusEnum.ACTIVE.getCode();

        updateConversationStatus(
                conversation,
                afterStatus,
                null,
                adminUser
        );

        createModerationRecord(
                conversation,
                null,
                request,
                beforeStatus,
                afterStatus,
                adminUser
        );

        return buildOperationResult(
                conversation,
                null,
                beforeStatus,
                afterStatus,
                "会话已解除禁言"
        );
    }

    private RealtimeOperationResultVO closeConversation(
            RealtimeConversation conversation,
            RealtimeModerationRequest request,
            AdminUser adminUser) {

        if (RealtimeConversationStatusEnum.isClosed(
                conversation.getConversationStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MODERATION_NOT_ALLOWED,
                    "会话已经关闭"
            );
        }

        String beforeStatus =
                conversation.getConversationStatus();

        String afterStatus =
                RealtimeConversationStatusEnum.CLOSED.getCode();

        updateConversationStatus(
                conversation,
                afterStatus,
                request.getReason(),
                adminUser
        );

        createModerationRecord(
                conversation,
                null,
                request,
                beforeStatus,
                afterStatus,
                adminUser
        );

        return buildOperationResult(
                conversation,
                null,
                beforeStatus,
                afterStatus,
                "会话已关闭"
        );
    }

    private RealtimeOperationResultVO hideMessage(
            RealtimeConversation conversation,
            RealtimeModerationRequest request,
            AdminUser adminUser) {

        RealtimeMessage message =
                getModerationMessageForUpdate(
                        conversation,
                        request.getMessageId()
                );

        if (RealtimeMessageAuditStatusEnum.HIDDEN
                .getCode()
                .equals(message.getAuditStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MODERATION_NOT_ALLOWED,
                    "消息已经隐藏"
            );
        }

        String beforeStatus =
                message.getAuditStatus();

        String afterStatus =
                RealtimeMessageAuditStatusEnum.HIDDEN.getCode();

        message.setAuditStatus(afterStatus);
        message.setUpdateUser(adminUser.getId());

        realtimeMessageMapper.updateById(message);

        createModerationRecord(
                conversation,
                message,
                request,
                beforeStatus,
                afterStatus,
                adminUser
        );

        return buildOperationResult(
                conversation,
                message,
                beforeStatus,
                afterStatus,
                "消息已隐藏"
        );
    }

    private RealtimeOperationResultVO restoreMessage(
            RealtimeConversation conversation,
            RealtimeModerationRequest request,
            AdminUser adminUser) {

        RealtimeMessage message =
                getModerationMessageForUpdate(
                        conversation,
                        request.getMessageId()
                );

        if (!RealtimeMessageAuditStatusEnum.HIDDEN
                .getCode()
                .equals(message.getAuditStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MODERATION_NOT_ALLOWED,
                    "只有隐藏消息可以恢复"
            );
        }

        String beforeStatus =
                message.getAuditStatus();

        String afterStatus =
                RealtimeMessageAuditStatusEnum.PASS.getCode();

        message.setAuditStatus(afterStatus);
        message.setUpdateUser(adminUser.getId());

        realtimeMessageMapper.updateById(message);

        createModerationRecord(
                conversation,
                message,
                request,
                beforeStatus,
                afterStatus,
                adminUser
        );

        return buildOperationResult(
                conversation,
                message,
                beforeStatus,
                afterStatus,
                "消息已恢复"
        );
    }

    private RealtimeOperationResultVO warnConversation(
            RealtimeConversation conversation,
            RealtimeModerationRequest request,
            AdminUser adminUser) {

        createModerationRecord(
                conversation,
                null,
                request,
                conversation.getConversationStatus(),
                conversation.getConversationStatus(),
                adminUser
        );

        return buildOperationResult(
                conversation,
                null,
                conversation.getConversationStatus(),
                conversation.getConversationStatus(),
                "已记录警告"
        );
    }

    private void updateConversationStatus(
            RealtimeConversation conversation,
            String afterStatus,
            String reason,
            AdminUser adminUser) {

        LambdaUpdateWrapper<RealtimeConversation> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RealtimeConversation::getId,
                conversation.getId()
        );
        wrapper.eq(
                RealtimeConversation::getVersion,
                safeVersion(conversation.getVersion())
        );
        wrapper.eq(
                RealtimeConversation::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RealtimeConversation::getConversationStatus,
                afterStatus
        );

        if (RealtimeConversationStatusEnum.MUTED
                .getCode()
                .equals(afterStatus)) {

            wrapper.set(
                    RealtimeConversation::getMuteReason,
                    reason
            );
            wrapper.set(
                    RealtimeConversation::getMutedBy,
                    adminUser.getId()
            );
            wrapper.set(
                    RealtimeConversation::getMutedTime,
                    LocalDateTime.now()
            );

        } else if (RealtimeConversationStatusEnum.ACTIVE
                .getCode()
                .equals(afterStatus)) {

            wrapper.set(
                    RealtimeConversation::getMuteReason,
                    null
            );
            wrapper.set(
                    RealtimeConversation::getMutedBy,
                    null
            );
            wrapper.set(
                    RealtimeConversation::getMutedTime,
                    null
            );
        }

        wrapper.set(
                RealtimeConversation::getUpdateUser,
                adminUser.getId()
        );

        wrapper.setSql("version = version + 1");

        int rows =
                realtimeConversationMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MODERATION_NOT_ALLOWED,
                    "会话状态已变化，请刷新后重试"
            );
        }
    }

    private RealtimeMessage getModerationMessageForUpdate(
            RealtimeConversation conversation,
            Long messageId) {

        if (messageId == null || messageId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "messageId不能为空"
            );
        }

        RealtimeMessage message =
                realtimeMessageMapper.selectByIdForUpdate(messageId);

        if (message == null
                || isDeleted(message.getDeleted())
                || !conversation.getId()
                .equals(message.getConversationId())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MESSAGE_NOT_FOUND,
                    "消息不存在"
            );
        }

        return message;
    }

    private void createModerationRecord(
            RealtimeConversation conversation,
            RealtimeMessage message,
            RealtimeModerationRequest request,
            String beforeStatus,
            String afterStatus,
            AdminUser adminUser) {

        RealtimeModerationRecord record =
                new RealtimeModerationRecord();

        record.setSchoolId(conversation.getSchoolId());
        record.setCampusId(conversation.getCampusId());
        record.setConversationId(conversation.getId());
        record.setConversationNo(conversation.getConversationNo());

        if (message != null) {
            record.setMessageId(message.getId());
            record.setMessageNo(message.getMessageNo());
        }

        record.setModerationType(request.getModerationType());
        record.setBeforeStatus(beforeStatus);
        record.setAfterStatus(afterStatus);
        record.setReason(request.getReason());
        record.setAdminId(adminUser.getId());
        record.setAdminNameSnapshot(adminDisplayName(adminUser));

        Map<String, Object> snapshot =
                new TreeMap<>();

        snapshot.put("adminId", adminUser.getId());
        snapshot.put("adminName", adminDisplayName(adminUser));
        snapshot.put("conversationId", conversation.getId());
        snapshot.put("conversationNo", conversation.getConversationNo());
        snapshot.put("messageId", message == null ? null : message.getId());
        snapshot.put("messageNo", message == null ? null : message.getMessageNo());
        snapshot.put("moderationType", request.getModerationType());
        snapshot.put("reason", request.getReason());
        snapshot.put("beforeStatus", beforeStatus);
        snapshot.put("afterStatus", afterStatus);

        record.setSnapshotJson(toJsonSilently(snapshot));
        record.setCreateUser(adminUser.getId());
        record.setUpdateUser(adminUser.getId());

        moderationRecordMapper.insert(record);
    }

    // =========================================================
    // 构建详情和 VO
    // =========================================================

    private RealtimeConversationDetailVO buildConversationDetail(
            RealtimeConversation conversation,
            boolean includeModerationRecords) {

        List<RealtimeParticipantVO> participants =
                participantMapper.selectList(
                                new LambdaQueryWrapper
                                        <RealtimeConversationParticipant>()
                                        .eq(
                                                RealtimeConversationParticipant::getConversationId,
                                                conversation.getId()
                                        )
                                        .orderByAsc(
                                                RealtimeConversationParticipant::getId
                                        )
                        )
                        .stream()
                        .map(this::toParticipantVO)
                        .toList();

        List<ChatMessageVO> recentMessages =
                queryRecentMessages(conversation.getId());

        List<RealtimeModerationRecordVO> moderationRecords =
                includeModerationRecords
                        ? queryModerationRecords(conversation.getId())
                        : List.of();

        SysUser user =
                sysUserMapper.selectById(
                        conversation.getUserId()
                );

        SysUser runner =
                conversation.getRunnerId() == null
                        ? null
                        : sysUserMapper.selectById(
                        conversation.getRunnerId()
                );

        AdminUser mutedAdmin =
                conversation.getMutedBy() == null
                        ? null
                        : adminUserMapper.selectById(
                        conversation.getMutedBy()
                );

        return RealtimeConversationDetailVO.builder()
                .id(conversation.getId())
                .conversationNo(conversation.getConversationNo())
                .conversationType(conversation.getConversationType())
                .conversationTypeText(
                        RealtimeConversationTypeEnum.getDesc(
                                conversation.getConversationType()
                        )
                )
                .orderId(conversation.getOrderId())
                .orderNo(conversation.getOrderNo())
                .title(conversation.getTitle())
                .userId(conversation.getUserId())
                .userName(displayName(user))
                .userAvatarUrl(user == null ? null : user.getAvatarUrl())
                .runnerId(conversation.getRunnerId())
                .runnerName(displayName(runner))
                .runnerAvatarUrl(runner == null ? null : runner.getAvatarUrl())
                .conversationStatus(conversation.getConversationStatus())
                .conversationStatusText(
                        RealtimeConversationStatusEnum.getDesc(
                                conversation.getConversationStatus()
                        )
                )
                .muteReason(conversation.getMuteReason())
                .mutedBy(conversation.getMutedBy())
                .mutedByName(
                        mutedAdmin == null
                                ? null
                                : adminDisplayName(mutedAdmin)
                )
                .mutedTime(conversation.getMutedTime())
                .lastMessageId(conversation.getLastMessageId())
                .lastMessageNo(conversation.getLastMessageNo())
                .lastMessageType(conversation.getLastMessageType())
                .lastMessagePreview(conversation.getLastMessagePreview())
                .lastMessageTime(conversation.getLastMessageTime())
                .userUnreadCount(conversation.getUserUnreadCount())
                .runnerUnreadCount(conversation.getRunnerUnreadCount())
                .version(conversation.getVersion())
                .createTime(conversation.getCreateTime())
                .updateTime(conversation.getUpdateTime())
                .participants(participants)
                .recentMessages(recentMessages)
                .moderationRecords(moderationRecords)
                .build();
    }

    private RealtimeConversationPageVO toConversationPageVO(
            RealtimeConversation entity) {

        SysUser user =
                sysUserMapper.selectById(entity.getUserId());

        SysUser runner =
                entity.getRunnerId() == null
                        ? null
                        : sysUserMapper.selectById(entity.getRunnerId());

        return RealtimeConversationPageVO.builder()
                .id(entity.getId())
                .conversationNo(entity.getConversationNo())
                .conversationType(entity.getConversationType())
                .conversationTypeText(
                        RealtimeConversationTypeEnum.getDesc(
                                entity.getConversationType()
                        )
                )
                .orderId(entity.getOrderId())
                .orderNo(entity.getOrderNo())
                .title(entity.getTitle())
                .userId(entity.getUserId())
                .userName(displayName(user))
                .userAvatarUrl(user == null ? null : user.getAvatarUrl())
                .runnerId(entity.getRunnerId())
                .runnerName(displayName(runner))
                .runnerAvatarUrl(runner == null ? null : runner.getAvatarUrl())
                .conversationStatus(entity.getConversationStatus())
                .conversationStatusText(
                        RealtimeConversationStatusEnum.getDesc(
                                entity.getConversationStatus()
                        )
                )
                .lastMessageType(entity.getLastMessageType())
                .lastMessageTypeText(
                        RealtimeMessageTypeEnum.getDesc(
                                entity.getLastMessageType()
                        )
                )
                .lastMessagePreview(entity.getLastMessagePreview())
                .lastMessageTime(entity.getLastMessageTime())
                .userUnreadCount(entity.getUserUnreadCount())
                .runnerUnreadCount(entity.getRunnerUnreadCount())
                .unreadCount(null)
                .version(entity.getVersion())
                .createTime(entity.getCreateTime())
                .updateTime(entity.getUpdateTime())
                .build();
    }

    private RealtimeParticipantVO toParticipantVO(
            RealtimeConversationParticipant entity) {

        return RealtimeParticipantVO.builder()
                .id(entity.getId())
                .conversationId(entity.getConversationId())
                .conversationNo(entity.getConversationNo())
                .participantType(entity.getParticipantType())
                .participantTypeText(
                        RealtimeParticipantTypeEnum.getDesc(
                                entity.getParticipantType()
                        )
                )
                .participantId(entity.getParticipantId())
                .participantNameSnapshot(entity.getParticipantNameSnapshot())
                .avatarUrlSnapshot(entity.getAvatarUrlSnapshot())
                .lastReadMessageId(entity.getLastReadMessageId())
                .lastReadMessageNo(entity.getLastReadMessageNo())
                .lastReadTime(entity.getLastReadTime())
                .unreadCount(entity.getUnreadCount())
                .participantStatus(entity.getParticipantStatus())
                .participantStatusText(entity.getParticipantStatus())
                .build();
    }

    private ChatMessageVO toChatMessageVOForAdmin(
            RealtimeMessage message) {

        return ChatMessageVO.builder()
                .id(message.getId())
                .messageNo(message.getMessageNo())
                .conversationId(message.getConversationId())
                .conversationNo(message.getConversationNo())
                .orderId(message.getOrderId())
                .orderNo(message.getOrderNo())
                .senderType(message.getSenderType())
                .senderTypeText(
                        RealtimeParticipantTypeEnum.getDesc(
                                message.getSenderType()
                        )
                )
                .senderId(message.getSenderId())
                .senderNameSnapshot(message.getSenderNameSnapshot())
                .senderAvatarSnapshot(message.getSenderAvatarSnapshot())
                .receiverType(message.getReceiverType())
                .receiverId(message.getReceiverId())
                .messageType(message.getMessageType())
                .messageTypeText(
                        RealtimeMessageTypeEnum.getDesc(
                                message.getMessageType()
                        )
                )
                .content(message.getContent())
                .fileId(message.getFileId())
                .fileUrl(message.getFileUrl())
                .fileName(message.getFileName())
                .longitude(message.getLongitude())
                .latitude(message.getLatitude())
                .accuracy(message.getAccuracy())
                .locationName(message.getLocationName())
                .clientMessageId(message.getClientMessageId())
                .messageStatus(message.getMessageStatus())
                .messageStatusText(
                        RealtimeMessageStatusEnum.getDesc(
                                message.getMessageStatus()
                        )
                )
                .auditStatus(message.getAuditStatus())
                .auditStatusText(
                        RealtimeMessageAuditStatusEnum.getDesc(
                                message.getAuditStatus()
                        )
                )
                .recalledTime(message.getRecalledTime())
                .recallReason(message.getRecallReason())
                .extraJson(message.getExtraJson())
                .mine(false)
                .createTime(message.getCreateTime())
                .build();
    }

    private RealtimeModerationRecordVO toModerationRecordVO(
            RealtimeModerationRecord record) {

        return RealtimeModerationRecordVO.builder()
                .id(record.getId())
                .conversationId(record.getConversationId())
                .conversationNo(record.getConversationNo())
                .messageId(record.getMessageId())
                .messageNo(record.getMessageNo())
                .moderationType(record.getModerationType())
                .moderationTypeText(
                        RealtimeModerationTypeEnum.getDesc(
                                record.getModerationType()
                        )
                )
                .beforeStatus(record.getBeforeStatus())
                .afterStatus(record.getAfterStatus())
                .reason(record.getReason())
                .adminId(record.getAdminId())
                .adminNameSnapshot(record.getAdminNameSnapshot())
                .snapshotJson(record.getSnapshotJson())
                .createTime(record.getCreateTime())
                .build();
    }

    private List<ChatMessageVO> queryRecentMessages(
            Long conversationId) {

        LambdaQueryWrapper<RealtimeMessage> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RealtimeMessage::getConversationId,
                conversationId
        );
        wrapper.orderByDesc(
                RealtimeMessage::getId
        );
        wrapper.last("LIMIT 20");

        List<RealtimeMessage> list =
                realtimeMessageMapper.selectList(wrapper);

        Collections.reverse(list);

        return list.stream()
                .map(this::toChatMessageVOForAdmin)
                .toList();
    }

    private List<RealtimeModerationRecordVO> queryModerationRecords(
            Long conversationId) {

        LambdaQueryWrapper<RealtimeModerationRecord> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RealtimeModerationRecord::getConversationId,
                conversationId
        );
        wrapper.orderByDesc(
                RealtimeModerationRecord::getId
        );
        wrapper.last("LIMIT 50");

        return moderationRecordMapper.selectList(wrapper)
                .stream()
                .map(this::toModerationRecordVO)
                .toList();
    }

    private RealtimeOperationResultVO buildOperationResult(
            RealtimeConversation conversation,
            RealtimeMessage message,
            String beforeStatus,
            String afterStatus,
            String resultMessage) {

        return RealtimeOperationResultVO.builder()
                .conversationId(conversation.getId())
                .conversationNo(conversation.getConversationNo())
                .messageId(message == null ? null : message.getId())
                .messageNo(message == null ? null : message.getMessageNo())
                .beforeStatus(beforeStatus)
                .afterStatus(afterStatus)
                .operationTime(LocalDateTime.now())
                .message(resultMessage)
                .build();
    }

    // =========================================================
    // 推送、日志
    // =========================================================

    private void pushModerationAfterCommit(
            RealtimeConversation conversation,
            RealtimeOperationResultVO result) {

        runAfterCommit(() -> {
            realtimeSessionManager.sendToUser(
                    RealtimeParticipantTypeEnum.USER.getCode(),
                    conversation.getUserId(),
                    RealtimeWsEventTypeConstant.CHAT_MESSAGE_STATUS,
                    result
            );

            if (conversation.getRunnerId() != null) {
                realtimeSessionManager.sendToUser(
                        RealtimeParticipantTypeEnum.USER.getCode(),
                        conversation.getRunnerId(),
                        RealtimeWsEventTypeConstant.CHAT_MESSAGE_STATUS,
                        result
                );
            }
        });
    }

    private void runAfterCommit(Runnable runnable) {

        if (!TransactionSynchronizationManager
                .isActualTransactionActive()) {
            runnable.run();
            return;
        }

        TransactionSynchronizationManager
                .registerSynchronization(
                        new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                runnable.run();
                            }
                        }
                );
    }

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

    // =========================================================
    // 管理员和数据权限
    // =========================================================

    private AdminUser getCurrentAdminUser() {

        Object loginId;

        try {
            loginId = StpKit.ADMIN.getLoginId();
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
            adminId = Long.valueOf(loginId.toString());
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
            LambdaQueryWrapper<RealtimeConversation> wrapper,
            AdminUser adminUser,
            AdminConversationPageQueryDTO queryDTO) {

        if (isSuperAdmin(adminUser)) {
            if (queryDTO.getSchoolId() != null) {
                wrapper.eq(
                        RealtimeConversation::getSchoolId,
                        queryDTO.getSchoolId()
                );
            }

            if (queryDTO.getCampusId() != null) {
                wrapper.eq(
                        RealtimeConversation::getCampusId,
                        queryDTO.getCampusId()
                );
            }

            return;
        }

        wrapper.eq(
                RealtimeConversation::getSchoolId,
                adminUser.getSchoolId()
        );
        wrapper.eq(
                RealtimeConversation::getCampusId,
                adminUser.getCampusId()
        );
    }

    private void checkAdminDataScope(
            AdminUser adminUser,
            RealtimeConversation conversation) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        boolean sameSchool =
                Objects.equals(
                        adminUser.getSchoolId(),
                        conversation.getSchoolId()
                );

        boolean sameCampus =
                Objects.equals(
                        adminUser.getCampusId(),
                        conversation.getCampusId()
                );

        if (!sameSchool || !sameCampus) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权访问该校区实时会话"
            );
        }
    }

    private boolean isSuperAdmin(AdminUser adminUser) {
        return adminUser != null
                && SUPER_ADMIN_FLAG.equals(
                adminUser.getSuperAdminFlag()
        );
    }

    // =========================================================
    // 查询与参数
    // =========================================================

    private RealtimeConversation getConversationOrThrow(
            Long conversationId) {

        if (conversationId == null || conversationId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "会话ID不合法"
            );
        }

        RealtimeConversation conversation =
                realtimeConversationMapper.selectById(conversationId);

        if (conversation == null
                || isDeleted(conversation.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_CONVERSATION_NOT_FOUND,
                    "会话不存在"
            );
        }

        return conversation;
    }

    private void normalizeAdminConversationPageQuery(
            AdminConversationPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "实时会话分页参数不能为空"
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

        queryDTO.setConversationNo(trimToNull(queryDTO.getConversationNo()));
        queryDTO.setConversationType(trimToNull(queryDTO.getConversationType()));
        queryDTO.setConversationStatus(trimToNull(queryDTO.getConversationStatus()));
        queryDTO.setOrderNo(trimToNull(queryDTO.getOrderNo()));
        queryDTO.setKeyword(trimToNull(queryDTO.getKeyword()));
    }

    private void normalizeMessageCursorQuery(
            ChatMessageCursorQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "消息分页参数不能为空"
            );
        }

        if (!READ_DIRECTION_AFTER.equals(queryDTO.getDirection())) {
            queryDTO.setDirection(READ_DIRECTION_BEFORE);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(DEFAULT_MESSAGE_PAGE_SIZE);
        }

        if (queryDTO.getPageSize() > MAX_MESSAGE_PAGE_SIZE) {
            queryDTO.setPageSize(MAX_MESSAGE_PAGE_SIZE);
        }
    }

    private void normalizeModerationRequest(
            RealtimeModerationRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "实时会话处置请求不能为空"
            );
        }

        request.setRequestId(trimToNull(request.getRequestId()));
        request.setModerationType(trimToNull(request.getModerationType()));
        request.setReason(trimToNull(request.getReason()));

        validateRequestId(request.getRequestId());

        if (!RealtimeModerationTypeEnum.isValid(
                request.getModerationType())) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MODERATION_NOT_ALLOWED,
                    "处置类型不合法"
            );
        }

        if (!StringUtils.hasText(request.getReason())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "处置原因不能为空"
            );
        }

        if (request.getReason().length() > 500) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "处置原因长度不能超过500位"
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
    // 工具
    // =========================================================

    private String displayName(SysUser user) {

        if (user == null) {
            return null;
        }

        if (StringUtils.hasText(user.getNickname())) {
            return user.getNickname();
        }

        if (StringUtils.hasText(user.getRealName())) {
            return user.getRealName();
        }

        return "用户" + user.getId();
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

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }
}