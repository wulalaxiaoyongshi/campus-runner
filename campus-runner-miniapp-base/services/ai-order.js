const request = require('../utils/request')

function idempotencyHeaders(data) {
  return data && data.requestId
    ? {
        'Idempotency-Key': data.requestId
      }
    : {}
}

function parseNaturalLanguageOrder(data) {
  return request({
    url: '/ai/order-drafts/parse',
    method: 'POST',
    data,
    headers: idempotencyHeaders(data)
  })
}

function getAiOrderDraft(draftId) {
  return request({
    url: `/ai/order-drafts/${draftId}`,
    method: 'GET'
  })
}

function deleteAiOrderDraft(draftId) {
  return request({
    url: `/ai/order-drafts/${draftId}`,
    method: 'DELETE'
  })
}

function clarifyAiOrderDraft(draftId, data) {
  return request({
    url: `/ai/order-drafts/${draftId}/clarify`,
    method: 'POST',
    data,
    headers: idempotencyHeaders(data)
  })
}

function quoteAiOrderDraft(draftId, data) {
  return request({
    url: `/ai/order-drafts/${draftId}/quote`,
    method: 'POST',
    data,
    headers: idempotencyHeaders(data)
  })
}

function confirmAiOrderDraft(draftId, data) {
  return request({
    url: `/ai/order-drafts/${draftId}/confirm`,
    method: 'POST',
    data,
    headers: idempotencyHeaders(data)
  })
}

module.exports = {
  parseNaturalLanguageOrder,
  getAiOrderDraft,
  deleteAiOrderDraft,
  clarifyAiOrderDraft,
  quoteAiOrderDraft,
  confirmAiOrderDraft
}
