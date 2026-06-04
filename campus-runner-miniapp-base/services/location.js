/**
 * 小程序地点字典接口服务。
 *
 * 对应后端接口：
 * GET /app-api/v1/locations
 *
 * 说明：
 * 1. 该接口用于查询启用的校园地点字典。
 * 2. 该接口不需要登录。
 * 3. 后端只返回 location_status = 1 的地点。
 */

const request = require('../utils/request')

/**
 * 查询校园地点字典。
 *
 * @returns {Promise<Array>} 地点列表
 */
function getLocationList() {
  return request({
    url: '/locations',
    method: 'GET',
    needToken: false
  })
}

module.exports = {
  getLocationList
}