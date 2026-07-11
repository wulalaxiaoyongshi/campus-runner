const request = require('../utils/request')
const { createRequestId } = require('../utils/request-id')

function withRequestId(data, prefix) {
  const payload = {
    ...(data || {})
  }

  if (!payload.requestId) {
    payload.requestId = `${prefix}-${createRequestId()}`
  }

  return payload
}

function submitRiskAppeal(data) {
  return request({
    url: '/risk/appeals',
    method: 'POST',
    data: withRequestId(data, 'risk-appeal')
  })
}

function getMyRiskAppeals(params) {
  return request({
    url: '/risk/appeals',
    method: 'GET',
    data: params
  })
}

function reportDeviceContext(data) {
  return request({
    url: '/risk/device-context',
    method: 'POST',
    data: withRequestId(data, 'risk-device'),
    silent: true
  })
}

module.exports = {
  submitRiskAppeal,
  getMyRiskAppeals,
  reportDeviceContext
}
