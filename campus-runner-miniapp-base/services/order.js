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
 * 用户发起订单投诉。
 *
 * @typedef {Object} AppComplaintCreateDTO
 * @property {string} requestId 幂等请求 ID。
 * @property {number} complaintType 投诉类型，见 ComplaintTypeEnum。
 * @property {string} complaintContent 投诉内容，5 至 1000 位。
 * @property {number[]=} evidenceFileIds 投诉证据文件 ID，最多 9 个。
 *
 * @typedef {Object} AppComplaintVO
 * @property {number} complaintId
 * @property {string} complaintNo
 * @property {number} orderId
 * @property {string} orderNo
 * @property {number} complaintType
 * @property {string} complaintTypeText
 * @property {string} complaintContent
 * @property {number} complaintStatus
 * @property {string} complaintStatusText
 * @property {number} orderStatus
 * @property {string} orderStatusText
 * @property {Array=} evidences
 *
 * @param {number|string} orderId
 * @param {AppComplaintCreateDTO} data
 * @returns {Promise<AppComplaintVO>}
 */
function createComplaint(orderId, data) {
  return request({
    url: `/orders/${orderId}/complaints`,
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
  createComplaint,
  getOrderStatusLogs
}
