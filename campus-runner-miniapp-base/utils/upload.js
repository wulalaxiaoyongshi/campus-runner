/**
 * 小程序文件上传封装。
 *
 * 普通 JSON 接口使用 utils/request.js。
 * 文件上传必须使用 wx.uploadFile。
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

function uploadFile(options) {
  const token = storage.getToken()
  const needToken = options.needToken !== false

  return new Promise((resolve, reject) => {
    wx.uploadFile({
      url: BASE_URL + options.url,
      filePath: options.filePath,
      name: options.name || 'file',
      formData: options.formData || {},
      timeout: 30000,
      header: {
        Authorization: needToken && token ? 'Bearer ' + token : ''
      },

      success(res) {
        let body = null

        try {
          body = typeof res.data === 'string' ? JSON.parse(res.data) : res.data
        } catch (error) {
          wx.showToast({
            title: '上传响应解析失败',
            icon: 'none'
          })
          reject(error)
          return
        }

        if (res.statusCode < 200 || res.statusCode >= 300) {
          wx.showToast({
            title: '文件上传失败',
            icon: 'none'
          })

          reject({
            httpStatus: res.statusCode,
            body
          })
          return
        }

        if (!body) {
          wx.showToast({
            title: '上传响应为空',
            icon: 'none'
          })

          reject({
            message: '上传响应为空'
          })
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
          title: body.message || '文件上传失败',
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

module.exports = {
  uploadFile
}