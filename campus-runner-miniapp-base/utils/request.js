/**
 * 小程序统一请求封装。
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

const TOKEN_INVALID_CODE = 20004

function showToastIfNeeded(silent, title) {
  if (silent) return

  wx.showToast({
    title,
    icon: 'none'
  })
}

function request(options) {
  const token = storage.getToken()
  const needToken = options.needToken !== false
  const silent = !!options.silent
  const customHeaders = Object.assign({}, options.header || {}, options.headers || {})

  return new Promise((resolve, reject) => {
    wx.request({
      url: BASE_URL + options.url,
      method: options.method || 'GET',
      data: options.data || {},
      timeout: 10000,
      header: Object.assign(
        {
          'Content-Type': 'application/json',
          Authorization: needToken && token ? 'Bearer ' + token : ''
        },
        customHeaders
      ),

      success(res) {
        const httpStatus = res.statusCode
        const body = res.data

        if (httpStatus < 200 || httpStatus >= 300) {
          showToastIfNeeded(silent, httpStatus === 403 ? '无权限访问' : '服务器请求失败')
          reject({ httpStatus, body })
          return
        }

        if (!body) {
          showToastIfNeeded(silent, '服务器响应为空')
          reject({ message: '服务器响应为空' })
          return
        }

        if (body.code === SUCCESS_CODE) {
          resolve(body.data)
          return
        }

        if (
          body.code === UNAUTHORIZED_CODE ||
          body.code === TOKEN_EXPIRED_CODE ||
          body.code === TOKEN_INVALID_CODE
        ) {
          showToastIfNeeded(silent, body.message || '登录已失效')

          if (!silent) {
            auth.redirectToLogin()
          }

          reject(body)
          return
        }

        if (body.code === FORBIDDEN_CODE) {
          showToastIfNeeded(silent, body.message || '无权限访问')
          reject(body)
          return
        }

        showToastIfNeeded(silent, body.message || '请求失败')
        reject(body)
      },

      fail(error) {
        showToastIfNeeded(silent, '网络连接失败')
        reject(error)
      }
    })
  })
}

module.exports = request
