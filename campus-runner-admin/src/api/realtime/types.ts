export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type WebSocketTicketRequest = {
  requestId: string
  clientType: 'ADMIN_WEB'
  deviceId?: string
}

export type WebSocketTicketVO = {
  ticket?: string
  wsUrl?: string
  wsPath?: string
  expireSeconds?: number
  expireTime?: string
  clientType?: string
  deviceId?: string
}

export type RealtimeConversationPageQueryParams = {
  pageNo: number
  pageSize: number
  conversationNo?: string
  conversationType?: string
  conversationStatus?: string
  orderId?: number
  orderNo?: string
  userId?: number
  runnerId?: number
  keyword?: string
  beginTime?: string
  endTime?: string
  lastMessageBeginTime?: string
  lastMessageEndTime?: string
}

export type RealtimeConversationPageVO = {
  id: number
  conversationNo?: string
  conversationType?: string
  conversationTypeText?: string
  orderId?: number
  orderNo?: string
  title?: string
  userId?: number
  userName?: string
  userAvatarUrl?: string
  runnerId?: number
  runnerName?: string
  runnerAvatarUrl?: string
  conversationStatus?: string
  conversationStatusText?: string
  lastMessageType?: string
  lastMessageTypeText?: string
  lastMessagePreview?: string
  lastMessageTime?: string
  userUnreadCount?: number
  runnerUnreadCount?: number
  unreadCount?: number
  version?: number
  createTime?: string
  updateTime?: string
}

export type RealtimeParticipantVO = {
  id: number
  conversationId?: number
  conversationNo?: string
  participantType?: string
  participantTypeText?: string
  participantId?: number
  participantNameSnapshot?: string
  avatarUrlSnapshot?: string
  lastReadMessageId?: number
  lastReadMessageNo?: string
  lastReadTime?: string
  unreadCount?: number
  participantStatus?: string
  participantStatusText?: string
}

export type ChatMessageVO = {
  id: number
  messageNo?: string
  conversationId?: number
  conversationNo?: string
  orderId?: number
  orderNo?: string
  senderType?: string
  senderTypeText?: string
  senderId?: number
  senderNameSnapshot?: string
  senderAvatarSnapshot?: string
  receiverType?: string
  receiverId?: number
  messageType?: string
  messageTypeText?: string
  content?: string
  fileId?: number
  fileUrl?: string
  fileName?: string
  longitude?: number | string
  latitude?: number | string
  accuracy?: number | string
  locationName?: string
  clientMessageId?: string
  messageStatus?: string
  messageStatusText?: string
  auditStatus?: string
  auditStatusText?: string
  recalledTime?: string
  recallReason?: string
  extraJson?: string
  mine?: boolean
  createTime?: string
}

export type ChatMessageCursorPageVO = {
  records: ChatMessageVO[]
  pageSize?: number
  nextCursorMessageId?: number
  prevCursorMessageId?: number
  hasMore?: boolean
}

export type ChatMessageCursorQueryParams = {
  cursorMessageId?: number
  direction?: 'BEFORE' | 'AFTER'
  pageSize: number
}

export type RealtimeModerationRecordVO = {
  id: number
  conversationId?: number
  conversationNo?: string
  messageId?: number
  messageNo?: string
  moderationType?: string
  moderationTypeText?: string
  beforeStatus?: string
  afterStatus?: string
  reason?: string
  adminId?: number
  adminNameSnapshot?: string
  snapshotJson?: string
  createTime?: string
}

export type RealtimeConversationDetailVO = RealtimeConversationPageVO & {
  muteReason?: string
  mutedBy?: number
  mutedByName?: string
  mutedTime?: string
  lastMessageId?: number
  lastMessageNo?: string
  participants?: RealtimeParticipantVO[]
  moderationRecords?: RealtimeModerationRecordVO[]
  recentMessages?: ChatMessageVO[]
}

export type RealtimeModerationRequest = {
  requestId: string
  moderationType: string
  messageId?: number
  reason: string
}

export type RealtimeOperationResultVO = {
  conversationId?: number
  conversationNo?: string
  messageId?: number
  messageNo?: string
  beforeStatus?: string
  afterStatus?: string
  operationTime?: string
  message?: string
}
