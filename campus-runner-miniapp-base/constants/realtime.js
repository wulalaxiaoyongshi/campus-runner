const { formatDateTime } = require('../utils/format')

const MESSAGE_TYPE = {
  TEXT: 'TEXT',
  IMAGE: 'IMAGE',
  FILE: 'FILE',
  LOCATION: 'LOCATION',
  ORDER_CARD: 'ORDER_CARD',
  SYSTEM_NOTICE: 'SYSTEM_NOTICE'
}

const MESSAGE_STATUS = {
  NORMAL: 'NORMAL',
  RECALLED: 'RECALLED',
  DELETED: 'DELETED'
}

const AUDIT_STATUS = {
  PASS: 'PASS',
  SENSITIVE: 'SENSITIVE',
  HIDDEN: 'HIDDEN'
}

const CONVERSATION_STATUS = {
  ACTIVE: 'ACTIVE',
  MUTED: 'MUTED',
  CLOSED: 'CLOSED',
  ARCHIVED: 'ARCHIVED'
}

const CONVERSATION_STATUS_TABS = [
  { label: '全部', value: '' },
  { label: '正常', value: CONVERSATION_STATUS.ACTIVE },
  { label: '已禁言', value: CONVERSATION_STATUS.MUTED },
  { label: '已关闭', value: CONVERSATION_STATUS.CLOSED },
  { label: '已归档', value: CONVERSATION_STATUS.ARCHIVED }
]

function fallbackText(value, fallback) {
  return value === undefined || value === null || value === '' ? fallback : value
}

function parseTime(value) {
  if (!value) return 0
  if (typeof value === 'number') return value
  const time = new Date(String(value).replace(/-/g, '/')).getTime()
  return Number.isNaN(time) ? 0 : time
}

function getConversationStatusClass(item) {
  const status = item && item.conversationStatus
  if (status === CONVERSATION_STATUS.ACTIVE) return 'status-success'
  if (status === CONVERSATION_STATUS.MUTED) return 'status-warning'
  if (status === CONVERSATION_STATUS.CLOSED) return 'status-danger'
  return 'status-muted'
}

function getMessageAuditClass(message) {
  const status = message && message.auditStatus
  if (status === AUDIT_STATUS.HIDDEN) return 'audit-hidden'
  if (status === AUDIT_STATUS.SENSITIVE) return 'audit-sensitive'
  return ''
}

function formatConversation(item) {
  const userUnread = Number((item && item.userUnreadCount) || 0)
  const runnerUnread = Number((item && item.runnerUnreadCount) || 0)
  const unread = Number((item && item.unreadCount) || 0)

  return {
    ...item,
    idKey: item.id || item.conversationId || item.conversationNo,
    displayTitle: fallbackText(item.title, item.orderNo ? `订单 ${item.orderNo}` : '会话'),
    statusClass: getConversationStatusClass(item),
    unreadCountDisplay: unread || userUnread || runnerUnread,
    lastMessageTimeText: formatDateTime(item.lastMessageTime),
    createTimeText: formatDateTime(item.createTime)
  }
}

function formatMessage(message) {
  const messageStatus = message.messageStatus || MESSAGE_STATUS.NORMAL
  const mine = !!message.mine
  const recalled = messageStatus === MESSAGE_STATUS.RECALLED
  const deleted = messageStatus === MESSAGE_STATUS.DELETED

  return {
    ...message,
    idKey: message.id || message.messageId || message.clientMessageId || message.localId,
    mine,
    recalled,
    deleted,
    auditClass: getMessageAuditClass(message),
    createTimeText: formatDateTime(message.createTime),
    canRecall: canRecallMessage(message)
  }
}

function canRecallMessage(message) {
  if (!message || !message.mine) return false
  if (message.messageStatus && message.messageStatus !== MESSAGE_STATUS.NORMAL) return false
  if (!message.id && !message.messageId) return false

  const createTime = parseTime(message.createTime)
  if (!createTime) return false

  return Date.now() - createTime <= 2 * 60 * 1000
}

function formatLocation(location) {
  if (!location) return null

  return {
    ...location,
    reportTimeText: formatDateTime(location.reportTime),
    speedText: location.speed === undefined || location.speed === null ? '-' : `${location.speed} m/s`,
    accuracyText: location.accuracy === undefined || location.accuracy === null ? '-' : `${location.accuracy} m`
  }
}

function formatTrackList(trackList) {
  const tracks = Array.isArray(trackList && trackList.tracks) ? trackList.tracks : []

  return {
    ...trackList,
    tracks: tracks.map((item) => ({
      ...item,
      reportTimeText: formatDateTime(item.reportTime)
    }))
  }
}

module.exports = {
  MESSAGE_TYPE,
  MESSAGE_STATUS,
  AUDIT_STATUS,
  CONVERSATION_STATUS,
  CONVERSATION_STATUS_TABS,
  canRecallMessage,
  formatConversation,
  formatMessage,
  formatLocation,
  formatTrackList
}
