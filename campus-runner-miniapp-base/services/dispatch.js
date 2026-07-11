/**
 * 智能派单与订单推荐接口服务。
 *
 * request 封装已经统一注入 token 并解包 Result<T>。
 */

const request = require('../utils/request')

/**
 * 查询跑腿员个性化订单推荐。
 *
 * @param {Object} params RunnerRecommendationQueryDTO
 */
function getRunnerRecommendations(params) {
  return request({
    url: '/runner/order-recommendations',
    method: 'GET',
    data: params
  })
}

/**
 * 反馈推荐行为。
 *
 * 注意：feedbackType=ACCEPT 只是“想接单”的推荐反馈，不是真正接单。
 * 真正接单仍需调用 /runner/orders/{orderId}/accept。
 *
 * @param {number|string} recommendationId
 * @param {Object} data RunnerRecommendationFeedbackDTO
 */
function feedbackRecommendation(recommendationId, data) {
  return request({
    url: `/runner/order-recommendations/${recommendationId}/feedback`,
    method: 'POST',
    data
  })
}

module.exports = {
  getRunnerRecommendations,
  feedbackRecommendation
}
