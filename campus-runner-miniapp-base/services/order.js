/**
 * 小程序订单接口服务。
 *
 * request 封装已经处理 Result<T>，这里返回后端 data。
 */

const request = require('../utils/request')

/**
 * 查询我的订单分页。
 *
 * @param {Object} params
 * @param {number} params.pageNo
 * @param {number} params.pageSize
 * @param {number=} params.orderStatus
 * @param {number=} params.categoryId
 * @param {string=} params.beginTime
 * @param {string=} params.endTime
 */
function getMyOrderPage(params) {
  return request({
    url: '/orders',
    method: 'GET',
    data: params
  })
}

/**
 * 创建订单。
 *
 * @param {Object} data OrderCreateDTO
 */
function createOrder(data) {
  return request({
    url: '/orders',
    method: 'POST',
    data
  })
}

/**
 * 查询订单详情。
 *
 * @param {number|string} orderId
 */
function getOrderDetail(orderId) {
  return request({
    url: `/orders/${orderId}`,
    method: 'GET'
  })
}

/**
 * 模拟支付。
 *
 * @param {number|string} orderId
 * @param {Object} data MockPayOrderDTO
 */
function mockPay(orderId, data) {
  return request({
    url: `/orders/${orderId}/mock-pay`,
    method: 'POST',
    data
  })
}

/**
 * 用户取消订单。
 *
 * @param {number|string} orderId
 * @param {Object} data UserCancelOrderDTO
 */
function cancelOrder(orderId, data) {
  return request({
    url: `/orders/${orderId}/cancel`,
    method: 'POST',
    data
  })
}

/**
 * 用户确认完成。
 *
 * @param {number|string} orderId
 * @param {Object} data UserConfirmOrderDTO
 */
function confirmOrder(orderId, data) {
  return request({
    url: `/orders/${orderId}/confirm`,
    method: 'POST',
    data
  })
}

/**
 * 查询订单状态日志。
 *
 * @param {number|string} orderId
 */
function getOrderStatusLogs(orderId) {
  return request({
    url: `/orders/${orderId}/status-logs`,
    method: 'GET'
  })
}

module.exports = {
  getMyOrderPage,
  createOrder,
  getOrderDetail,
  mockPay,
  cancelOrder,
  confirmOrder,
  getOrderStatusLogs
}
