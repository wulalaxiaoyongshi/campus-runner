/**
 * 小程序统一请求封装。
 *
 * 后端统一返回格式：
 * {
 *   code: 200,
 *   message: "success",
 *   data: {},
 *   success: true
 * }
 */

const { BASE_URL } = require('../constants/api')
const {
  SUCCESS_CODE,
  UNAUTHORIZED_CODE,
  TOKEN_EXPIRED_CODE,
  FORBIDDEN_CODE
} = require('../constants/code')
const storage = require('./storage')
const auth = require('./auth')

/**
 * 发起 HTTP 请求。
 *
 * @param {Object} options 请求参数
 * @param {string} options.url 接口路径，例如 /auth/wx-login
 * @param {string} options.method 请求方法，例如 GET、POST、PATCH
 * @param {Object} options.data 请求数据
 * @param {boolean} options.needToken 是否需要 token，默认 true
 * @returns {Promise<any>} 返回后端 data
 */
function request(options) {
  const token = storage.getToken()
  const needToken = options.needToken !== false

  return new Promise((resolve, reject) => {
    wx.request({
      url: BASE_URL + options.url,
      method: options.method || 'GET',
      data: options.data || {},
      timeout: 10000,
      header: {
        'Content-Type': 'application/json',
        Authorization: needToken && token ? 'Bearer ' + token : ''
      },

      success(res) {
        const httpStatus = res.statusCode
        const body = res.data

        // HTTP 状态码异常，例如 404、500
        if (httpStatus < 200 || httpStatus >= 300) {
          wx.showToast({
            title: '服务器请求失败',
            icon: 'none'
          })

          reject({
            httpStatus,
            body
          })
          return
        }

        // 后端没有返回内容
        if (!body) {
          wx.showToast({
            title: '服务器响应为空',
            icon: 'none'
          })

          reject({
            message: '服务器响应为空'
          })
          return
        }

        // 业务成功
        if (body.code === SUCCESS_CODE) {
          resolve(body.data)
          return
        }

        // 登录失效、token 过期、无权限
        if (
          body.code === UNAUTHORIZED_CODE ||
          body.code === TOKEN_EXPIRED_CODE ||
          body.code === FORBIDDEN_CODE
        ) {
          wx.showToast({
            title: body.message || '登录已失效',
            icon: 'none'
          })

          auth.redirectToLogin()

          reject(body)
          return
        }

        // 普通业务异常
        wx.showToast({
          title: body.message || '请求失败',
          icon: 'none'
        })

        reject(body)
      },

      fail(error) {
        wx.showToast({
          title: '网络连接失败',
          icon: 'none'
        })

        reject(error)
      }
    })
  })
}

module.exports = request