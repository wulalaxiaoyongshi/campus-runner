/**
 * 小程序用户接口服务。
 */

const request = require('../utils/request')

/**
 * 查询当前用户信息。
 *
 * 对应后端接口：
 * GET /app-api/v1/users/me
 *
 * @returns {Promise<Object>} 当前用户信息
 */
function getCurrentUser() {
  return request({
    url: '/users/me',
    method: 'GET'
  })
}

/**
 * 修改当前用户信息。
 *
 * 对应后端接口：
 * PATCH /app-api/v1/users/me
 *
 * @param {Object} data 用户资料
 * @returns {Promise<Object>} 修改后的用户信息
 */
function updateCurrentUser(data) {
  return request({
    url: '/users/me',
    method: 'PATCH',
    data
  })
}

module.exports = {
  getCurrentUser,
  updateCurrentUser
}