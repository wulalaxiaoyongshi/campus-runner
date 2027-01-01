package com.campus.runner.modules.ai.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.ai.dto.AiCustomerChatRequest;
import com.campus.runner.modules.ai.dto.AiCustomerMessageCursorQueryDTO;
import com.campus.runner.modules.ai.dto.AiCustomerSessionCreateRequest;
import com.campus.runner.modules.ai.dto.AiCustomerSessionPageQueryDTO;
import com.campus.runner.modules.ai.dto.AiHandoffRequest;
import com.campus.runner.modules.ai.dto.AiMessageFeedbackRequest;
import com.campus.runner.modules.ai.vo.AiCustomerChatResponseVO;
import com.campus.runner.modules.ai.vo.AiCustomerMessageCursorPageVO;
import com.campus.runner.modules.ai.vo.AiCustomerSessionVO;
import com.campus.runner.modules.ai.vo.HumanServiceConversationVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface AppAiCustomerService {

    AiCustomerSessionVO createSession(AiCustomerSessionCreateRequest request);

    PageResult<AiCustomerSessionVO> pageMySessions(AiCustomerSessionPageQueryDTO query);

    AiCustomerSessionVO getMySessionDetail(Long sessionId);

    void closeMySession(Long sessionId);

    AiCustomerChatResponseVO chat(Long sessionId, AiCustomerChatRequest request);

    SseEmitter streamChat(Long sessionId, AiCustomerChatRequest request);

    AiCustomerMessageCursorPageVO pageMessages(Long sessionId, AiCustomerMessageCursorQueryDTO query);

    HumanServiceConversationVO requestHandoff(Long sessionId, AiHandoffRequest request);

    void feedback(Long messageId, AiMessageFeedbackRequest request);
}
