const request = require('../utils/request')

function estimateEta(data) {
  return request({
    url: '/eta/estimate',
    method: 'POST',
    data
  })
}

const estimateBeforeOrder = estimateEta

function getOrderLatestEta(orderId) {
  return request({
    url: `/orders/${orderId}/eta`,
    method: 'GET'
  })
}

function getOrderEtaHistory(orderId, params) {
  return request({
    url: `/orders/${orderId}/eta-history`,
    method: 'GET',
    data: params
  })
}

module.exports = {
  estimateEta,
  estimateBeforeOrder,
  getOrderLatestEta,
  getOrderEtaHistory
}
