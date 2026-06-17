const request = require('../utils/request')

/**
 * @typedef {Object} AppWithdrawPageQueryDTO
 * @property {number} pageNo
 * @property {number} pageSize
 * @property {number=} withdrawStatus
 * @property {string=} beginTime
 * @property {string=} endTime
 */

/**
 * @typedef {Object} WithdrawApplyDTO
 * @property {string} requestId
 * @property {number|string} withdrawAmount
 * @property {number} withdrawAccountType
 * @property {string=} accountName
 * @property {string=} accountNo
 */

/**
 * @typedef {Object} AppWithdrawVO
 * @property {number} withdrawId
 * @property {string} withdrawNo
 * @property {number} userId
 * @property {number|string} withdrawAmount
 * @property {number|string} withdrawFee
 * @property {number|string} actualArrivalAmount
 * @property {number} withdrawAccountType
 * @property {string} withdrawAccountTypeText
 * @property {string} accountName
 * @property {string} accountNoMasked
 * @property {number} withdrawStatus
 * @property {string} withdrawStatusText
 * @property {string} rejectReason
 * @property {string} failReason
 * @property {string} auditTime
 * @property {string} completeTime
 * @property {string} remark
 * @property {string} createTime
 * @property {string} updateTime
 */

function getMyWithdraws(params) {
  return request({
    url: '/withdraws',
    method: 'GET',
    data: params || {}
  })
}

function applyWithdraw(data) {
  return request({
    url: '/withdraws',
    method: 'POST',
    data
  })
}

module.exports = {
  getMyWithdraws,
  applyWithdraw
}
