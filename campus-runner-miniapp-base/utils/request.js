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

        if (httpStatus < 200 || httpStatus >= 300) {
          wx.showToast({
            title: httpStatus === 403 ? '无权限访问' : '服务器请求失败',
            icon: 'none'
          })
          reject({ httpStatus, body })
          return
        }

        if (!body) {
          wx.showToast({
            title: '服务器响应为空',
            icon: 'none'
          })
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
          wx.showToast({
            title: body.message || '登录已失效',
            icon: 'none'
          })

          auth.redirectToLogin()
          reject(body)
          return
        }

        if (body.code === FORBIDDEN_CODE) {
          wx.showToast({
            title: body.message || '无权限访问',
            icon: 'none'
          })
          reject(body)
          return
        }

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