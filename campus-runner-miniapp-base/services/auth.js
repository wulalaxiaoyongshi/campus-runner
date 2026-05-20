/**
 * 小程序认证接口服务。
 */

const request = require('../utils/request')

/**
 * 微信小程序登录。
 *
 * 对应后端接口：
 * POST /app-api/v1/auth/wx-login
 *
 * @param {Object} data 登录参数
 * @param {string} data.code wx.login 返回的临时 code
 * @param {string} data.nickname 昵称
 * @param {string} data.avatarUrl 头像
 * @returns {Promise<Object>} 登录结果
 */
function wxLogin(data) {
  return request({
    url: '/auth/wx-login',
    method: 'POST',
    data,
    needToken: false
  })
}

/**
 * 小程序退出登录。
 *
 * 对应后端接口：
 * POST /app-api/v1/auth/logout
 *
 * @returns {Promise<boolean>}
 */
function logout() {
  return request({
    url: '/auth/logout',
    method: 'POST'
  })
}

module.exports = {
  wxLogin,
  logout
}