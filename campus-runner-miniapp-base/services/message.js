const request = require('../utils/request')

/**
 * @typedef {Object} AppMessagePageQueryDTO
 * @property {number} pageNo
 * @property {number} pageSize
 * @property {number=} readStatus
 */

/**
 * @typedef {Object} AppMessageVO
 * @property {number} messageId
 * @property {number} messageType
 * @property {string} messageTypeText
 * @property {string} messageTitle
 * @property {string} messageContent
 * @property {number} bizType
 * @property {string} bizTypeText
 * @property {number} bizId
 * @property {string} bizNo
 * @property {number} readStatus
 * @property {string} readStatusText
 * @property {string} readTime
 * @property {string} createTime
 */

function getMyMessages(params) {
  return request({
    url: '/messages',
    method: 'GET',
    data: params || {}
  })
}

function markMessageRead(messageId) {
  return request({
    url: `/messages/${messageId}/read`,
    method: 'PATCH'
  })
}

function markAllMessagesRead() {
  return request({
    url: '/messages/read-all',
    method: 'PATCH'
  })
}

module.exports = {
  getMyMessages,
  markMessageRead,
  markAllMessagesRead
}
