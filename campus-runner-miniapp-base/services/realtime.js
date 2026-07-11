const request = require('../utils/request')

function createAppWebSocketTicket(data) {
  return request({
    url: '/realtime/ws-tickets',
    method: 'POST',
    data
  })
}

function createOrGetOrderConversation(orderId, data) {
  return request({
    url: `/orders/${orderId}/conversation`,
    method: 'POST',
    data
  })
}

function pageMyConversations(params) {
  return request({
    url: '/conversations',
    method: 'GET',
    data: params || {}
  })
}

function getConversationDetail(conversationId) {
  return request({
    url: `/conversations/${conversationId}`,
    method: 'GET'
  })
}

function pageMessages(conversationId, params) {
  return request({
    url: `/conversations/${conversationId}/messages`,
    method: 'GET',
    data: params || {}
  })
}

function sendMessage(conversationId, data) {
  return request({
    url: `/conversations/${conversationId}/messages`,
    method: 'POST',
    data
  })
}

function recallMessage(conversationId, messageId, data) {
  return request({
    url: `/conversations/${conversationId}/messages/${messageId}/recall`,
    method: 'POST',
    data
  })
}

function markConversationRead(conversationId, data) {
  return request({
    url: `/conversations/${conversationId}/read`,
    method: 'POST',
    data
  })
}

function reportRunnerLocation(data) {
  return request({
    url: '/runner/location',
    method: 'PUT',
    data
  })
}

function getRunnerLatestLocation(orderId) {
  return request({
    url: `/orders/${orderId}/runner-location`,
    method: 'GET'
  })
}

function getOrderLocationTracks(orderId, params) {
  return request({
    url: `/orders/${orderId}/location-tracks`,
    method: 'GET',
    data: params || {}
  })
}

module.exports = {
  createAppWebSocketTicket,
  createOrGetOrderConversation,
  pageMyConversations,
  getConversationDetail,
  pageMessages,
  sendMessage,
  recallMessage,
  markConversationRead,
  reportRunnerLocation,
  getRunnerLatestLocation,
  getOrderLocationTracks
}
