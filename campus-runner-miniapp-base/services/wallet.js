const request = require('../utils/request')

/**
 * @typedef {Object} AppWalletVO
 * @property {number} walletId
 * @property {string} accountNo
 * @property {number} userId
 * @property {number|string} availableBalance
 * @property {number|string} frozenBalance
 * @property {number|string} totalIncome
 * @property {number|string} totalWithdraw
 * @property {number} accountStatus
 * @property {string} accountStatusText
 * @property {string} createTime
 * @property {string} updateTime
 */

/**
 * @typedef {Object} AppWalletFlowPageQueryDTO
 * @property {number} pageNo
 * @property {number} pageSize
 * @property {number=} flowType
 * @property {string=} beginTime
 * @property {string=} endTime
 */

/**
 * @typedef {Object} AppWalletFlowVO
 * @property {number} flowId
 * @property {string} flowNo
 * @property {number} relatedOrderId
 * @property {string} relatedOrderNo
 * @property {number} relatedWithdrawId
 * @property {string} bizNo
 * @property {number} flowType
 * @property {string} flowTypeText
 * @property {number} direction
 * @property {string} directionText
 * @property {number|string} amount
 * @property {number|string} availableBefore
 * @property {number|string} availableAfter
 * @property {number|string} frozenBefore
 * @property {number|string} frozenAfter
 * @property {number} flowStatus
 * @property {string} flowStatusText
 * @property {string} remark
 * @property {string} createTime
 */

function getMyWallet() {
  return request({
    url: '/wallet',
    method: 'GET'
  })
}

function getMyWalletFlows(params) {
  return request({
    url: '/wallet/flows',
    method: 'GET',
    data: params || {}
  })
}

module.exports = {
  getMyWallet,
  getMyWalletFlows
}
