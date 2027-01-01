package com.campus.runner.modules.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.ai.dto.HumanServiceCloseRequest;
import com.campus.runner.modules.ai.dto.HumanServiceConversationPageQueryDTO;
import com.campus.runner.modules.ai.dto.HumanServiceReplyRequest;
import com.campus.runner.modules.ai.dto.HumanServiceTakeoverRequest;
import com.campus.runner.modules.ai.dto.HumanServiceTransferRequest;
import com.campus.runner.modules.ai.dto.UnansweredQuestionPageQueryDTO;
import com.campus.runner.modules.ai.entity.AiHumanHandoff;
import com.campus.runner.modules.ai.entity.AiMessage;
import com.campus.runner.modules.ai.entity.AiSession;
import com.campus.runner.modules.ai.entity.AiUnansweredQuestion;
import com.campus.runner.modules.ai.enums.AiCustomerContentTypeEnum;
import com.campus.runner.modules.ai.enums.AiCustomerMessageRoleEnum;
import com.campus.runner.modules.ai.enums.AiCustomerMessageStatusEnum;
import com.campus.runner.modules.ai.enums.AiHandoffReasonEnum;
import com.campus.runner.modules.ai.enums.HumanServiceConversationStatusEnum;
import com.campus.runner.modules.ai.enums.HumanServicePriorityEnum;
import com.campus.runner.modules.ai.enums.HumanServiceResolutionCodeEnum;
import com.campus.runner.modules.ai.mapper.AiHumanHandoffMapper;
import com.campus.runner.modules.ai.mapper.AiMessageMapper;
import com.campus.runner.modules.ai.mapper.AiSessionMapper;
import com.campus.runner.modules.ai.mapper.AiUnansweredQuestionMapper;
import com.campus.runner.modules.ai.service.AdminAiCustomerService;
import com.campus.runner.modules.ai.support.AiCustomerServiceNoGenerator;
import com.campus.runner.modules.ai.vo.AiCustomerMessageVO;
import com.campus.runner.modules.ai.vo.HumanServiceConversationVO;
import com.campus.runner.modules.ai.vo.UnansweredQuestionVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AdminAiCustomerServiceImpl implements AdminAiCustomerService {

    private static final int SESSION_STATUS_CLOSED = 2;
    private static final int HUMAN_STATUS_ACTIVE = 2;
    private static final int HUMAN_STATUS_CLOSED = 3;

    private final AiHumanHandoffMapper aiHumanHandoffMapper;
    private final AiMessageMapper aiMessageMapper;
    private final AiSessionMapper aiSessionMapper;
    private final AiUnansweredQuestionMapper aiUnansweredQuestionMapper;
    private final AdminUserMapper adminUserMapper;
    private final SysUserMapper sysUserMapper;
    private final IdempotentService idempotentService;
    private final ObjectMapper objectMapper;

    @Override
    public PageResult<HumanServiceConversationVO> pageConversations(HumanServiceConversationPageQueryDTO query) {
        long pageNo = safePageNo(query.getPageNo());
        long pageSize = safePageSize(query.getPageSize());

        LambdaQueryWrapper<AiHumanHandoff> wrapper = new LambdaQueryWrapper<AiHumanHandoff>()
                .orderByDesc(AiHumanHandoff::getUpdateTime);
        if (StringUtils.hasText(query.getConversationNo())) {
            wrapper.like(AiHumanHandoff::getConversationNo, query.getConversationNo());
        }
        if (query.getSessionId() != null) {
            wrapper.eq(AiHumanHandoff::getSessionId, query.getSessionId());
        }
        if (query.getUserId() != null) {
            wrapper.eq(AiHumanHandoff::getUserId, query.getUserId());
        }
        if (query.getOrderId() != null) {
            wrapper.eq(AiHumanHandoff::getOrderId, query.getOrderId());
        }
        if (StringUtils.hasText(query.getOrderNo())) {
            wrapper.like(AiHumanHandoff::getOrderNo, query.getOrderNo());
        }
        if (StringUtils.hasText(query.getStatus())) {
            wrapper.eq(AiHumanHandoff::getStatus, query.getStatus());
        }
        if (query.getAgentAdminId() != null) {
            wrapper.eq(AiHumanHandoff::getAgentAdminId, query.getAgentAdminId());
        }
        if (StringUtils.hasText(query.getPriority())) {
            wrapper.eq(AiHumanHandoff::getPriority, query.getPriority());
        }
        if (query.getBeginTime() != null) {
            wrapper.ge(AiHumanHandoff::getCreateTime, query.getBeginTime());
        }
        if (query.getEndTime() != null) {
            wrapper.le(AiHumanHandoff::getCreateTime, query.getEndTime());
        }

        Page<AiHumanHandoff> page = aiHumanHandoffMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return PageResult.of(
                page.getRecords().stream().map(item -> toConversationVO(item, false)).toList(),
                page.getTotal(),
                pageNo,
                pageSize
        );
    }

    @Override
    public HumanServiceConversationVO getConversationDetail(Long conversationId) {
        return toConversationVO(loadConversation(conversationId), true);
    }

    @Override
    @Transactional
    public HumanServiceConversationVO takeover(Long conversationId, HumanServiceTakeoverRequest request) {
        Long adminId = currentAdminId();
        return idempotentService.execute(
                "AI_HUMAN_TAKEOVER:" + adminId + ":" + conversationId + ":" + request.getRequestId(),
                IdempotentBizTypeEnum.AI_HUMAN_TAKEOVER.getCode(),
                conversationId,
                null,
                hash(request),
                LocalDateTime.now().plusHours(2),
                adminId,
                HumanServiceConversationVO.class,
                () -> doTakeover(conversationId, request, adminId)
        );
    }

    @Override
    @Transactional
    public HumanServiceConversationVO reply(Long conversationId, HumanServiceReplyRequest request) {
        Long adminId = currentAdminId();
        return idempotentService.execute(
                "AI_HUMAN_REPLY:" + adminId + ":" + conversationId + ":" + request.getRequestId(),
                IdempotentBizTypeEnum.AI_HUMAN_REPLY.getCode(),
                conversationId,
                null,
                hash(request),
                LocalDateTime.now().plusHours(2),
                adminId,
                HumanServiceConversationVO.class,
                () -> doReply(conversationId, request, adminId)
        );
    }

    @Override
    @Transactional
    public HumanServiceConversationVO transfer(Long conversationId, HumanServiceTransferRequest request) {
        Long adminId = currentAdminId();
        return idempotentService.execute(
                "AI_HUMAN_TRANSFER:" + adminId + ":" + conversationId + ":" + request.getRequestId(),
                IdempotentBizTypeEnum.AI_HUMAN_TRANSFER.getCode(),
                conversationId,
                null,
                hash(request),
                LocalDateTime.now().plusHours(2),
                adminId,
                HumanServiceConversationVO.class,
                () -> doTransfer(conversationId, request, adminId)
        );
    }

    @Override
    @Transactional
    public HumanServiceConversationVO close(Long conversationId, HumanServiceCloseRequest request) {
        Long adminId = currentAdminId();
        return idempotentService.execute(
                "AI_HUMAN_CLOSE:" + adminId + ":" + conversationId + ":" + request.getRequestId(),
                IdempotentBizTypeEnum.AI_HUMAN_CLOSE.getCode(),
                conversationId,
                null,
                hash(request),
                LocalDateTime.now().plusHours(2),
                adminId,
                HumanServiceConversationVO.class,
                () -> doClose(conversationId, request, adminId)
        );
    }

    @Override
    public PageResult<UnansweredQuestionVO> pageUnansweredQuestions(UnansweredQuestionPageQueryDTO query) {
        long pageNo = safePageNo(query.getPageNo());
        long pageSize = safePageSize(query.getPageSize());
        LambdaQueryWrapper<AiUnansweredQuestion> wrapper = new LambdaQueryWrapper<AiUnansweredQuestion>()
                .orderByDesc(AiUnansweredQuestion::getLastOccurredAt);
        if (StringUtils.hasText(query.getReason())) {
            wrapper.eq(AiUnansweredQuestion::getReason, query.getReason());
        }
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(item -> item.like(AiUnansweredQuestion::getNormalizedQuestion, query.getKeyword())
                    .or()
                    .like(AiUnansweredQuestion::getSampleQuestion, query.getKeyword()));
        }
        if (query.getBeginTime() != null) {
            wrapper.ge(AiUnansweredQuestion::getCreateTime, query.getBeginTime());
        }
        if (query.getEndTime() != null) {
            wrapper.le(AiUnansweredQuestion::getCreateTime, query.getEndTime());
        }
        Page<AiUnansweredQuestion> page = aiUnansweredQuestionMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return PageResult.of(
                page.getRecords().stream().map(this::toUnansweredVO).toList(),
                page.getTotal(),
                pageNo,
                pageSize
        );
    }

    private HumanServiceConversationVO doTakeover(Long conversationId, HumanServiceTakeoverRequest request, Long adminId) {
        AiHumanHandoff handoff = loadConversationForUpdate(conversationId);
        ensureVersion(handoff, request.getVersion());
        if (!HumanServiceConversationStatusEnum.WAITING.getCode().equals(handoff.getStatus())
                && !HumanServiceConversationStatusEnum.TRANSFERRED.getCode().equals(handoff.getStatus())) {
            throw new BusinessException(ErrorCodeEnum.AI_HUMAN_CONVERSATION_STATUS_NOT_ALLOWED);
        }
        AdminUser admin = adminUserMapper.selectById(adminId);
        handoff.setStatus(HumanServiceConversationStatusEnum.ACTIVE.getCode());
        handoff.setAgentAdminId(adminId);
        handoff.setAgentAdminName(adminName(admin));
        handoff.setTakeoverTime(LocalDateTime.now());
        handoff.setVersion(handoff.getVersion() + 1);
        aiHumanHandoffMapper.updateById(handoff);

        AiSession session = aiSessionMapper.selectById(handoff.getSessionId());
        if (session != null) {
            session.setHumanStatus(HUMAN_STATUS_ACTIVE);
            aiSessionMapper.updateById(session);
        }
        return toConversationVO(handoff, true);
    }

    private HumanServiceConversationVO doReply(Long conversationId, HumanServiceReplyRequest request, Long adminId) {
        AiHumanHandoff handoff = loadConversationForUpdate(conversationId);
        if (!HumanServiceConversationStatusEnum.ACTIVE.getCode().equals(handoff.getStatus())) {
            throw new BusinessException(ErrorCodeEnum.AI_HUMAN_CONVERSATION_STATUS_NOT_ALLOWED);
        }
        AdminUser admin = adminUserMapper.selectById(adminId);
        if (handoff.getAgentAdminId() == null) {
            handoff.setAgentAdminId(adminId);
            handoff.setAgentAdminName(adminName(admin));
        }
        if (handoff.getFirstResponseTime() == null) {
            handoff.setFirstResponseTime(LocalDateTime.now());
        }

        AiSession session = aiSessionMapper.selectById(handoff.getSessionId());
        createAdminMessage(session, handoff, request, adminId, adminName(admin));
        handoff.setVersion(handoff.getVersion() + 1);
        aiHumanHandoffMapper.updateById(handoff);
        return toConversationVO(handoff, true);
    }

    private HumanServiceConversationVO doTransfer(Long conversationId, HumanServiceTransferRequest request, Long adminId) {
        AiHumanHandoff handoff = loadConversationForUpdate(conversationId);
        ensureVersion(handoff, request.getVersion());
        if (!HumanServiceConversationStatusEnum.isOpen(handoff.getStatus())) {
            throw new BusinessException(ErrorCodeEnum.AI_HUMAN_CONVERSATION_STATUS_NOT_ALLOWED);
        }
        AdminUser target = adminUserMapper.selectById(request.getTargetAgentAdminId());
        if (target == null) {
            throw new BusinessException(ErrorCodeEnum.AI_HUMAN_TARGET_ADMIN_INVALID);
        }
        handoff.setStatus(HumanServiceConversationStatusEnum.TRANSFERRED.getCode());
        handoff.setAgentAdminId(request.getTargetAgentAdminId());
        handoff.setAgentAdminName(adminName(target));
        handoff.setTransferTime(LocalDateTime.now());
        handoff.setSummary(request.getReason());
        handoff.setVersion(handoff.getVersion() + 1);
        aiHumanHandoffMapper.updateById(handoff);
        return toConversationVO(handoff, true);
    }

    private HumanServiceConversationVO doClose(Long conversationId, HumanServiceCloseRequest request, Long adminId) {
        AiHumanHandoff handoff = loadConversationForUpdate(conversationId);
        ensureVersion(handoff, request.getVersion());
        if (!HumanServiceConversationStatusEnum.isOpen(handoff.getStatus())) {
            throw new BusinessException(ErrorCodeEnum.AI_HUMAN_CONVERSATION_STATUS_NOT_ALLOWED);
        }
        if (!HumanServiceResolutionCodeEnum.isValid(request.getResolutionCode())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "处理结果类型不合法");
        }
        handoff.setStatus(HumanServiceConversationStatusEnum.RESOLVED.getCode());
        handoff.setResolutionCode(request.getResolutionCode());
        handoff.setResolution(request.getResolution());
        handoff.setCloseTime(LocalDateTime.now());
        handoff.setOpenFlag(0);
        handoff.setVersion(handoff.getVersion() + 1);
        aiHumanHandoffMapper.updateById(handoff);

        AiSession session = aiSessionMapper.selectById(handoff.getSessionId());
        if (session != null) {
            session.setSessionStatus(SESSION_STATUS_CLOSED);
            session.setHumanStatus(HUMAN_STATUS_CLOSED);
            aiSessionMapper.updateById(session);
        }
        return toConversationVO(handoff, true);
    }

    private void createAdminMessage(
            AiSession session,
            AiHumanHandoff handoff,
            HumanServiceReplyRequest request,
            Long adminId,
            String adminName) {
        if (session == null) {
            throw new BusinessException(ErrorCodeEnum.AI_CUSTOMER_SESSION_NOT_FOUND);
        }
        AiMessage message = new AiMessage();
        message.setSchoolId(session.getSchoolId());
        message.setCampusId(session.getCampusId());
        message.setMessageNo(AiCustomerServiceNoGenerator.messageNo());
        message.setSessionId(session.getId());
        message.setSessionNo(session.getSessionNo());
        message.setUserId(session.getUserId());
        message.setAdminId(adminId);
        message.setRole(AiCustomerMessageRoleEnum.HUMAN_AGENT.getCode());
        message.setContentType(AiCustomerContentTypeEnum.TEXT.getCode());
        message.setContent(request.getContent());
        message.setContentPreview(preview(request.getContent()));
        message.setFileIdsJson(toJson(request.getFileIds()));
        message.setMessageStatus(AiCustomerMessageStatusEnum.SUCCESS.getCode());
        message.setRequestId(request.getRequestId());
        message.setIdempotencyKey(request.getRequestId());
        message.setRequestHash(hash(request));
        message.setVersion(0);
        aiMessageMapper.insert(message);

        session.setLastMessageId(message.getId());
        session.setLastMessageTime(message.getCreateTime());
        session.setHumanStatus(HUMAN_STATUS_ACTIVE);
        aiSessionMapper.updateById(session);
    }

    private AiHumanHandoff loadConversation(Long conversationId) {
        AiHumanHandoff handoff = aiHumanHandoffMapper.selectById(conversationId);
        if (handoff == null) {
            throw new BusinessException(ErrorCodeEnum.AI_HUMAN_CONVERSATION_NOT_FOUND);
        }
        return handoff;
    }

    private AiHumanHandoff loadConversationForUpdate(Long conversationId) {
        AiHumanHandoff handoff = aiHumanHandoffMapper.selectByIdForUpdate(conversationId);
        if (handoff == null) {
            throw new BusinessException(ErrorCodeEnum.AI_HUMAN_CONVERSATION_NOT_FOUND);
        }
        return handoff;
    }

    private void ensureVersion(AiHumanHandoff handoff, Integer version) {
        if (!Objects.equals(handoff.getVersion(), version)) {
            throw new BusinessException(ErrorCodeEnum.AI_HUMAN_CONVERSATION_CONCURRENT_CHANGED);
        }
    }

    private HumanServiceConversationVO toConversationVO(AiHumanHandoff handoff, boolean withMessages) {
        SysUser user = handoff.getUserId() == null ? null : sysUserMapper.selectById(handoff.getUserId());
        List<AiCustomerMessageVO> recentMessages = null;
        if (withMessages) {
            recentMessages = aiMessageMapper.selectList(new LambdaQueryWrapper<AiMessage>()
                            .eq(AiMessage::getSessionId, handoff.getSessionId())
                            .orderByDesc(AiMessage::getId)
                            .last("LIMIT 30"))
                    .stream()
                    .sorted((a, b) -> Long.compare(a.getId(), b.getId()))
                    .map(this::toMessageVO)
                    .toList();
        }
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
                .recentMessages(recentMessages)
                .version(handoff.getVersion())
                .createTime(handoff.getCreateTime())
                .updateTime(handoff.getUpdateTime())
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
                .citations(readJson(message.getCitationsJson(), new TypeReference<List<java.util.Map<String, Object>>>() {}))
                .toolCalls(readJson(message.getToolCallsJson(), new TypeReference<List<java.util.Map<String, Object>>>() {}))
                .suggestedQuestions(readJson(message.getSuggestedQuestionsJson(), new TypeReference<List<String>>() {}))
                .tokenCount(message.getTokenCount())
                .latencyMs(message.getLatencyMs())
                .errorMessage(message.getErrorMessage())
                .createTime(message.getCreateTime())
                .build();
    }

    private UnansweredQuestionVO toUnansweredVO(AiUnansweredQuestion item) {
        return UnansweredQuestionVO.builder()
                .questionId(item.getId())
                .normalizedQuestion(item.getNormalizedQuestion())
                .sampleQuestion(item.getSampleQuestion())
                .occurrenceCount(item.getOccurrenceCount())
                .lastOccurredAt(item.getLastOccurredAt())
                .reason(item.getReason())
                .suggestedAction(item.getSuggestedAction())
                .build();
    }

    private String priorityName(String priority) {
        for (HumanServicePriorityEnum item : HumanServicePriorityEnum.values()) {
            if (item.getCode().equals(priority)) {
                return item.getDesc();
            }
        }
        return "-";
    }

    private Long currentAdminId() {
        return Long.valueOf(String.valueOf(StpKit.ADMIN.getLoginId()));
    }

    private String adminName(AdminUser admin) {
        if (admin == null) {
            return null;
        }
        return StringUtils.hasText(admin.getRealName()) ? admin.getRealName() : admin.getUsername();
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

    private String preview(String content) {
        if (!StringUtils.hasText(content)) {
            return "";
        }
        String value = content.trim().replaceAll("\\s+", " ");
        return value.length() <= 80 ? value : value.substring(0, 80);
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
