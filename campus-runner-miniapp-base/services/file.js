/**
 * 小程序文件接口。
 *
 * 对应后端：
 * POST /app-api/v1/files
 * GET  /app-api/v1/files/{fileId}/preview
 */

const { BASE_URL } = require('../constants/api')
const {
  SUCCESS_CODE,
  UNAUTHORIZED_CODE,
  TOKEN_EXPIRED_CODE,
  FORBIDDEN_CODE
} = require('../constants/code')
const storage = require('../utils/storage')
const auth = require('../utils/auth')

const TOKEN_INVALID_CODE = 20004

/**
 * 上传文件。
 *
 * @param {Object} options
 * @param {string} options.filePath 本地临时文件路径
 * @param {number} options.bizType 业务类型
 * @param {Function} options.onProgress 上传进度回调
 * @returns {Promise<Object>}
 */
function uploadAppFile(options) {
  const token = storage.getToken()

  return new Promise((resolve, reject) => {
    if (!token) {
      auth.redirectToLogin()
      reject({ message: '未登录' })
      return
    }

    const uploadTask = wx.uploadFile({
      url: BASE_URL + '/files',
      filePath: options.filePath,
      name: 'file',
      formData: {
        bizType: options.bizType
      },
      timeout: 30000,
      header: {
        Authorization: 'Bearer ' + token
      },

      success(res) {
        let body = null

        try {
          body = JSON.parse(res.data)
        } catch (error) {
          wx.showToast({
            title: '上传响应格式错误',
            icon: 'none'
          })
          reject(error)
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
          title: body.message || '上传失败',
          icon: 'none'
        })

        reject(body)
      },

      fail(error) {
        wx.showToast({
          title: '上传失败，请检查网络',
          icon: 'none'
        })
        reject(error)
      }
    })

    if (typeof options.onProgress === 'function') {
      uploadTask.onProgressUpdate((progress) => {
        options.onProgress(progress.progress || 0)
      })
    }
  })
}

/**
 * 下载预览文件。
 *
 * 因为预览接口需要 Authorization，所以不能直接把接口 URL 交给 wx.previewImage。
 * 必须先 wx.downloadFile 下载成本地临时文件。
 *
 * @param {number} fileId 文件 ID
 * @returns {Promise<{tempFilePath: string, contentType: string}>}
 */
function downloadPreviewFile(fileId) {
  const token = storage.getToken()

  return new Promise((resolve, reject) => {
    if (!token) {
      auth.redirectToLogin()
      reject({ message: '未登录' })
      return
    }

    wx.downloadFile({
      url: BASE_URL + '/files/' + fileId + '/preview',
      timeout: 30000,
      header: {
        Authorization: 'Bearer ' + token
      },

      success(res) {
        const statusCode = res.statusCode
        const headers = res.header || {}
        const contentType =
          headers['Content-Type'] ||
          headers['content-type'] ||
          headers['CONTENT-TYPE'] ||
          ''

        if (statusCode === 401) {
          wx.showToast({
            title: '登录已失效',
            icon: 'none'
          })
          auth.redirectToLogin()
          reject(res)
          return
        }

        if (statusCode === 403) {
          wx.showToast({
            title: '无权限访问',
            icon: 'none'
          })
          reject(res)
          return
        }

        if (statusCode < 200 || statusCode >= 300) {
          wx.showToast({
            title: '文件下载失败',
            icon: 'none'
          })
          reject(res)
          return
        }

        if (contentType.indexOf('application/json') >= 0) {
          parseJsonErrorFile(res.tempFilePath)
            .then((body) => {
              handleBusinessError(body)
              reject(body)
            })
            .catch((error) => {
              wx.showToast({
                title: '文件预览失败',
                icon: 'none'
              })
              reject(error)
            })
          return
        }

        resolve({
          tempFilePath: res.tempFilePath,
          contentType
        })
      },

      fail(error) {
        wx.showToast({
          title: '文件下载失败',
          icon: 'none'
        })
        reject(error)
      }
    })
  })
}

function parseJsonErrorFile(tempFilePath) {
  return new Promise((resolve, reject) => {
    const fs = wx.getFileSystemManager()

    fs.readFile({
      filePath: tempFilePath,
      encoding: 'utf8',
      success(res) {
        try {
          resolve(JSON.parse(res.data))
        } catch (error) {
          reject(error)
        }
      },
      fail: reject
    })
  })
}

function handleBusinessError(body) {
  if (!body) {
    wx.showToast({
      title: '请求失败',
      icon: 'none'
    })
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
    return
  }

  wx.showToast({
    title: body.message || '请求失败',
    icon: 'none'
  })
}

module.exports = {
  uploadAppFile,
  downloadPreviewFile
}