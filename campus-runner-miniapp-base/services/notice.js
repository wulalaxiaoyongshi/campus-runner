/**
 * 小程序公告接口服务。
 *
 * 对应后端：
 * GET /app-api/v1/notices
 * GET /app-api/v1/notices/{noticeId}
 *
 * 说明：
 * 1. 公告列表和公告详情默认不需要登录。
 * 2. 后端只返回已发布公告。
 */

const request = require('../utils/request')

/**
 * 查询公告列表。
 *
 * @param {Object} params 查询参数
 * @param {number} params.pageNo 页码
 * @param {number} params.pageSize 每页数量
 * @param {number} params.noticeType 公告类型，可选
 * @returns {Promise<Object>} 分页结果
 */
function getNoticePage(params) {
  return request({
    url: '/notices',
    method: 'GET',
    data: params || {},
    needToken: false
  })
}

/**
 * 查询公告详情。
 *
 * @param {number|string} noticeId 公告ID
 * @returns {Promise<Object>} 公告详情
 */
function getNoticeDetail(noticeId) {
  return request({
    url: `/notices/${noticeId}`,
    method: 'GET',
    needToken: false
  })
}

module.exports = {
  getNoticePage,
  getNoticeDetail
}