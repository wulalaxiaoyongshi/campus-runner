const request = require('../utils/request')
const { postSseRequest } = require('../utils/post-sse-request')

function createAiCustomerSession(data) {
  return request({
    url: '/ai/customer-service/sessions',
    method: 'POST',
    data
  })
}

function pageAiCustomerSessions(params) {
  return request({
    url: '/ai/customer-service/sessions',
    method: 'GET',
    data: params
  })
}

function getAiCustomerSession(sessionId) {
  return request({
    url: `/ai/customer-service/sessions/${sessionId}`,
    method: 'GET'
  })
}

function closeAiCustomerSession(sessionId) {
  return request({
    url: `/ai/customer-service/sessions/${sessionId}`,
    method: 'DELETE'
  })
}

function chatWithAiCustomerService(sessionId, data) {
  return request({
    url: `/ai/customer-service/sessions/${sessionId}/chat`,
    method: 'POST',
    data
  })
}

function streamAiCustomerServiceChat(sessionId, data, options) {
  return postSseRequest({
    url: `/ai/customer-service/sessions/${sessionId}/chat/stream`,
    data,
    headers: {
      'Idempotency-Key': data.requestId
    },
    signal: options && options.signal,
    onEvent: options && options.onEvent
  })
}

function pageAiCustomerMessages(sessionId, params) {
  const data = {
    limit: params && params.limit ? params.limit : 20
  }

  if (params && typeof params.cursor === 'string' && params.cursor.trim()) {
    data.cursor = params.cursor.trim()
  }

  return request({
    url: `/ai/customer-service/sessions/${sessionId}/messages`,
    method: 'GET',
    data
  })
}

function handoffAiSessionToHuman(sessionId, data) {
  return request({
    url: `/ai/customer-service/sessions/${sessionId}/handoff`,
    method: 'POST',
    data
  })
}

function feedbackAiCustomerMessage(messageId, data) {
  return request({
    url: `/ai/customer-service/messages/${messageId}/feedback`,
    method: 'POST',
    data
  })
}

module.exports = {
  createAiCustomerSession,
  pageAiCustomerSessions,
  getAiCustomerSession,
  closeAiCustomerSession,
  chatWithAiCustomerService,
  streamAiCustomerServiceChat,
  pageAiCustomerMessages,
  handoffAiSessionToHuman,
  feedbackAiCustomerMessage
}
