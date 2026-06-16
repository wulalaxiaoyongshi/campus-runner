/**
 * 跑腿员订单接口服务。
 *
 * request 封装已经处理 Result<T>，这里返回后端 data。
 */

const request = require('../utils/request')

/**
 * 查询接单大厅分页。
 *
 * @param {Object} params RunnerOrderHallPageQueryDTO
 */
function getOrderHallPage(params) {
  return request({
    url: '/runner/order-hall',
    method: 'GET',
    data: params
  })
}

/**
 * 查询我的接单分页。
 *
 * @param {Object} params RunnerOrderPageQueryDTO
 */
function getMyRunnerOrderPage(params) {
  return request({
    url: '/runner/orders',
    method: 'GET',
    data: params
  })
}

/**
 * 接单。
 *
 * @param {number|string} orderId
 * @param {Object} data RunnerOrderActionDTO
 */
function acceptOrder(orderId, data) {
  return request({
    url: `/runner/orders/${orderId}/accept`,
    method: 'POST',
    data
  })
}

/**
 * 标记已取件。
 *
 * @param {number|string} orderId
 * @param {Object} data RunnerOrderProofDTO
 */
function pickupOrder(orderId, data) {
  return request({
    url: `/runner/orders/${orderId}/pickup`,
    method: 'POST',
    data
  })
}

/**
 * 开始配送。
 *
 * @param {number|string} orderId
 * @param {Object} data RunnerOrderActionDTO
 */
function startDelivery(orderId, data) {
  return request({
    url: `/runner/orders/${orderId}/start-delivery`,
    method: 'POST',
    data
  })
}

/**
 * 标记送达。
 *
 * @param {number|string} orderId
 * @param {Object} data RunnerOrderProofDTO
 */
function deliveredOrder(orderId, data) {
  return request({
    url: `/runner/orders/${orderId}/delivered`,
    method: 'POST',
    data
  })
}

/**
 * 跑腿员申请取消。
 *
 * @param {number|string} orderId
 * @param {Object} data RunnerCancelOrderDTO
 */
function requestCancel(orderId, data) {
  return request({
    url: `/runner/orders/${orderId}/cancel-requests`,
    method: 'POST',
    data
  })
}

module.exports = {
  getOrderHallPage,
  getMyRunnerOrderPage,
  acceptOrder,
  pickupOrder,
  startDelivery,
  deliveredOrder,
  requestCancel
}
