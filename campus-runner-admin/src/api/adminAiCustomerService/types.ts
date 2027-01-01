export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type HumanServiceConversationPageQueryParams = {
  pageNo: number
  pageSize: number
  conversationNo?: string
  sessionId?: number
  status?: string
  priority?: string
  agentAdminId?: number
  userId?: number
  orderId?: number
  orderNo?: string
  beginTime?: string
  endTime?: string
}

export type AiCustomerMessageVO = {
  messageId: number
  sessionId?: number
  role?: string
  roleName?: string
  senderType?: string
  senderId?: number
  senderName?: string
  contentType?: string
  content?: string
  contentPreview?: string
  fileIds?: number[]
  messageStatus?: string
  messageStatusName?: string
  citations?: Array<Record<string, unknown>>
  toolCalls?: Array<Record<string, unknown>>
  suggestedQuestions?: string[]
  feedbackType?: string
  tokenCount?: number
  latencyMs?: number
  errorMessage?: string
  createTime?: string
}

export type HumanServiceConversationVO = {
  conversationId: number
  sessionId?: number
  sessionNo?: string
  conversationNo?: string
  status?: string
  statusName?: string
  priority?: string
  priorityName?: string
  reason?: string
  reasonName?: string
  description?: string
  summary?: string
  userId?: number
  userName?: string
  orderId?: number
  orderNo?: string
  agentAdminId?: number
  agentAdminName?: string
  title?: string
  lastMessagePreview?: string
  lastMessageTime?: string
  waitSeconds?: number
  firstResponseTime?: string
  takeoverTime?: string
  transferTime?: string
  closeTime?: string
  resolutionCode?: string
  resolution?: string
  version?: number
  recentMessages?: AiCustomerMessageVO[]
  messages?: AiCustomerMessageVO[]
  createTime?: string
  updateTime?: string
}

export type HumanServiceTakeoverRequest = {
  requestId: string
  version: number
}

export type HumanServiceReplyRequest = {
  requestId: string
  clientMessageId: string
  content: string
  fileIds?: number[]
}

export type HumanServiceTransferRequest = {
  requestId: string
  targetAgentAdminId: number
  reason: string
  version: number
}

export type HumanServiceCloseRequest = {
  requestId: string
  resolutionCode: string
  resolution: string
  version: number
}

export type UnansweredQuestionPageQueryParams = {
  pageNo: number
  pageSize: number
  reason?: string
  keyword?: string
  beginTime?: string
  endTime?: string
}

export type UnansweredQuestionVO = {
  questionId: number
  normalizedQuestion?: string
  sampleQuestion?: string
  occurrenceCount?: number
  lastOccurredAt?: string
  reason?: string
  suggestedAction?: string
}
