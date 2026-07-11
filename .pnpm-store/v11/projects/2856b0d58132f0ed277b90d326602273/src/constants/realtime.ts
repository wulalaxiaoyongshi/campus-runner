import type { RealtimeConversationPageVO, ChatMessageVO } from '@/api/realtime/types'

type TagType = 'success' | 'warning' | 'info' | 'primary' | 'danger'

export const REALTIME_PERMISSION = {
  QUERY: ['realtime:conversation:query', 'realtime:conversation'],
  MODERATE: ['realtime:conversation:moderate', 'realtime:conversation'],
  MESSAGE_AUDIT: ['realtime:message:audit', 'realtime:conversation']
}

export const CONVERSATION_TYPE_OPTIONS = [
  { label: '订单会话', value: 'ORDER' },
  { label: 'AI智能客服', value: 'AI_CUSTOMER_SERVICE' },
  { label: '人工客服', value: 'HUMAN_SERVICE' }
]

export const CONVERSATION_STATUS = {
  ACTIVE: 'ACTIVE',
  MUTED: 'MUTED',
  CLOSED: 'CLOSED',
  ARCHIVED: 'ARCHIVED'
} as const

export const CONVERSATION_STATUS_OPTIONS = [
  { label: '正常', value: CONVERSATION_STATUS.ACTIVE },
  { label: '已禁言', value: CONVERSATION_STATUS.MUTED },
  { label: '已关闭', value: CONVERSATION_STATUS.CLOSED },
  { label: '已归档', value: CONVERSATION_STATUS.ARCHIVED }
]

export const MESSAGE_TYPE_OPTIONS = [
  { label: '文本', value: 'TEXT' },
  { label: '图片', value: 'IMAGE' },
  { label: '文件', value: 'FILE' },
  { label: '位置', value: 'LOCATION' },
  { label: '订单卡片', value: 'ORDER_CARD' },
  { label: '系统通知', value: 'SYSTEM_NOTICE' }
]

export const MESSAGE_STATUS = {
  NORMAL: 'NORMAL',
  RECALLED: 'RECALLED',
  DELETED: 'DELETED'
} as const

export const MESSAGE_AUDIT_STATUS = {
  PASS: 'PASS',
  SENSITIVE: 'SENSITIVE',
  HIDDEN: 'HIDDEN'
} as const

export const MODERATION_TYPE = {
  MUTE: 'MUTE',
  UNMUTE: 'UNMUTE',
  CLOSE: 'CLOSE',
  HIDE_MESSAGE: 'HIDE_MESSAGE',
  RESTORE_MESSAGE: 'RESTORE_MESSAGE',
  WARN: 'WARN'
} as const

export const MODERATION_TYPE_OPTIONS = [
  { label: '禁言会话', value: MODERATION_TYPE.MUTE },
  { label: '解除禁言', value: MODERATION_TYPE.UNMUTE },
  { label: '关闭会话', value: MODERATION_TYPE.CLOSE },
  { label: '隐藏消息', value: MODERATION_TYPE.HIDE_MESSAGE },
  { label: '恢复消息', value: MODERATION_TYPE.RESTORE_MESSAGE },
  { label: '警告', value: MODERATION_TYPE.WARN }
]

const findLabel = (options: Array<{ label: string; value: string }>, value?: string) => {
  return options.find((item) => item.value === value)?.label || value || '-'
}

export const formatText = (value?: string | number | null) => {
  if (value === undefined || value === null || value === '') return '-'
  return String(value)
}

export const getConversationTypeText = (value?: string, fallback?: string) => {
  return fallback || findLabel(CONVERSATION_TYPE_OPTIONS, value)
}

export const getConversationStatusText = (value?: string, fallback?: string) => {
  return fallback || findLabel(CONVERSATION_STATUS_OPTIONS, value)
}

export const getMessageTypeText = (value?: string, fallback?: string) => {
  return fallback || findLabel(MESSAGE_TYPE_OPTIONS, value)
}

export const getModerationTypeText = (value?: string, fallback?: string) => {
  return fallback || findLabel(MODERATION_TYPE_OPTIONS, value)
}

export const getConversationStatusTagType = (status?: string): TagType => {
  if (status === CONVERSATION_STATUS.ACTIVE) return 'success'
  if (status === CONVERSATION_STATUS.MUTED) return 'warning'
  if (status === CONVERSATION_STATUS.CLOSED) return 'danger'
  return 'info'
}

export const getMessageStatusTagType = (status?: string): TagType => {
  if (status === MESSAGE_STATUS.NORMAL) return 'success'
  if (status === MESSAGE_STATUS.RECALLED) return 'warning'
  if (status === MESSAGE_STATUS.DELETED) return 'info'
  return 'info'
}

export const getAuditStatusTagType = (status?: string): TagType => {
  if (status === MESSAGE_AUDIT_STATUS.PASS) return 'success'
  if (status === MESSAGE_AUDIT_STATUS.SENSITIVE) return 'warning'
  if (status === MESSAGE_AUDIT_STATUS.HIDDEN) return 'danger'
  return 'info'
}

export const canMuteConversation = (row?: RealtimeConversationPageVO | null) => {
  return row?.conversationStatus === CONVERSATION_STATUS.ACTIVE
}

export const canUnmuteConversation = (row?: RealtimeConversationPageVO | null) => {
  return row?.conversationStatus === CONVERSATION_STATUS.MUTED
}

export const canCloseConversation = (row?: RealtimeConversationPageVO | null) => {
  return (
    row?.conversationStatus === CONVERSATION_STATUS.ACTIVE ||
    row?.conversationStatus === CONVERSATION_STATUS.MUTED
  )
}

export const canHideMessage = (message?: ChatMessageVO | null) => {
  return (
    !!message?.id &&
    message.messageStatus !== MESSAGE_STATUS.DELETED &&
    message.auditStatus !== MESSAGE_AUDIT_STATUS.HIDDEN
  )
}

export const canRestoreMessage = (message?: ChatMessageVO | null) => {
  return !!message?.id && message.auditStatus === MESSAGE_AUDIT_STATUS.HIDDEN
}
