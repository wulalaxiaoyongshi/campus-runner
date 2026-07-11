package com.campus.runner.modules.realtime.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.realtime.config.RealtimeProperties;
import com.campus.runner.modules.realtime.dto.*;
import com.campus.runner.modules.realtime.entity.RealtimeConversation;
import com.campus.runner.modules.realtime.entity.RealtimeConversationParticipant;
import com.campus.runner.modules.realtime.entity.RealtimeMessage;
import com.campus.runner.modules.realtime.entity.RealtimeMessageReadState;
import com.campus.runner.modules.realtime.enums.*;
import com.campus.runner.modules.realtime.mapper.RealtimeConversationMapper;
import com.campus.runner.modules.realtime.mapper.RealtimeConversationParticipantMapper;
import com.campus.runner.modules.realtime.mapper.RealtimeMessageMapper;
import com.campus.runner.modules.realtime.mapper.RealtimeMessageReadStateMapper;
import com.campus.runner.modules.realtime.service.AppRealtimeConversationService;
import com.campus.runner.modules.realtime.support.RealtimeNoGenerator;
import com.campus.runner.modules.realtime.vo.*;
import com.campus.runner.modules.realtime.websocket.RealtimeSessionManager;
import com.campus.runner.modules.runner.mapper.RunnerProfileMapper;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;

/**
 * App 端实时会话服务实现。
 *
 * 企业级关键点：
 * 1. 会话必须绑定订单。
 * 2. 只有订单发布用户和接单跑腿员能进入会话。
 * 3. 消息先落库，再推送 WebSocket。
 * 4. 发送、撤回、已读都走 requestId 幂等。
 * 5. 聊天记录用游标分页，不用普通 pageNo。
 * 6. 会话未读数、参与人已读状态分开维护。
 */
@Service
@RequiredArgsConstructor
public class AppRealtimeConversationServiceImpl
        implements AppRealtimeConversationService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer FILE_STATUS_NORMAL = 1;

    private static final int DEFAULT_PAGE_NO = 1;

    private static final int DEFAULT_PAGE_SIZE = 10;

    private static final int MAX_PAGE_SIZE = 100;

    private static final long DEFAULT_MESSAGE_PAGE_SIZE = 20L;

    private static final String READ_DIRECTION_BEFORE = "BEFORE";

    private static final String READ_DIRECTION_AFTER = "AFTER";

    private static final String IDEMPOTENT_CREATE_CONVERSATION_PREFIX =
            "REALTIME:CONVERSATION:ORDER:";

    private static final String IDEMPOTENT_SEND_MESSAGE_PREFIX =
            "REALTIME:MESSAGE:SEND:";

    private static final String IDEMPOTENT_RECALL_MESSAGE_PREFIX =
            "REALTIME:MESSAGE:RECALL:";

    private static final String IDEMPOTENT_READ_PREFIX =
            "REALTIME:CONVERSATION:READ:";

    private final RealtimeConversationMapper realtimeConversationMapper;

    private final RealtimeConversationParticipantMapper participantMapper;

    private final RealtimeMessageMapper realtimeMessageMapper;

    private final RealtimeMessageReadStateMapper readStateMapper;

    private final CampusOrderMapper campusOrderMapper;

    private final SysUserMapper sysUserMapper;

    private final RunnerProfileMapper runnerProfileMapper;

    private final FileResourceMapper fileResourceMapper;

    private final RealtimeNoGenerator realtimeNoGenerator;

    private final RealtimeProperties realtimeProperties;

    private final IdempotentService idempotentService;

    private final RealtimeSessionManager realtimeSessionManager;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 创建或获取订单会话
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RealtimeConversationDetailVO createOrGetOrderConversation(
            Long orderId,
            CreateOrderConversationRequest request) {

        Long currentUserId =
                getCurrentAppUserId();

        if (request == null) {
            request = new CreateOrderConversationRequest();
        }
        String requestId =
                StringUtils.hasText(request.getRequestId())
                        ? request.getRequestId().trim()
                        : "ORDER_CONVERSATION_" + orderId;
        request.setRequestId(requestId);

        validateRequestId(requestId);

        Map<String, Object> hashParams =
                new TreeMap<>();
        hashParams.put("operation", "CREATE_OR_GET_ORDER_CONVERSATION");
        hashParams.put("currentUserId", currentUserId);
        hashParams.put("orderId", orderId);
        hashParams.put("requestId", requestId);
        String idempotentKey =
                IDEMPOTENT_CREATE_CONVERSATION_PREFIX
                        + currentUserId
                        + ":"
                        + orderId
                        + ":"
                        + requestId;

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .REALTIME_MESSAGE_SEND
                        .getCode(),
                orderId,
                String.valueOf(orderId),
                buildRequestHash(hashParams),
                null,
                currentUserId,
                RealtimeConversationDetailVO.class,
                () -> doCreateOrGetOrderConversation(
                        currentUserId,
                        orderId
                )
        );
    }

    private RealtimeConversationDetailVO doCreateOrGetOrderConversation(
            Long currentUserId,
            Long orderId) {

        CampusOrder order = getOrderOrThrow(orderId);
        checkOrderConversationVisible(order, currentUserId);
        checkOrderCanCreateConversation(order);

        RealtimeConversation existing =
                realtimeConversationMapper.selectByOrderForUpdate(
                        RealtimeConversationTypeEnum.ORDER.getCode(),
                        order.getId()
                );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {

            return buildConversationDetail(
                    existing,
                    currentUserId,
                    true
            );
        }

        try {
            RealtimeConversation conversation =
                    new RealtimeConversation();

            conversation.setSchoolId(order.getSchoolId());
            conversation.setCampusId(order.getCampusId());
            conversation.setConversationNo(
                    realtimeNoGenerator.conversationNo()
            );
            conversation.setConversationType(
                    RealtimeConversationTypeEnum.ORDER.getCode()
            );
            conversation.setOrderId(order.getId());
            conversation.setOrderNo(order.getOrderNo());
            conversation.setTitle(
                    "订单会话：" + order.getOrderNo()
            );
            conversation.setUserId(order.getUserId());
            conversation.setRunnerId(order.getRunnerId());
            conversation.setConversationStatus(
                    RealtimeConversationStatusEnum.ACTIVE.getCode()
            );
            conversation.setUserUnreadCount(0);
            conversation.setRunnerUnreadCount(0);
            conversation.setVersion(0);
            conversation.setCreateUser(currentUserId);
            conversation.setUpdateUser(currentUserId);

            realtimeConversationMapper.insert(conversation);

            insertParticipantIfNecessary(
                    conversation,
                    RealtimeParticipantTypeEnum.USER.getCode(),
                    order.getUserId(),
                    currentUserId
            );

            if (order.getRunnerId() != null) {
                insertParticipantIfNecessary(
                        conversation,
                        RealtimeParticipantTypeEnum.RUNNER.getCode(),
                        order.getRunnerId(),
                        currentUserId
                );
            }

            insertReadStateIfNecessary(
                    conversation,
                    RealtimeParticipantTypeEnum.USER.getCode(),
                    order.getUserId(),
                    currentUserId
            );

            if (order.getRunnerId() != null) {
                insertReadStateIfNecessary(
                        conversation,
                        RealtimeParticipantTypeEnum.RUNNER.getCode(),
                        order.getRunnerId(),
                        currentUserId
                );
            }

            return buildConversationDetail(
                    conversation,
                    currentUserId,
                    true
            );

        } catch (DuplicateKeyException exception) {

            RealtimeConversation duplicated =
                    realtimeConversationMapper.selectByOrder(
                            RealtimeConversationTypeEnum.ORDER.getCode(),
                            order.getId()
                    );

            if (duplicated == null) {
                throw exception;
            }

            return buildConversationDetail(
                    duplicated,
                    currentUserId,
                    true
            );
        }
    }

    // =========================================================
    // 2. 会话列表
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<RealtimeConversationPageVO> pageMyConversations(
            ConversationPageQueryDTO queryDTO) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeConversationPageQuery(queryDTO);

        LambdaQueryWrapper<RealtimeConversation> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.and(w -> w.eq(RealtimeConversation::getUserId, currentUserId)
                .or()
                .eq(RealtimeConversation::getRunnerId, currentUserId)
        );

        if (StringUtils.hasText(
                queryDTO.getConversationStatus())) {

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
                        .map(entity -> toConversationPageVO(
                                entity,
                                currentUserId
                        ))
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 3. 会话详情
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public RealtimeConversationDetailVO getMyConversationDetail(
            Long conversationId) {

        Long currentUserId =
                getCurrentAppUserId();

        RealtimeConversation conversation =
                getConversationOrThrow(conversationId);

        checkConversationBelongsToUser(
                conversation,
                currentUserId
        );

        return buildConversationDetail(
                conversation,
                currentUserId,
                true
        );
    }

    // =========================================================
    // 4. 历史消息
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public ChatMessageCursorPageVO pageMessages(
            Long conversationId,
            ChatMessageCursorQueryDTO queryDTO) {

        Long currentUserId =
                getCurrentAppUserId();

        RealtimeConversation conversation =
                getConversationOrThrow(conversationId);

        checkConversationBelongsToUser(
                conversation,
                currentUserId
        );

        normalizeMessageCursorQuery(queryDTO);

        long limit =
                queryDTO.getPageSize() + 1;

        LambdaQueryWrapper<RealtimeMessage> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RealtimeMessage::getConversationId,
                conversationId
        );

        wrapper.ne(
                RealtimeMessage::getAuditStatus,
                RealtimeMessageAuditStatusEnum.HIDDEN.getCode()
        );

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
            list =
                    new ArrayList<>(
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
                        .map(message -> toChatMessageVO(
                                message,
                                currentUserId
                        ))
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
    // 5. 发送消息
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatMessageVO sendMessage(
            Long conversationId,
            ChatMessageSendRequest request) {

        Long currentUserId =
                getCurrentAppUserId();

        return sendMessageByUserId(
                currentUserId,
                conversationId,
                request
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatMessageVO sendMessageByUserId(
            Long currentUserId,
            Long conversationId,
            ChatMessageSendRequest request) {

        normalizeSendRequest(request);
        validateSendRequest(request);

        Map<String, Object> hashParams = new TreeMap<>();

        hashParams.put("operation", "SEND_MESSAGE");
        hashParams.put("currentUserId", currentUserId);
        hashParams.put("conversationId", conversationId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("clientMessageId", request.getClientMessageId());
        hashParams.put("messageType", request.getMessageType());
        hashParams.put("content", request.getContent());
        hashParams.put("fileId", request.getFileId());
        hashParams.put("longitude", request.getLongitude());
        hashParams.put("latitude", request.getLatitude());
        hashParams.put("locationName", request.getLocationName());
        hashParams.put("extraJson", request.getExtraJson());

        String idempotentKey =
                IDEMPOTENT_SEND_MESSAGE_PREFIX
                        + currentUserId
                        + ":"
                        + conversationId
                        + ":"
                        + request.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum.REALTIME_MESSAGE_SEND.getCode(),
                conversationId,
                String.valueOf(conversationId),
                buildRequestHash(hashParams),
                null,
                currentUserId,
                ChatMessageVO.class,
                () -> doSendMessage(
                        currentUserId,
                        conversationId,
                        request
                )
        );
    }

    private ChatMessageVO doSendMessage(
            Long currentUserId,
            Long conversationId,
            ChatMessageSendRequest request) {

        RealtimeConversation conversation =
                realtimeConversationMapper.selectByIdForUpdate(conversationId);

        if (conversation == null
                || isDeleted(conversation.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_CONVERSATION_NOT_FOUND,
                    "会话不存在"
            );
        }

        checkConversationBelongsToUser(
                conversation,
                currentUserId
        );

        if (!RealtimeConversationStatusEnum.canSendMessage(
                conversation.getConversationStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_CONVERSATION_CLOSED_OR_MUTED,
                    "会话已关闭或被禁言"
            );
        }

        CampusOrder order =
                getOrderOrThrow(conversation.getOrderId());

        checkOrderCanSendMessage(order);

        RealtimeMessage existing =
                realtimeMessageMapper.selectByClientMessageId(
                        conversationId,
                        participantTypeOf(conversation, currentUserId),
                        currentUserId,
                        request.getClientMessageId()
                );

        if (existing != null) {
            return toChatMessageVO(
                    existing,
                    currentUserId
            );
        }

        FileResource fileResource =
                validateAndGetFileResourceIfNecessary(request);

        String senderType =
                participantTypeOf(
                        conversation,
                        currentUserId
                );

        String receiverType =
                receiverTypeOf(senderType);

        Long receiverId =
                receiverIdOf(
                        conversation,
                        senderType
                );

        SysUser sender =
                sysUserMapper.selectById(currentUserId);

        RealtimeMessage message = new RealtimeMessage();

        message.setSchoolId(conversation.getSchoolId());
        message.setCampusId(conversation.getCampusId());
        message.setMessageNo(
                realtimeNoGenerator.messageNo()
        );
        message.setConversationId(conversation.getId());
        message.setConversationNo(conversation.getConversationNo());
        message.setOrderId(conversation.getOrderId());
        message.setOrderNo(conversation.getOrderNo());

        message.setSenderType(senderType);
        message.setSenderId(currentUserId);
        message.setSenderNameSnapshot(
                displayName(sender)
        );
        message.setSenderAvatarSnapshot(
                sender == null ? null : sender.getAvatarUrl()
        );

        message.setReceiverType(receiverType);
        message.setReceiverId(receiverId);

        message.setMessageType(request.getMessageType());
        message.setContent(request.getContent());

        if (fileResource != null) {
            message.setFileId(fileResource.getId());
            message.setFileUrl(fileResource.getFileUrl());
            message.setFileName(fileResource.getOriginalName());
        }

        message.setLongitude(request.getLongitude());
        message.setLatitude(request.getLatitude());
        message.setAccuracy(request.getAccuracy());
        message.setLocationName(request.getLocationName());
        message.setClientMessageId(request.getClientMessageId());
        message.setMessageStatus(
                RealtimeMessageStatusEnum.NORMAL.getCode()
        );
        message.setAuditStatus(
                RealtimeMessageAuditStatusEnum.PASS.getCode()
        );
        message.setExtraJson(request.getExtraJson());
        message.setCreateUser(currentUserId);
        message.setUpdateUser(currentUserId);

        realtimeMessageMapper.insert(message);

        updateConversationAfterSend(
                conversation,
                message,
                receiverType,
                currentUserId
        );

        increaseReceiverParticipantUnread(
                conversation,
                receiverType,
                receiverId,
                currentUserId
        );

        ChatMessageVO result =
                toChatMessageVO(
                        message,
                        currentUserId
                );

        sendChatCreatedAfterCommit(
                conversation,
                result
        );

        return result;
    }

    // =========================================================
    // 6. 撤回消息
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RealtimeOperationResultVO recallMessage(
            Long conversationId,
            Long messageId,
            ChatMessageRecallRequest request) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizeRecallRequest(request);

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("operation", "RECALL_MESSAGE");
        hashParams.put("currentUserId", currentUserId);
        hashParams.put("conversationId", conversationId);
        hashParams.put("messageId", messageId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("recallReason", request.getRecallReason());

        String idempotentKey =
                IDEMPOTENT_RECALL_MESSAGE_PREFIX
                        + currentUserId
                        + ":"
                        + conversationId
                        + ":"
                        + messageId
                        + ":"
                        + request.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .REALTIME_MESSAGE_RECALL
                        .getCode(),
                messageId,
                String.valueOf(messageId),
                buildRequestHash(hashParams),
                null,
                currentUserId,
                RealtimeOperationResultVO.class,
                () -> doRecallMessage(
                        currentUserId,
                        conversationId,
                        messageId,
                        request
                )
        );
    }

    private RealtimeOperationResultVO doRecallMessage(
            Long currentUserId,
            Long conversationId,
            Long messageId,
            ChatMessageRecallRequest request) {

        RealtimeConversation conversation =
                getConversationOrThrow(conversationId);

        checkConversationBelongsToUser(
                conversation,
                currentUserId
        );

        RealtimeMessage message =
                realtimeMessageMapper.selectByIdForUpdate(messageId);

        if (message == null
                || isDeleted(message.getDeleted())
                || !conversationId.equals(
                message.getConversationId())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MESSAGE_NOT_FOUND,
                    "实时消息不存在"
            );
        }

        if (!currentUserId.equals(message.getSenderId())) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MESSAGE_RECALL_NOT_ALLOWED,
                    "只能撤回自己发送的消息"
            );
        }

        if (!RealtimeMessageStatusEnum.canRecall(
                message.getMessageStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MESSAGE_RECALL_NOT_ALLOWED,
                    "消息当前状态不允许撤回"
            );
        }

        Integer recallMinutes =
                realtimeProperties
                        .getConversation()
                        .getRecallWindowMinutes();

        if (message.getCreateTime() != null
                && message.getCreateTime()
                .plusMinutes(recallMinutes)
                .isBefore(LocalDateTime.now())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MESSAGE_RECALL_NOT_ALLOWED,
                    "已超过消息撤回时间"
            );
        }

        String beforeStatus =
                message.getMessageStatus();

        message.setMessageStatus(
                RealtimeMessageStatusEnum.RECALLED.getCode()
        );
        message.setRecalledTime(LocalDateTime.now());
        message.setRecallReason(request.getRecallReason());
        message.setUpdateUser(currentUserId);

        realtimeMessageMapper.updateById(message);

        if (message.getId().equals(
                conversation.getLastMessageId())) {

            updateConversationLastMessagePreviewForRecall(
                    conversation,
                    currentUserId
            );
        }

        RealtimeOperationResultVO result =
                RealtimeOperationResultVO.builder()
                        .conversationId(conversation.getId())
                        .conversationNo(conversation.getConversationNo())
                        .messageId(message.getId())
                        .messageNo(message.getMessageNo())
                        .beforeStatus(beforeStatus)
                        .afterStatus(
                                RealtimeMessageStatusEnum
                                        .RECALLED
                                        .getCode()
                        )
                        .operationTime(LocalDateTime.now())
                        .message("消息已撤回")
                        .build();

        sendMessageStatusAfterCommit(
                conversation,
                result
        );

        return result;
    }

    // =========================================================
    // 7. 消息已读
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RealtimeOperationResultVO markRead(
            Long conversationId,
            ConversationReadRequest request) {

        Long currentUserId =
                getCurrentAppUserId();

        return markReadByUserId(
                currentUserId,
                conversationId,
                request
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RealtimeOperationResultVO markReadByUserId(
            Long currentUserId,
            Long conversationId,
            ConversationReadRequest request) {

        normalizeReadRequest(request);

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("operation", "MARK_READ");
        hashParams.put("currentUserId", currentUserId);
        hashParams.put("conversationId", conversationId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("lastReadMessageId", request.getLastReadMessageId());

        String idempotentKey =
                IDEMPOTENT_READ_PREFIX
                        + currentUserId
                        + ":"
                        + conversationId
                        + ":"
                        + request.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .REALTIME_MESSAGE_READ
                        .getCode(),
                conversationId,
                String.valueOf(conversationId),
                buildRequestHash(hashParams),
                null,
                currentUserId,
                RealtimeOperationResultVO.class,
                () -> doMarkRead(
                        currentUserId,
                        conversationId,
                        request
                )
        );
    }

    private RealtimeOperationResultVO doMarkRead(
            Long currentUserId,
            Long conversationId,
            ConversationReadRequest request) {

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

        checkConversationBelongsToUser(
                conversation,
                currentUserId
        );

        RealtimeMessage message =
                realtimeMessageMapper.selectById(
                        request.getLastReadMessageId()
                );

        if (message == null
                || isDeleted(message.getDeleted())
                || !conversationId.equals(
                message.getConversationId())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MESSAGE_NOT_FOUND,
                    "已读消息不存在"
            );
        }

        String readerType =
                participantTypeOf(
                        conversation,
                        currentUserId
                );

        upsertReadState(
                conversation,
                readerType,
                currentUserId,
                message,
                currentUserId
        );

        clearConversationUnread(
                conversation,
                readerType,
                currentUserId
        );

        clearParticipantUnread(
                conversation,
                readerType,
                currentUserId
        );

        RealtimeOperationResultVO result =
                RealtimeOperationResultVO.builder()
                        .conversationId(conversation.getId())
                        .conversationNo(conversation.getConversationNo())
                        .messageId(message.getId())
                        .messageNo(message.getMessageNo())
                        .operationTime(LocalDateTime.now())
                        .message("会话已读")
                        .build();

        sendMessageStatusAfterCommit(
                conversation,
                result
        );

        return result;
    }

    // =========================================================
    // 会话更新
    // =========================================================

    private void updateConversationAfterSend(
            RealtimeConversation conversation,
            RealtimeMessage message,
            String receiverType,
            Long currentUserId) {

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
                RealtimeConversation::getLastMessageId,
                message.getId()
        );
        wrapper.set(
                RealtimeConversation::getLastMessageNo,
                message.getMessageNo()
        );
        wrapper.set(
                RealtimeConversation::getLastMessageType,
                message.getMessageType()
        );
        wrapper.set(
                RealtimeConversation::getLastMessagePreview,
                buildMessagePreview(message)
        );
        wrapper.set(
                RealtimeConversation::getLastMessageTime,
                message.getCreateTime()
        );
        wrapper.set(
                RealtimeConversation::getUpdateUser,
                currentUserId
        );

        if (RealtimeParticipantTypeEnum.USER
                .getCode()
                .equals(receiverType)) {

            wrapper.setSql(
                    "user_unread_count = user_unread_count + 1, version = version + 1"
            );

        } else if (RealtimeParticipantTypeEnum.RUNNER
                .getCode()
                .equals(receiverType)) {

            wrapper.setSql(
                    "runner_unread_count = runner_unread_count + 1, version = version + 1"
            );

        } else {
            wrapper.setSql("version = version + 1");
        }

        int rows =
                realtimeConversationMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_CONVERSATION_CLOSED_OR_MUTED,
                    "会话状态已变化，请刷新后重试"
            );
        }
    }

    private void updateConversationLastMessagePreviewForRecall(
            RealtimeConversation conversation,
            Long currentUserId) {

        LambdaUpdateWrapper<RealtimeConversation> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RealtimeConversation::getId,
                conversation.getId()
        );
        wrapper.eq(
                RealtimeConversation::getDeleted,
                NOT_DELETED
        );
        wrapper.set(
                RealtimeConversation::getLastMessagePreview,
                "撤回了一条消息"
        );
        wrapper.set(
                RealtimeConversation::getUpdateUser,
                currentUserId
        );
        wrapper.setSql("version = version + 1");

        realtimeConversationMapper.update(
                null,
                wrapper
        );
    }

    private void clearConversationUnread(
            RealtimeConversation conversation,
            String readerType,
            Long currentUserId) {

        LambdaUpdateWrapper<RealtimeConversation> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RealtimeConversation::getId,
                conversation.getId()
        );
        wrapper.eq(
                RealtimeConversation::getDeleted,
                NOT_DELETED
        );

        if (RealtimeParticipantTypeEnum.USER
                .getCode()
                .equals(readerType)) {

            wrapper.set(
                    RealtimeConversation::getUserUnreadCount,
                    0
            );

        } else if (RealtimeParticipantTypeEnum.RUNNER
                .getCode()
                .equals(readerType)) {

            wrapper.set(
                    RealtimeConversation::getRunnerUnreadCount,
                    0
            );
        }

        wrapper.set(
                RealtimeConversation::getUpdateUser,
                currentUserId
        );
        wrapper.setSql("version = version + 1");

        realtimeConversationMapper.update(
                null,
                wrapper
        );
    }

    // =========================================================
    // 参与人、已读状态
    // =========================================================

    private void insertParticipantIfNecessary(
            RealtimeConversation conversation,
            String participantType,
            Long participantId,
            Long operatorId) {

        if (participantId == null) {
            return;
        }

        LambdaQueryWrapper<RealtimeConversationParticipant> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RealtimeConversationParticipant::getConversationId,
                conversation.getId()
        );
        wrapper.eq(
                RealtimeConversationParticipant::getParticipantType,
                participantType
        );
        wrapper.eq(
                RealtimeConversationParticipant::getParticipantId,
                participantId
        );

        RealtimeConversationParticipant existing =
                participantMapper.selectOne(wrapper);

        if (existing != null) {
            return;
        }

        SysUser user =
                sysUserMapper.selectById(participantId);

        RealtimeConversationParticipant participant =
                new RealtimeConversationParticipant();

        participant.setConversationId(conversation.getId());
        participant.setConversationNo(conversation.getConversationNo());
        participant.setParticipantType(participantType);
        participant.setParticipantId(participantId);
        participant.setParticipantNameSnapshot(
                displayName(user)
        );
        participant.setAvatarUrlSnapshot(
                user == null ? null : user.getAvatarUrl()
        );
        participant.setUnreadCount(0);
        participant.setParticipantStatus(
                RealtimeParticipantStatusEnum.ACTIVE.getCode()
        );
        participant.setCreateUser(operatorId);
        participant.setUpdateUser(operatorId);

        participantMapper.insert(participant);
    }

    private void insertReadStateIfNecessary(
            RealtimeConversation conversation,
            String readerType,
            Long readerId,
            Long operatorId) {

        if (readerId == null) {
            return;
        }

        LambdaQueryWrapper<RealtimeMessageReadState> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RealtimeMessageReadState::getConversationId,
                conversation.getId()
        );
        wrapper.eq(
                RealtimeMessageReadState::getReaderType,
                readerType
        );
        wrapper.eq(
                RealtimeMessageReadState::getReaderId,
                readerId
        );

        RealtimeMessageReadState existing =
                readStateMapper.selectOne(wrapper);

        if (existing != null) {
            return;
        }

        RealtimeMessageReadState readState =
                new RealtimeMessageReadState();

        readState.setConversationId(conversation.getId());
        readState.setConversationNo(conversation.getConversationNo());
        readState.setReaderType(readerType);
        readState.setReaderId(readerId);
        readState.setCreateUser(operatorId);
        readState.setUpdateUser(operatorId);

        readStateMapper.insert(readState);
    }

    private void increaseReceiverParticipantUnread(
            RealtimeConversation conversation,
            String receiverType,
            Long receiverId,
            Long operatorId) {

        if (receiverId == null) {
            return;
        }

        LambdaUpdateWrapper<RealtimeConversationParticipant> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RealtimeConversationParticipant::getConversationId,
                conversation.getId()
        );
        wrapper.eq(
                RealtimeConversationParticipant::getParticipantType,
                receiverType
        );
        wrapper.eq(
                RealtimeConversationParticipant::getParticipantId,
                receiverId
        );
        wrapper.eq(
                RealtimeConversationParticipant::getDeleted,
                NOT_DELETED
        );
        wrapper.set(
                RealtimeConversationParticipant::getUpdateUser,
                operatorId
        );
        wrapper.setSql("unread_count = unread_count + 1");

        participantMapper.update(
                null,
                wrapper
        );
    }

    private void clearParticipantUnread(
            RealtimeConversation conversation,
            String readerType,
            Long readerId) {

        LambdaUpdateWrapper<RealtimeConversationParticipant> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RealtimeConversationParticipant::getConversationId,
                conversation.getId()
        );
        wrapper.eq(
                RealtimeConversationParticipant::getParticipantType,
                readerType
        );
        wrapper.eq(
                RealtimeConversationParticipant::getParticipantId,
                readerId
        );
        wrapper.eq(
                RealtimeConversationParticipant::getDeleted,
                NOT_DELETED
        );
        wrapper.set(
                RealtimeConversationParticipant::getUnreadCount,
                0
        );
        wrapper.set(
                RealtimeConversationParticipant::getLastReadTime,
                LocalDateTime.now()
        );

        participantMapper.update(
                null,
                wrapper
        );
    }

    private void upsertReadState(
            RealtimeConversation conversation,
            String readerType,
            Long readerId,
            RealtimeMessage message,
            Long operatorId) {

        LambdaQueryWrapper<RealtimeMessageReadState> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RealtimeMessageReadState::getConversationId,
                conversation.getId()
        );
        wrapper.eq(
                RealtimeMessageReadState::getReaderType,
                readerType
        );
        wrapper.eq(
                RealtimeMessageReadState::getReaderId,
                readerId
        );

        RealtimeMessageReadState existing =
                readStateMapper.selectOne(wrapper);

        if (existing == null) {
            RealtimeMessageReadState readState =
                    new RealtimeMessageReadState();

            readState.setConversationId(conversation.getId());
            readState.setConversationNo(conversation.getConversationNo());
            readState.setReaderType(readerType);
            readState.setReaderId(readerId);
            readState.setLastReadMessageId(message.getId());
            readState.setLastReadMessageNo(message.getMessageNo());
            readState.setLastReadTime(LocalDateTime.now());
            readState.setCreateUser(operatorId);
            readState.setUpdateUser(operatorId);

            readStateMapper.insert(readState);
            return;
        }

        existing.setLastReadMessageId(message.getId());
        existing.setLastReadMessageNo(message.getMessageNo());
        existing.setLastReadTime(LocalDateTime.now());
        existing.setUpdateUser(operatorId);

        readStateMapper.updateById(existing);
    }

    // =========================================================
    // 构建详情与 VO
    // =========================================================

    private RealtimeConversationDetailVO buildConversationDetail(
            RealtimeConversation conversation,
            Long currentUserId,
            boolean includeRecentMessages) {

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
                includeRecentMessages
                        ? queryRecentMessages(
                        conversation.getId(),
                        currentUserId
                )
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
                        conversation.getMutedBy() == null
                                ? null
                                : "管理员" + conversation.getMutedBy()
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
                .build();
    }

    private List<ChatMessageVO> queryRecentMessages(
            Long conversationId,
            Long currentUserId) {

        LambdaQueryWrapper<RealtimeMessage> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RealtimeMessage::getConversationId,
                conversationId
        );
        wrapper.ne(
                RealtimeMessage::getAuditStatus,
                RealtimeMessageAuditStatusEnum.HIDDEN.getCode()
        );
        wrapper.orderByDesc(
                RealtimeMessage::getId
        );
        wrapper.last("LIMIT 20");

        List<RealtimeMessage> list =
                realtimeMessageMapper.selectList(wrapper);

        Collections.reverse(list);

        return list.stream()
                .map(message -> toChatMessageVO(
                        message,
                        currentUserId
                ))
                .toList();
    }

    private RealtimeConversationPageVO toConversationPageVO(
            RealtimeConversation entity,
            Long currentUserId) {

        SysUser user =
                sysUserMapper.selectById(entity.getUserId());

        SysUser runner =
                entity.getRunnerId() == null
                        ? null
                        : sysUserMapper.selectById(
                        entity.getRunnerId()
                );

        Integer unreadCount =
                Objects.equals(currentUserId, entity.getUserId())
                        ? entity.getUserUnreadCount()
                        : entity.getRunnerUnreadCount();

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
                .unreadCount(unreadCount)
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

    private ChatMessageVO toChatMessageVO(
            RealtimeMessage message,
            Long currentUserId) {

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
                .mine(currentUserId.equals(message.getSenderId()))
                .createTime(message.getCreateTime())
                .build();
    }

    // =========================================================
    // WebSocket 推送
    // =========================================================

    private void sendChatCreatedAfterCommit(
            RealtimeConversation conversation,
            ChatMessageVO messageVO) {

        runAfterCommit(() -> {
            /*
             * App 小程序连接时统一以 USER 作为 WebSocket userType。
             * 跑腿员本质上也是 sys_user，所以这里给 userId 和 runnerId
             * 都按 USER 推送。
             */
            realtimeSessionManager.sendToUser(
                    RealtimeParticipantTypeEnum.USER.getCode(),
                    conversation.getUserId(),
                    RealtimeWsEventTypeConstant.CHAT_MESSAGE_CREATED,
                    messageVO
            );

            if (conversation.getRunnerId() != null) {
                realtimeSessionManager.sendToUser(
                        RealtimeParticipantTypeEnum.USER.getCode(),
                        conversation.getRunnerId(),
                        RealtimeWsEventTypeConstant.CHAT_MESSAGE_CREATED,
                        messageVO
                );
            }
        });
    }

    private void sendMessageStatusAfterCommit(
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

    // =========================================================
    // 校验
    // =========================================================

    private CampusOrder getOrderOrThrow(Long orderId) {

        if (orderId == null || orderId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单ID不合法"
            );
        }

        CampusOrder order =
                campusOrderMapper.selectById(orderId);

        if (order == null || isDeleted(order.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_NOT_FOUND,
                    "订单不存在"
            );
        }

        return order;
    }

    private RealtimeConversation getConversationOrThrow(
            Long conversationId) {

        if (conversationId == null || conversationId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "会话ID不合法"
            );
        }

        RealtimeConversation conversation =
                realtimeConversationMapper.selectById(
                        conversationId
                );

        if (conversation == null
                || isDeleted(conversation.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_CONVERSATION_NOT_FOUND,
                    "会话不存在"
            );
        }

        return conversation;
    }

    private void checkOrderConversationVisible(
            CampusOrder order,
            Long currentUserId) {

        boolean isUser = currentUserId.equals(order.getUserId());

        boolean isRunner = currentUserId.equals(order.getRunnerId());

        if (!isUser && !isRunner) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_CONVERSATION_FORBIDDEN,
                    "无权访问该订单会话"
            );
        }
    }

    private void checkConversationBelongsToUser(
            RealtimeConversation conversation,
            Long currentUserId) {

        boolean isUser =
                currentUserId.equals(
                        conversation.getUserId()
                );

        boolean isRunner =
                currentUserId.equals(
                        conversation.getRunnerId()
                );

        if (!isUser && !isRunner) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_CONVERSATION_FORBIDDEN,
                    "无权访问该会话"
            );
        }
    }

    private void checkOrderCanCreateConversation(
            CampusOrder order) {

        if (order.getRunnerId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_ORDER_STATUS_NOT_ALLOWED,
                    "订单暂无接单跑腿员，不能创建会话"
            );
        }

        if (OrderStatusEnum.WAIT_PAY.getCode()
                .equals(order.getOrderStatus())
                || OrderStatusEnum.WAIT_ACCEPT.getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_ORDER_STATUS_NOT_ALLOWED,
                    "订单当前状态不能创建会话"
            );
        }
    }

    private void checkOrderCanSendMessage(
            CampusOrder order) {

        boolean allowed =
                OrderStatusEnum.ACCEPTED.getCode()
                        .equals(order.getOrderStatus())
                        || OrderStatusEnum.PICKED_UP.getCode()
                        .equals(order.getOrderStatus())
                        || OrderStatusEnum.DELIVERING.getCode()
                        .equals(order.getOrderStatus())
                        || OrderStatusEnum.WAIT_CONFIRM.getCode()
                        .equals(order.getOrderStatus())
                        || OrderStatusEnum.COMPLAINT_PROCESSING
                        .getCode()
                        .equals(order.getOrderStatus())
                        || OrderStatusEnum.PLATFORM_PROCESSING
                        .getCode()
                        .equals(order.getOrderStatus());

        if (!allowed) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_ORDER_STATUS_NOT_ALLOWED,
                    "订单当前状态不允许发送消息"
            );
        }
    }

    private FileResource validateAndGetFileResourceIfNecessary(
            ChatMessageSendRequest request) {

        if (!RealtimeMessageTypeEnum.isFileMessage(
                request.getMessageType())) {
            return null;
        }

        if (request.getFileId() == null
                || request.getFileId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_FILE_INVALID,
                    "文件ID不能为空"
            );
        }

        FileResource file =
                fileResourceMapper.selectById(
                        request.getFileId()
                );

        if (file == null
                || isDeleted(file.getDeleted())
                || !FILE_STATUS_NORMAL.equals(
                file.getFileStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_FILE_INVALID,
                    "消息文件不合法"
            );
        }

        return file;
    }

    private String participantTypeOf(
            RealtimeConversation conversation,
            Long currentUserId) {

        if (currentUserId.equals(conversation.getUserId())) {
            return RealtimeParticipantTypeEnum.USER.getCode();
        }

        if (currentUserId.equals(conversation.getRunnerId())) {
            return RealtimeParticipantTypeEnum.RUNNER.getCode();
        }

        throw new BusinessException(
                ErrorCodeEnum.REALTIME_CONVERSATION_FORBIDDEN,
                "无权访问该会话"
        );
    }

    private String receiverTypeOf(String senderType) {

        if (RealtimeParticipantTypeEnum.USER
                .getCode()
                .equals(senderType)) {
            return RealtimeParticipantTypeEnum.RUNNER.getCode();
        }

        return RealtimeParticipantTypeEnum.USER.getCode();
    }

    private Long receiverIdOf(
            RealtimeConversation conversation,
            String senderType) {

        if (RealtimeParticipantTypeEnum.USER
                .getCode()
                .equals(senderType)) {
            return conversation.getRunnerId();
        }

        return conversation.getUserId();
    }

    // =========================================================
    // 请求参数标准化
    // =========================================================

    private void normalizeConversationPageQuery(
            ConversationPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "会话分页参数不能为空"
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

        queryDTO.setConversationStatus(
                trimToNull(queryDTO.getConversationStatus())
        );
        queryDTO.setOrderNo(
                trimToNull(queryDTO.getOrderNo())
        );
        queryDTO.setKeyword(
                trimToNull(queryDTO.getKeyword())
        );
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

        Long maxPageSize =
                Long.valueOf(
                        realtimeProperties
                                .getConversation()
                                .getMaxMessagePageSize()
                );

        if (queryDTO.getPageSize() > maxPageSize) {
            queryDTO.setPageSize(maxPageSize);
        }
    }

    private void normalizeSendRequest(
            ChatMessageSendRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "发送消息请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );
        request.setClientMessageId(
                trimToNull(request.getClientMessageId())
        );
        request.setMessageType(
                trimToNull(request.getMessageType())
        );
        request.setContent(
                trimToNull(request.getContent())
        );
        request.setLocationName(
                trimToNull(request.getLocationName())
        );
        request.setExtraJson(
                trimToNull(request.getExtraJson())
        );
    }

    private void validateSendRequest(
            ChatMessageSendRequest request) {

        validateRequestId(request.getRequestId());

        if (!StringUtils.hasText(request.getClientMessageId())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "clientMessageId不能为空"
            );
        }

        if (!RealtimeMessageTypeEnum.isValid(
                request.getMessageType())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_MESSAGE_TYPE_INVALID,
                    "消息类型不合法"
            );
        }

        if (RealtimeMessageTypeEnum.isTextMessage(
                request.getMessageType())) {

            if (!StringUtils.hasText(request.getContent())
                    && RealtimeMessageTypeEnum.TEXT
                    .getCode()
                    .equals(request.getMessageType())) {

                throw new BusinessException(
                        ErrorCodeEnum.REALTIME_MESSAGE_CONTENT_EMPTY,
                        "消息内容不能为空"
                );
            }

            if (StringUtils.hasText(request.getContent())
                    && request.getContent().length()
                    > realtimeProperties
                    .getConversation()
                    .getMaxMessageContentLength()) {

                throw new BusinessException(
                        ErrorCodeEnum.REALTIME_MESSAGE_TOO_LONG,
                        "消息内容过长"
                );
            }
        }

        if (RealtimeMessageTypeEnum.isLocationMessage(
                request.getMessageType())) {

            validateLongitudeLatitude(
                    request.getLongitude(),
                    request.getLatitude()
            );
        }
    }

    private void normalizeRecallRequest(
            ChatMessageRecallRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "撤回消息请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );
        request.setRecallReason(
                trimToNull(request.getRecallReason())
        );

        validateRequestId(request.getRequestId());
    }

    private void normalizeReadRequest(
            ConversationReadRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "会话已读请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        validateRequestId(request.getRequestId());

        if (request.getLastReadMessageId() == null
                || request.getLastReadMessageId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "lastReadMessageId不合法"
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

    private void validateLongitudeLatitude(
            BigDecimal longitude,
            BigDecimal latitude) {

        if (longitude == null || latitude == null) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_LOCATION_INVALID,
                    "经纬度不能为空"
            );
        }

        if (longitude.compareTo(
                BigDecimal.valueOf(-180)) < 0
                || longitude.compareTo(
                BigDecimal.valueOf(180)) > 0) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_LOCATION_INVALID,
                    "经度不合法"
            );
        }

        if (latitude.compareTo(
                BigDecimal.valueOf(-90)) < 0
                || latitude.compareTo(
                BigDecimal.valueOf(90)) > 0) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_LOCATION_INVALID,
                    "纬度不合法"
            );
        }
    }

    // =========================================================
    // 文案
    // =========================================================

    private String buildMessagePreview(
            RealtimeMessage message) {

        if (RealtimeMessageTypeEnum.TEXT
                .getCode()
                .equals(message.getMessageType())
                || RealtimeMessageTypeEnum.SYSTEM_NOTICE
                .getCode()
                .equals(message.getMessageType())) {

            return message.getContent();
        }

        if (RealtimeMessageTypeEnum.IMAGE
                .getCode()
                .equals(message.getMessageType())) {
            return "[图片]";
        }

        if (RealtimeMessageTypeEnum.FILE
                .getCode()
                .equals(message.getMessageType())) {
            return "[文件]";
        }

        if (RealtimeMessageTypeEnum.LOCATION
                .getCode()
                .equals(message.getMessageType())) {
            return "[位置]";
        }

        if (RealtimeMessageTypeEnum.ORDER_CARD
                .getCode()
                .equals(message.getMessageType())) {
            return "[订单卡片]";
        }

        return "[消息]";
    }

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

            return HexFormat.of()
                    .formatHex(hash);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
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