const MESSAGE_READ_STATUS = {
  UNREAD: 0,
  READ: 1
}

const MESSAGE_READ_TABS = [
  { label: '全部', value: '' },
  { label: '未读', value: MESSAGE_READ_STATUS.UNREAD },
  { label: '已读', value: MESSAGE_READ_STATUS.READ }
]

const MESSAGE_BIZ_TYPE = {
  NONE: 0,
  ORDER: 1,
  RUNNER_APPLICATION: 2,
  WITHDRAW: 3,
  COMPLAINT: 4
}

function getReadStatusText(item) {
  if (!item) return '-'
  if (item.readStatusText) return item.readStatusText
  return item.readStatus === MESSAGE_READ_STATUS.READ ? '已读' : '未读'
}

function getMessageTypeText(item) {
  if (!item) return '消息'
  return item.messageTypeText || '消息'
}

module.exports = {
  MESSAGE_READ_STATUS,
  MESSAGE_READ_TABS,
  MESSAGE_BIZ_TYPE,
  getReadStatusText,
  getMessageTypeText
}
