package com.campus.runner.modules.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.dto.AiCustomerChatRequest;
import com.campus.runner.modules.ai.dto.AiCustomerMessageCursorQueryDTO;
import com.campus.runner.modules.ai.dto.AiCustomerSessionCreateRequest;
import com.campus.runner.modules.ai.dto.AiCustomerSessionPageQueryDTO;
import com.campus.runner.modules.ai.dto.AiHandoffRequest;
import com.campus.runner.modules.ai.dto.AiMessageFeedbackRequest;
import com.campus.runner.modules.ai.entity.AiFeedback;
import com.campus.runner.modules.ai.entity.AiHumanHandoff;
import com.campus.runner.modules.ai.entity.AiKnowledgeChunk;
import com.campus.runner.modules.ai.entity.AiMessage;
import com.campus.runner.modules.ai.entity.AiSession;
import com.campus.runner.modules.ai.entity.AiUnansweredQuestion;
import com.campus.runner.modules.ai.enums.AiCustomerContentTypeEnum;
import com.campus.runner.modules.ai.enums.AiCustomerMessageRoleEnum;
import com.campus.runner.modules.ai.enums.AiCustomerMessageStatusEnum;
import com.campus.runner.modules.ai.enums.AiCustomerSessionStatusEnum;
import com.campus.runner.modules.ai.enums.AiHandoffReasonEnum;
import com.campus.runner.modules.ai.enums.AiMessageFeedbackTypeEnum;
import com.campus.runner.modules.ai.enums.HumanServiceConversationStatusEnum;
import com.campus.runner.modules.ai.enums.HumanServicePriorityEnum;
import com.campus.runner.modules.ai.enums.UnansweredQuestionReasonEnum;
import com.campus.runner.modules.ai.mapper.AiFeedbackMapper;
import com.campus.runner.modules.ai.mapper.AiHumanHandoffMapper;
import com.campus.runner.modules.ai.mapper.AiKnowledgeChunkMapper;
import com.campus.runner.modules.ai.mapper.AiMessageMapper;
import com.campus.runner.modules.ai.mapper.AiSessionMapper;
import com.campus.runner.modules.ai.mapper.AiUnansweredQuestionMapper;
import com.campus.runner.modules.ai.rag.deepseek.DeepSeekChatClient;
import com.campus.runner.modules.ai.rag.embedding.EmbeddingProvider;
import com.campus.runner.modules.ai.rag.vector.VectorSearchRequest;
import com.campus.runner.modules.ai.rag.vector.VectorSearchResult;
import com.campus.runner.modules.ai.rag.vector.VectorStoreClient;
import com.campus.runner.modules.ai.service.AppAiCustomerService;
import com.campus.runner.modules.ai.support.AiCustomerServiceNoGenerator;
import com.campus.runner.modules.ai.vo.AiCustomerChatResponseVO;
import com.campus.runner.modules.ai.vo.AiCustomerMessageCursorPageVO;
import com.campus.runner.modules.ai.vo.AiCustomerMessageVO;
import com.campus.runner.modules.ai.vo.AiCustomerSessionVO;
import com.campus.runner.modules.ai.vo.HumanServiceConversationVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class AppAiCustomerServiceImpl implements AppAiCustomerService {

    private static final int SESSION_STATUS_OPEN = 1;
    private static final int SESSION_STATUS_CLOSED = 2;
    private static final int HUMAN_STATUS_NONE = 0;
    private static final int HUMAN_STATUS_WAITING = 1;
    private static final int HUMAN_STATUS_ACTIVE = 2;
    private static final int HUMAN_STATUS_CLOSED = 3;

    private final AiSessionMapper aiSessionMapper;
    private final AiMessageMapper aiMessageMapper;
    private final AiFeedbackMapper aiFeedbackMapper;
    private final AiHumanHandoffMapper aiHumanHandoffMapper;
    private final AiUnansweredQuestionMapper aiUnansweredQuestionMapper;
    private final AiKnowledgeChunkMapper aiKnowledgeChunkMapper;
    private final CampusOrderMapper campusOrderMapper;
    private final SysUserMapper sysUserMapper;
    private final EmbeddingProvider embeddingProvider;
    private final VectorStoreClient vectorStoreClient;
    private final DeepSeekChatClient deepSeekChatClient;
    private final AiProperties aiProperties;
    private final IdempotentService idempotentService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public AiCustomerSessionVO createSession(AiCustomerSessionCreateRequest request) {
        Long userId = currentAppUserId();
        SysUser user = sysUserMapper.selectAppUserById(userId);

        CampusOrder order = null;
        if (request.getOrderId() != null) {
            order = campusOrderMapper.selectById(request.getOrderId());
            if (order == null || !Objects.equals(order.getUserId(), userId)) {
                throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "订单不存在或无权访问");
            }
        }

        AiSession session = new AiSession();
        session.setSchoolId(user == null ? null : user.getSchoolId());
        session.setCampusId(user == null ? null : user.getCampusId());
        session.setSessionNo(AiCustomerServiceNoGenerator.sessionNo());
        session.setUserId(userId);
        session.setScene(request.getEntryScene());
        session.setRelatedOrderId(request.getOrderId());
        session.setSessionStatus(SESSION_STATUS_OPEN);
        session.setHumanStatus(HUMAN_STATUS_NONE);
        session.setTitle(StringUtils.hasText(request.getTitle())
                ? request.getTitle().trim()
                : defaultSessionTitle(order));
        session.setModelProfile(aiProperties.getCustomerService().getModelProfileCode());
        session.setVersion(0);
        aiSessionMapper.insert(session);

        return toSessionVO(session);
    }

    @Override
    public PageResult<AiCustomerSessionVO> pageMySessions(AiCustomerSessionPageQueryDTO query) {
        Long userId = currentAppUserId();
        long pageNo = safePageNo(query.getPageNo());
        long pageSize = safePageSize(query.getPageSize());

        LambdaQueryWrapper<AiSession> wrapper = new LambdaQueryWrapper<AiSession>()
                .eq(AiSession::getUserId, userId)
                .orderByDesc(AiSession::getUpdateTime);

        if (StringUtils.hasText(query.getStatus())) {
            applySessionStatusFilter(wrapper, query.getStatus());
        }

        Page<AiSession> page = aiSessionMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<AiCustomerSessionVO> records = page.getRecords().stream()
                .map(this::toSessionVO)
                .toList();
        return PageResult.of(records, page.getTotal(), pageNo, pageSize);
    }

    @Override
    public AiCustomerSessionVO getMySessionDetail(Long sessionId) {
        return toSessionVO(loadMySession(sessionId));
    }

    @Override
    @Transactional
    public void closeMySession(Long sessionId) {
        AiSession session = loadMySession(sessionId);
        session.setSessionStatus(SESSION_STATUS_CLOSED);
        session.setHumanStatus(HUMAN_STATUS_CLOSED);
        aiSessionMapper.updateById(session);
    }

    @Override
    @Transactional
    public AiCustomerChatResponseVO chat(Long sessionId, AiCustomerChatRequest request) {
        Long userId = currentAppUserId();
        String key = "AI_CUSTOMER_CHAT:" + userId + ":" + sessionId + ":" + request.getRequestId();
        return idempotentService.execute(
                key,
                IdempotentBizTypeEnum.AI_CUSTOMER_CHAT.getCode(),
                sessionId,
                null,
                hash(request),
                LocalDateTime.now().plusHours(2),
                userId,
                AiCustomerChatResponseVO.class,
                () -> doChat(sessionId, request, userId)
        );
    }

    @Override
    public SseEmitter streamChat(Long sessionId, AiCustomerChatRequest request) {
        SseEmitter emitter = new SseEmitter(aiProperties.getCustomerService().getStreamTimeoutSeconds() * 1000L);
        CompletableFuture.runAsync(() -> {
            try {
                AiCustomerChatResponseVO response = chat(sessionId, request);
                emitter.send(SseEmitter.event().name("message").data(response.getAssistantMessage()));
                emitter.send(SseEmitter.event().name("complete").data(response));
                emitter.complete();
            } catch (Exception exception) {
                try {
                    emitter.send(SseEmitter.event().name("error").data(exception.getMessage()));
                } catch (IOException ignored) {
                    // ignore emitter failures
                }
                emitter.completeWithError(exception);
            }
        });
        return emitter;
    }

    @Override
    public AiCustomerMessageCursorPageVO pageMessages(Long sessionId, AiCustomerMessageCursorQueryDTO query) {
        AiSession session = loadMySession(sessionId);
        long limit = safeLimit(query.getLimit());
        Long cursorId = decodeCursor(query.getCursor());

        LambdaQueryWrapper<AiMessage> wrapper = new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getSessionId, session.getId())
                .orderByDesc(AiMessage::getId)
                .last("LIMIT " + (limit + 1));
        if (cursorId != null) {
            wrapper.lt(AiMessage::getId, cursorId);
        }

        List<AiMessage> messages = aiMessageMapper.selectList(wrapper);
        boolean hasMore = messages.size() > limit;
        if (hasMore) {
            messages = new ArrayList<>(messages.subList(0, (int) limit));
        }
        Collections.reverse(messages);

        String nextCursor = hasMore && !messages.isEmpty()
                ? encodeCursor(messages.get(0).getId())
                : null;
        Long total = aiMessageMapper.selectCount(new LambdaQueryWrapper<AiMessage>()
                .eq(AiMessage::getSessionId, session.getId()));

        return AiCustomerMessageCursorPageVO.builder()
                .records(messages.stream().map(this::toMessageVO).toList())
                .total(total)
                .nextCursor(nextCursor)
                .hasMore(hasMore)
                .build();
    }

    @Override
    @Transactional
    public HumanServiceConversationVO requestHandoff(Long sessionId, AiHandoffRequest request) {
        Long userId = currentAppUserId();
        String key = "AI_CUSTOMER_HANDOFF:" + userId + ":" + sessionId + ":" + request.getRequestId();
        return idempotentService.execute(
                key,
                IdempotentBizTypeEnum.AI_CUSTOMER_HANDOFF.getCode(),
                sessionId,
                null,
                hash(request),
                LocalDateTime.now().plusHours(2),
                userId,
                HumanServiceConversationVO.class,
                () -> doRequestHandoff(sessionId, request, userId)
        );
    }

    @Override
    @Transactional
    public void feedback(Long messageId, AiMessageFeedbackRequest request) {
        Long userId = currentAppUserId();
        AiMessage message = aiMessageMapper.selectById(messageId);
        if (message == null || !Objects.equals(message.getUserId(), userId)) {
            throw new BusinessException(ErrorCodeEnum.AI_CUSTOMER_MESSAGE_FORBIDDEN);
        }
        if (!AiMessageFeedbackTypeEnum.isValid(request.getFeedbackType())) {
            throw new BusinessException(ErrorCodeEnum.AI_CUSTOMER_FEEDBACK_INVALID);
        }

        AiFeedback feedback = new AiFeedback();
        feedback.setSchoolId(message.getSchoolId());
        feedback.setCampusId(message.getCampusId());
        feedback.setMessageId(messageId);
        feedback.setSessionId(message.getSessionId());
        feedback.setUserId(userId);
        feedback.setFeedbackType(request.getFeedbackType());
        feedback.setReason(request.getReason());
        aiFeedbackMapper.insert(feedback);
    }

    private AiCustomerChatResponseVO doChat(Long sessionId, AiCustomerChatRequest request, Long userId) {
        if (Boolean.FALSE.equals(aiProperties.getCustomerService().getEnabled())) {
            throw new BusinessException(ErrorCodeEnum.AI_CUSTOMER_SERVICE_UNAVAILABLE);
        }

        AiSession session = loadMySession(sessionId);
        ensureSessionCanChat(session);

        AiMessage userMessage = createMessage(
                session,
                AiCustomerMessageRoleEnum.USER.getCode(),
                userId,
                null,
                request.getContent(),
                request.getFileIds(),
                AiCustomerMessageStatusEnum.SUCCESS.getCode(),
                request.getRequestId(),
                null,
                null,
                null,
                null,
                null
        );

        long start = System.currentTimeMillis();
        List<Map<String, Object>> citations = retrieveKnowledge(request.getContent());
        List<Map<String, Object>> toolCalls = Boolean.TRUE.equals(request.getEnableToolCalling())
                ? buildToolContext(session, request.getContent())
                : Collections.emptyList();

        String answer;
        try {
            answer = deepSeekChatClient.chat(systemPrompt(), buildUserPrompt(session, request.getContent(), citations, toolCalls));
        } catch (BusinessException exception) {
            recordUnansweredQuestion(session, request.getContent(), UnansweredQuestionReasonEnum.TOOL_FAILED.getCode());
            createMessage(
                    session,
                    AiCustomerMessageRoleEnum.ASSISTANT.getCode(),
                    null,
                    null,
                    "AI服务暂不可用，建议转人工处理。",
                    null,
                    AiCustomerMessageStatusEnum.FAILED.getCode(),
                    null,
                    null,
                    citations,
                    toolCalls,
                    List.of("转人工客服", "稍后再试"),
                    exception.getMessage()
            );
            throw new BusinessException(ErrorCodeEnum.AI_CUSTOMER_SERVICE_UNAVAILABLE, exception.getMessage());
        }

        List<String> suggestedQuestions = buildSuggestedQuestions(session);
        AiMessage assistantMessage = createMessage(
                session,
                AiCustomerMessageRoleEnum.ASSISTANT.getCode(),
                null,
                null,
                answer,
                null,
                AiCustomerMessageStatusEnum.SUCCESS.getCode(),
                null,
                System.currentTimeMillis() - start,
                citations,
                toolCalls,
                suggestedQuestions,
                null
        );

        return AiCustomerChatResponseVO.builder()
                .userMessage(toMessageVO(userMessage))
                .assistantMessage(toMessageVO(assistantMessage))
                .suggestedQuestions(suggestedQuestions)
                .handoffRecommended(shouldRecommendHandoff(answer))
                .build();
    }

    private HumanServiceConversationVO doRequestHandoff(Long sessionId, AiHandoffRequest request, Long userId) {
        AiSession session = loadMySession(sessionId);
        AiHumanHandoff existing = aiHumanHandoffMapper.selectOpenBySessionId(sessionId);
        if (existing != null) {
            return toHandoffVO(existing);
        }

        CampusOrder order = session.getRelatedOrderId() == null
                ? null
                : campusOrderMapper.selectById(session.getRelatedOrderId());

        AiHumanHandoff handoff = new AiHumanHandoff();
        handoff.setConversationNo(AiCustomerServiceNoGenerator.handoffNo());
        handoff.setSessionId(session.getId());
        handoff.setSessionNo(session.getSessionNo());
        handoff.setSchoolId(session.getSchoolId());
        handoff.setCampusId(session.getCampusId());
        handoff.setUserId(userId);
        handoff.setOrderId(session.getRelatedOrderId());
        handoff.setOrderNo(order == null ? null : order.getOrderNo());
        handoff.setStatus(HumanServiceConversationStatusEnum.WAITING.getCode());
        handoff.setPriority(HumanServicePriorityEnum.NORMAL.getCode());
        handoff.setReason(request.getReason());
        handoff.setDescription(request.getDescription());
        handoff.setOpenFlag(1);
        handoff.setVersion(0);
        aiHumanHandoffMapper.insert(handoff);

        session.setHumanStatus(HUMAN_STATUS_WAITING);
        aiSessionMapper.updateById(session);

        createMessage(
                session,
                AiCustomerMessageRoleEnum.SYSTEM.getCode(),
                null,
                null,
                "已为你提交人工客服请求，请等待客服接入。",
                null,
                AiCustomerMessageStatusEnum.SUCCESS.getCode(),
                null,
                null,
                null,
                null,
                null,
                null
        );

        return toHandoffVO(handoff);
    }

    private AiSession loadMySession(Long sessionId) {
        AiSession session = aiSessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(ErrorCodeEnum.AI_CUSTOMER_SESSION_NOT_FOUND);
        }
        if (!Objects.equals(session.getUserId(), currentAppUserId())) {
            throw new BusinessException(ErrorCodeEnum.AI_CUSTOMER_SESSION_FORBIDDEN);
        }
        return session;
    }

    private void ensureSessionCanChat(AiSession session) {
        if (!Objects.equals(session.getSessionStatus(), SESSION_STATUS_OPEN)) {
            throw new BusinessException(ErrorCodeEnum.AI_CUSTOMER_SESSION_STATUS_NOT_ALLOWED);
        }
        if (session.getHumanStatus() != null && session.getHumanStatus() >= HUMAN_STATUS_ACTIVE) {
            throw new BusinessException(ErrorCodeEnum.AI_CUSTOMER_SESSION_STATUS_NOT_ALLOWED);
        }
    }

    private AiMessage createMessage(
            AiSession session,
            String role,
            Long senderUserId,
            Long senderAdminId,
            String content,
            List<Long> fileIds,
            String status,
            String requestId,
            Long latencyMs,
            List<Map<String, Object>> citations,
            List<Map<String, Object>> toolCalls,
            List<String> suggestedQuestions,
            String errorMessage) {

        AiMessage message = new AiMessage();
        message.setSchoolId(session.getSchoolId());
        message.setCampusId(session.getCampusId());
        message.setMessageNo(AiCustomerServiceNoGenerator.messageNo());
        message.setSessionId(session.getId());
        message.setSessionNo(session.getSessionNo());
        message.setUserId(session.getUserId());
        message.setAdminId(senderAdminId);
        message.setRole(role);
        message.setContentType(AiCustomerContentTypeEnum.TEXT.getCode());
        message.setContent(content);
        message.setContentPreview(preview(content));
        message.setFileIdsJson(toJson(fileIds));
        message.setMessageStatus(status);
        message.setRequestId(requestId);
        message.setIdempotencyKey(requestId);
        message.setRequestHash(requestId == null ? null : hash(content + requestId));
        message.setCitationsJson(toJson(citations));
        message.setToolCallsJson(toJson(toolCalls));
        message.setSuggestedQuestionsJson(toJson(suggestedQuestions));
        message.setLatencyMs(latencyMs);
        message.setErrorMessage(errorMessage);
        message.setVersion(0);
        aiMessageMapper.insert(message);

        session.setLastMessageId(message.getId());
        session.setLastMessageTime(message.getCreateTime());
        aiSessionMapper.updateById(session);
        return message;
    }

    private List<Map<String, Object>> retrieveKnowledge(String content) {
        try {
            List<Float> vector = embeddingProvider.embed(content);
            VectorSearchRequest request = VectorSearchRequest.builder()
                    .collection(aiProperties.getKnowledge().getQdrant().getCollection())
                    .queryVector(vector)
                    .topK(aiProperties.getCustomerService().getRagTopK())
                    .minScore(aiProperties.getCustomerService().getRagMinScore())
                    .build();
            List<VectorSearchResult> results = vectorStoreClient.search(request);
            if (CollectionUtils.isEmpty(results)) {
                return Collections.emptyList();
            }
            List<Map<String, Object>> citations = new ArrayList<>();
            for (VectorSearchResult result : results) {
                AiKnowledgeChunk chunk = aiKnowledgeChunkMapper.selectByVectorPointId(result.getPointId());
                if (chunk == null) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("chunkId", chunk.getId());
                item.put("documentId", chunk.getDocumentId());
                item.put("score", result.getScore());
                item.put("content", chunk.getChunkContent());
                citations.add(item);
            }
            return citations;
        } catch (Exception ignored) {
            return Collections.emptyList();
        }
    }

    private List<Map<String, Object>> buildToolContext(AiSession session, String content) {
        CampusOrder order = null;
        if (session.getRelatedOrderId() != null) {
            order = campusOrderMapper.selectById(session.getRelatedOrderId());
        }
        if (order == null && StringUtils.hasText(content)) {
            // 第一版只对绑定订单做自动工具查询，避免通过自然语言误查他人订单。
            return Collections.emptyList();
        }
        if (order == null || !Objects.equals(order.getUserId(), session.getUserId())) {
            return Collections.emptyList();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("toolName", "order_status_query");
        result.put("orderId", order.getId());
        result.put("orderNo", order.getOrderNo());
        result.put("orderStatus", order.getOrderStatus());
        result.put("orderStatusText", orderStatusText(order.getOrderStatus()));
        result.put("payStatus", order.getPayStatus());
        result.put("fundStatus", order.getFundStatus());
        return List.of(result);
    }

    private void recordUnansweredQuestion(AiSession session, String question, String reason) {
        String normalized = normalize(question);
        String questionHash = hash(normalized);
        AiUnansweredQuestion existing = aiUnansweredQuestionMapper.selectOne(
                new LambdaQueryWrapper<AiUnansweredQuestion>()
                        .eq(AiUnansweredQuestion::getQuestionHash, questionHash)
                        .eq(AiUnansweredQuestion::getReason, reason)
                        .last("LIMIT 1")
        );
        if (existing == null) {
            AiUnansweredQuestion unanswered = new AiUnansweredQuestion();
            unanswered.setSchoolId(session.getSchoolId());
            unanswered.setCampusId(session.getCampusId());
            unanswered.setNormalizedQuestion(normalized);
            unanswered.setSampleQuestion(question);
            unanswered.setQuestionHash(questionHash);
            unanswered.setOccurrenceCount(1L);
            unanswered.setLastOccurredAt(LocalDateTime.now());
            unanswered.setReason(reason);
            unanswered.setSuggestedAction("补充知识库或转人工处理");
            aiUnansweredQuestionMapper.insert(unanswered);
            return;
        }
        existing.setOccurrenceCount(existing.getOccurrenceCount() + 1);
        existing.setLastOccurredAt(LocalDateTime.now());
        aiUnansweredQuestionMapper.updateById(existing);
    }

    private AiCustomerSessionVO toSessionVO(AiSession session) {
        AiMessage lastMessage = session.getLastMessageId() == null
                ? null
                : aiMessageMapper.selectById(session.getLastMessageId());
        String status = deriveSessionStatus(session);
        return AiCustomerSessionVO.builder()
                .sessionId(session.getId())
                .sessionNo(session.getSessionNo())
                .title(session.getTitle())
                .userId(session.getUserId())
                .orderId(session.getRelatedOrderId())
                .entryScene(session.getScene())
                .entrySceneName(session.getScene())
                .status(status)
                .statusName(AiCustomerSessionStatusEnum.getDesc(status))
                .humanStatus(String.valueOf(session.getHumanStatus()))
                .humanStatusName(humanStatusName(session.getHumanStatus()))
                .lastMessageId(session.getLastMessageId())
                .lastMessagePreview(lastMessage == null ? null : lastMessage.getContentPreview())
                .lastMessageTime(session.getLastMessageTime())
                .version(session.getVersion())
                .createTime(session.getCreateTime())
                .updateTime(session.getUpdateTime())
                .build();
    }

    private AiCustomerMessageVO toMessageVO(AiMessage message) {
        return AiCustomerMessageVO.builder()
                .messageId(message.getId())
                .sessionId(message.getSessionId())
                .role(message.getRole())
                .roleName(AiCustomerMessageRoleEnum.getDesc(message.getRole()))
                .senderId(message.getAdminId() == null ? message.getUserId() : message.getAdminId())
                .senderName(message.getAdminId() == null ? "用户" : "人工客服")
                .contentType(message.getContentType())
                .content(message.getContent())
                .fileIds(readJson(message.getFileIdsJson(), new TypeReference<List<Long>>() {}))
                .messageStatus(message.getMessageStatus())
                .messageStatusName(AiCustomerMessageStatusEnum.getDesc(message.getMessageStatus()))
                .citations(readJson(message.getCitationsJson(), new TypeReference<List<Map<String, Object>>>() {}))
                .toolCalls(readJson(message.getToolCallsJson(), new TypeReference<List<Map<String, Object>>>() {}))
                .suggestedQuestions(readJson(message.getSuggestedQuestionsJson(), new TypeReference<List<String>>() {}))
                .tokenCount(message.getTokenCount())
                .latencyMs(message.getLatencyMs())
                .errorMessage(message.getErrorMessage())
                .createTime(message.getCreateTime())
                .build();
    }

    private HumanServiceConversationVO toHandoffVO(AiHumanHandoff handoff) {
        SysUser user = handoff.getUserId() == null ? null : sysUserMapper.selectById(handoff.getUserId());
        return HumanServiceConversationVO.builder()
                .conversationId(handoff.getId())
                .conversationNo(handoff.getConversationNo())
                .sessionId(handoff.getSessionId())
                .sessionNo(handoff.getSessionNo())
                .userId(handoff.getUserId())
                .userName(user == null ? null : user.getNickname())
                .orderId(handoff.getOrderId())
                .orderNo(handoff.getOrderNo())
                .status(handoff.getStatus())
                .statusName(HumanServiceConversationStatusEnum.getDesc(handoff.getStatus()))
                .priority(handoff.getPriority())
                .priorityName(priorityName(handoff.getPriority()))
                .reason(handoff.getReason())
                .reasonName(AiHandoffReasonEnum.getDesc(handoff.getReason()))
                .description(handoff.getDescription())
                .summary(handoff.getSummary())
                .agentAdminId(handoff.getAgentAdminId())
                .agentAdminName(handoff.getAgentAdminName())
                .firstResponseTime(handoff.getFirstResponseTime())
                .takeoverTime(handoff.getTakeoverTime())
                .transferTime(handoff.getTransferTime())
                .closeTime(handoff.getCloseTime())
                .resolutionCode(handoff.getResolutionCode())
                .resolution(handoff.getResolution())
                .version(handoff.getVersion())
                .createTime(handoff.getCreateTime())
                .updateTime(handoff.getUpdateTime())
                .build();
    }

    private String buildUserPrompt(
            AiSession session,
            String content,
            List<Map<String, Object>> citations,
            List<Map<String, Object>> toolCalls) {
        StringBuilder builder = new StringBuilder();
        builder.append("用户问题：").append(content).append('\n');
        if (!CollectionUtils.isEmpty(toolCalls)) {
            builder.append("订单工具结果：").append(toJson(toolCalls)).append('\n');
        }
        if (!CollectionUtils.isEmpty(citations)) {
            builder.append("知识库召回：").append(toJson(citations)).append('\n');
        }
        builder.append("会话ID：").append(session.getId());
        return builder.toString();
    }

    private String systemPrompt() {
        return "你是校园跑腿平台的 AI 客服。回答必须基于平台规则、订单工具结果和知识库内容；不确定时建议转人工，不承诺真实退款或线下结果。";
    }

    private List<String> buildSuggestedQuestions(AiSession session) {
        List<String> questions = new ArrayList<>();
        questions.add("如何联系人工客服？");
        if (session.getRelatedOrderId() != null) {
            questions.add("我的订单现在是什么状态？");
            questions.add("订单异常应该怎么处理？");
        } else {
            questions.add("如何发布校园跑腿订单？");
            questions.add("如何申请成为跑腿员？");
        }
        return questions.stream()
                .limit(aiProperties.getCustomerService().getMaxSuggestedQuestions())
                .toList();
    }

    private boolean shouldRecommendHandoff(String answer) {
        return !StringUtils.hasText(answer)
                || answer.contains("转人工")
                || answer.contains("不确定")
                || answer.contains("无法确认");
    }

    private void applySessionStatusFilter(LambdaQueryWrapper<AiSession> wrapper, String status) {
        if (AiCustomerSessionStatusEnum.AI_ACTIVE.getCode().equals(status)) {
            wrapper.eq(AiSession::getSessionStatus, SESSION_STATUS_OPEN)
                    .eq(AiSession::getHumanStatus, HUMAN_STATUS_NONE);
        } else if (AiCustomerSessionStatusEnum.WAITING_HUMAN.getCode().equals(status)) {
            wrapper.eq(AiSession::getHumanStatus, HUMAN_STATUS_WAITING);
        } else if (AiCustomerSessionStatusEnum.HUMAN_ACTIVE.getCode().equals(status)) {
            wrapper.eq(AiSession::getHumanStatus, HUMAN_STATUS_ACTIVE);
        } else if (AiCustomerSessionStatusEnum.CLOSED.getCode().equals(status)) {
            wrapper.eq(AiSession::getSessionStatus, SESSION_STATUS_CLOSED);
        }
    }

    private String deriveSessionStatus(AiSession session) {
        if (Objects.equals(session.getSessionStatus(), SESSION_STATUS_CLOSED)) {
            return AiCustomerSessionStatusEnum.CLOSED.getCode();
        }
        if (Objects.equals(session.getHumanStatus(), HUMAN_STATUS_WAITING)) {
            return AiCustomerSessionStatusEnum.WAITING_HUMAN.getCode();
        }
        if (Objects.equals(session.getHumanStatus(), HUMAN_STATUS_ACTIVE)) {
            return AiCustomerSessionStatusEnum.HUMAN_ACTIVE.getCode();
        }
        return AiCustomerSessionStatusEnum.AI_ACTIVE.getCode();
    }

    private String humanStatusName(Integer humanStatus) {
        if (Objects.equals(humanStatus, HUMAN_STATUS_WAITING)) {
            return "等待人工";
        }
        if (Objects.equals(humanStatus, HUMAN_STATUS_ACTIVE)) {
            return "人工处理中";
        }
        if (Objects.equals(humanStatus, HUMAN_STATUS_CLOSED)) {
            return "人工已关闭";
        }
        return "未接管";
    }

    private String defaultSessionTitle(CampusOrder order) {
        return order == null ? "AI客服会话" : "订单 " + order.getOrderNo();
    }

    private String orderStatusText(Integer status) {
        for (OrderStatusEnum item : OrderStatusEnum.values()) {
            if (Objects.equals(item.getCode(), status)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private String priorityName(String priority) {
        for (HumanServicePriorityEnum item : HumanServicePriorityEnum.values()) {
            if (item.getCode().equals(priority)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private Long currentAppUserId() {
        Object loginId = StpKit.APP.getLoginId();
        return Long.valueOf(String.valueOf(loginId));
    }

    private long safePageNo(Long value) {
        return value == null || value < 1 ? 1L : value;
    }

    private long safePageSize(Long value) {
        if (value == null || value < 1) {
            return 10L;
        }
        return Math.min(value, 100L);
    }

    private long safeLimit(Long value) {
        if (value == null || value < 1) {
            return 20L;
        }
        return Math.min(value, 100L);
    }

    private String preview(String content) {
        if (!StringUtils.hasText(content)) {
            return "";
        }
        String value = content.trim().replaceAll("\\s+", " ");
        return value.length() <= 80 ? value : value.substring(0, 80);
    }

    private String normalize(String content) {
        if (!StringUtils.hasText(content)) {
            return "";
        }
        return content.trim().replaceAll("\\s+", " ").toLowerCase();
    }

    private String encodeCursor(Long id) {
        return Base64.getUrlEncoder().encodeToString(String.valueOf(id).getBytes(StandardCharsets.UTF_8));
    }

    private Long decodeCursor(String cursor) {
        if (!StringUtils.hasText(cursor)) {
            return null;
        }
        try {
            return Long.valueOf(new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8));
        } catch (Exception exception) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "游标参数不合法");
        }
    }

    private String hash(Object value) {
        return hash(toJson(value));
    }

    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(String.valueOf(value).getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder();
            for (byte item : bytes) {
                builder.append(String.format("%02x", item));
            }
            return builder.toString();
        } catch (Exception exception) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "请求摘要计算失败");
        }
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "JSON序列化失败");
        }
    }

    private <T> T readJson(String value, TypeReference<T> typeReference) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return objectMapper.readValue(value, typeReference);
        } catch (Exception ignored) {
            return null;
        }
    }
}
