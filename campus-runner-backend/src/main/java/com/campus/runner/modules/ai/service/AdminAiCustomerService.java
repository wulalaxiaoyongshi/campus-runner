package com.campus.runner.modules.ai.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.ai.dto.HumanServiceCloseRequest;
import com.campus.runner.modules.ai.dto.HumanServiceConversationPageQueryDTO;
import com.campus.runner.modules.ai.dto.HumanServiceReplyRequest;
import com.campus.runner.modules.ai.dto.HumanServiceTakeoverRequest;
import com.campus.runner.modules.ai.dto.HumanServiceTransferRequest;
import com.campus.runner.modules.ai.dto.UnansweredQuestionPageQueryDTO;
import com.campus.runner.modules.ai.vo.HumanServiceConversationVO;
import com.campus.runner.modules.ai.vo.UnansweredQuestionVO;

public interface AdminAiCustomerService {

    PageResult<HumanServiceConversationVO> pageConversations(HumanServiceConversationPageQueryDTO query);

    HumanServiceConversationVO getConversationDetail(Long conversationId);

    HumanServiceConversationVO takeover(Long conversationId, HumanServiceTakeoverRequest request);

    HumanServiceConversationVO reply(Long conversationId, HumanServiceReplyRequest request);

    HumanServiceConversationVO transfer(Long conversationId, HumanServiceTransferRequest request);

    HumanServiceConversationVO close(Long conversationId, HumanServiceCloseRequest request);

    PageResult<UnansweredQuestionVO> pageUnansweredQuestions(UnansweredQuestionPageQueryDTO query);
}
