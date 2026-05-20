/**
 * 这个文件负责判断用户是否登录。首页、我的页面、修改资料页面都需要用它判断有没有 token。
 * 小程序登录态工具。
 */

const storage = require('./storage')

/**
 * 判断当前是否已登录。
 *
 * @returns {boolean}
 */
function isLoggedIn() {
  return !!storage.getToken()
}

/**
 * 跳转到登录页，并清理本地登录态。
 */
function redirectToLogin() {
  storage.clearLoginStorage()

  wx.reLaunch({
    url: '/pages/login/login'
  })
}

/**
 * 页面要求用户必须登录。
 *
 * 页面 onShow / onLoad 中调用。
 *
 * @returns {boolean} true 表示已登录，false 表示未登录
 */
function requireLogin() {
  if (!isLoggedIn()) {
    redirectToLogin()
    return false
  }

  return true
}

module.exports = {
  isLoggedIn,
  redirectToLogin,
  requireLogin
}