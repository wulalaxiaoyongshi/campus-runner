/**
 * 小程序学校校区接口服务。
 *
 * 对应后端接口：
 * GET /app-api/v1/campus/current
 *
 * 后端返回：
 * {
 *   schoolId: 1,
 *   schoolName: "某某大学",
 *   campusId: 1,
 *   campusName: "主校区"
 * }
 */

const request = require('../utils/request')

/**
 * 查询当前学校和校区信息。
 *
 * 说明：
 * 1. 该接口后端 security = []。
 * 2. 不需要登录。
 * 3. 所以这里 needToken = false。
 *
 * @returns {Promise<Object>} 当前学校校区信息
 */
function getCurrentCampus() {
  return request({
    url: '/campus/current',
    method: 'GET',
    needToken: false
  })
}

module.exports = {
  getCurrentCampus
}