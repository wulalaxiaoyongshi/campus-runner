import request from '@/axios'
import type {
  ChatMessageCursorPageVO,
  ChatMessageCursorQueryParams,
  PageResult,
  RealtimeConversationDetailVO,
  RealtimeConversationPageQueryParams,
  RealtimeConversationPageVO,
  RealtimeModerationRequest,
  RealtimeOperationResultVO,
  WebSocketTicketRequest,
  WebSocketTicketVO
} from './types'

export const createAdminWebSocketTicket = (
  data: WebSocketTicketRequest
): Promise<IResponse<WebSocketTicketVO>> => {
  return request.post({
    url: '/realtime/ws-tickets',
    data
  })
}

export const pageRealtimeConversations = (
  params: RealtimeConversationPageQueryParams
): Promise<IResponse<PageResult<RealtimeConversationPageVO>>> => {
  return request.get({
    url: '/realtime/conversations',
    params
  })
}

export const getRealtimeConversationDetail = (
  conversationId: number
): Promise<IResponse<RealtimeConversationDetailVO>> => {
  return request.get({
    url: `/realtime/conversations/${conversationId}`
  })
}

export const pageRealtimeMessages = (
  conversationId: number,
  params: ChatMessageCursorQueryParams
): Promise<IResponse<ChatMessageCursorPageVO>> => {
  return request.get({
    url: `/realtime/conversations/${conversationId}/messages`,
    params
  })
}

export const moderateRealtimeConversation = (
  conversationId: number,
  data: RealtimeModerationRequest
): Promise<IResponse<RealtimeOperationResultVO>> => {
  return request.post({
    url: `/realtime/conversations/${conversationId}/moderation`,
    data
  })
}
