/**
 * 小程序本地存储工具。
 *
 * 作用：
 * 1. 统一保存 token。
 * 2. 统一保存当前用户信息。
 * 3. 统一清理登录态。
 */

const TOKEN_KEY = 'CAMPUS_RUNNER_APP_TOKEN'
const USER_INFO_KEY = 'CAMPUS_RUNNER_USER_INFO'

/**
 * 获取 app token。
 *
 * @returns {string}
 */
function getToken() {
  return wx.getStorageSync(TOKEN_KEY) || ''
}

/**
 * 保存 app token。
 *
 * @param {string} token 后端返回的 token
 */
function setToken(token) {
  wx.setStorageSync(TOKEN_KEY, token)
}

/**
 * 删除 app token。
 */
function removeToken() {
  wx.removeStorageSync(TOKEN_KEY)
}

/**
 * 获取当前用户信息。
 *
 * @returns {Object|null}
 */
function getUserInfo() {
  return wx.getStorageSync(USER_INFO_KEY) || null
}

/**
 * 保存当前用户信息。
 *
 * @param {Object} userInfo 用户信息
 */
function setUserInfo(userInfo) {
  wx.setStorageSync(USER_INFO_KEY, userInfo)
}

/**
 * 删除当前用户信息。
 */
function removeUserInfo() {
  wx.removeStorageSync(USER_INFO_KEY)
}

/**
 * 清理完整登录态。
 *
 * 退出登录、token 失效时调用。
 */
function clearLoginStorage() {
  removeToken()
  removeUserInfo()
}

module.exports = {
  getToken,
  setToken,
  removeToken,
  getUserInfo,
  setUserInfo,
  removeUserInfo,
  clearLoginStorage
}