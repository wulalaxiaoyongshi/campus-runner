import request from '@/axios'
import type {
  HumanServiceCloseRequest,
  HumanServiceConversationPageQueryParams,
  HumanServiceConversationVO,
  HumanServiceReplyRequest,
  HumanServiceTakeoverRequest,
  HumanServiceTransferRequest,
  PageResult,
  UnansweredQuestionPageQueryParams,
  UnansweredQuestionVO
} from './types'

export const pageHumanServiceConversations = (
  params: HumanServiceConversationPageQueryParams
): Promise<IResponse<PageResult<HumanServiceConversationVO>>> => {
  return request.get({
    url: '/ai/customer-service/conversations',
    params
  })
}

export const getHumanServiceConversation = (
  conversationId: number
): Promise<IResponse<HumanServiceConversationVO>> => {
  return request.get({
    url: `/ai/customer-service/conversations/${conversationId}`
  })
}

export const takeoverHumanServiceConversation = (
  conversationId: number,
  data: HumanServiceTakeoverRequest
): Promise<IResponse<HumanServiceConversationVO>> => {
  return request.post({
    url: `/ai/customer-service/conversations/${conversationId}/takeover`,
    data
  })
}

export const replyHumanServiceConversation = (
  conversationId: number,
  data: HumanServiceReplyRequest
): Promise<IResponse<unknown>> => {
  return request.post({
    url: `/ai/customer-service/conversations/${conversationId}/reply`,
    data
  })
}

export const transferHumanServiceConversation = (
  conversationId: number,
  data: HumanServiceTransferRequest
): Promise<IResponse<HumanServiceConversationVO>> => {
  return request.post({
    url: `/ai/customer-service/conversations/${conversationId}/transfer`,
    data
  })
}

export const closeHumanServiceConversation = (
  conversationId: number,
  data: HumanServiceCloseRequest
): Promise<IResponse<HumanServiceConversationVO>> => {
  return request.post({
    url: `/ai/customer-service/conversations/${conversationId}/close`,
    data
  })
}

export const pageAiUnansweredQuestions = (
  params: UnansweredQuestionPageQueryParams
): Promise<IResponse<PageResult<UnansweredQuestionVO>>> => {
  return request.get({
    url: '/ai/unanswered-questions',
    params
  })
}
