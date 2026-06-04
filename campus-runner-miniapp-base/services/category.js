/**
 * 小程序分类接口服务。
 *
 * 对应后端接口：
 * GET /app-api/v1/categories
 *
 * 后端返回分类字段：
 * {
 *   categoryId,
 *   categoryCode,
 *   categoryName,
 *   categoryIcon,
 *   minFee,
 *   maxFee,
 *   sortNo,
 *   description
 * }
 */

const request = require('../utils/request')

/**
 * 查询启用分类列表。
 *
 * 说明：
 * 1. 小程序端只展示启用分类。
 * 2. 后端已经按 sortNo、id 排序。
 * 3. 该接口不需要登录，所以 needToken = false。
 *
 * @returns {Promise<Array>} 分类列表
 */
function getEnabledCategories() {
  return request({
    url: '/categories',
    method: 'GET',
    needToken: false
  })
}

module.exports = {
  getEnabledCategories
}