/**
 * 小程序文件服务。
 */

const { BASE_URL } = require('../constants/api')
const { uploadFile } = require('../utils/upload')
const storage = require('../utils/storage')

/**
 * 获取后端根地址。
 *
 * BASE_URL 示例：
 * http://localhost:8080/app-api/v1
 *
 * 返回：
 * http://localhost:8080
 */
function getApiOrigin() {
  return BASE_URL.replace(/\/app-api\/v1\/?$/, '')
}

/**
 * 标准化公开文件 URL。
 *
 * 后端可能返回：
 * 1. http://localhost:8080/uploads/xxx.jpg
 * 2. /uploads/xxx.jpg
 * 3. uploads/xxx.jpg
 */
function normalizePublicUrl(url) {
  if (!url) {
    return ''
  }

  if (url.indexOf('http://') === 0 || url.indexOf('https://') === 0) {
    return url
  }

  if (url.indexOf('/') === 0) {
    return getApiOrigin() + url
  }

  return getApiOrigin() + '/' + url
}

/**
 * 上传头像。
 *
 * 参数：
 * bizType = 5
 * accessLevel = 2
 *
 * 说明：
 * 头像必须是公开文件，返回 fileUrl 后才能在 image 标签中展示。
 */
async function uploadAvatar(filePath) {
  const result = await uploadFile({
    url: '/files',
    filePath,
    name: 'file',
    formData: {
      bizType: 5,
      accessLevel: 2
    }
  })

  const avatarUrl = normalizePublicUrl(result.fileUrl)

  if (!avatarUrl) {
    throw new Error('后端未返回公开头像地址 fileUrl')
  }

  return {
    ...result,
    avatarUrl
  }
}

async function uploadAppFile(options) {
  const result = await uploadFile({
    url: '/files',
    filePath: options.filePath,
    name: 'file',
    formData: {
      bizType: options.bizType,
      accessLevel: options.accessLevel || 1
    }
  })

  if (typeof options.onProgress === 'function') {
    options.onProgress(100)
  }

  return {
    ...result,
    previewUrl: normalizePublicUrl(result.previewUrl || result.fileUrl)
  }
}

function downloadPreviewFile(fileId) {
  const token = storage.getToken()

  return new Promise((resolve, reject) => {
    wx.downloadFile({
      url: BASE_URL + `/files/${fileId}/preview`,
      header: {
        Authorization: token ? 'Bearer ' + token : ''
      },
      success(res) {
        if (res.statusCode >= 200 && res.statusCode < 300) {
          resolve({
            tempFilePath: res.tempFilePath,
            contentType: res.header && (res.header['Content-Type'] || res.header['content-type'])
          })
          return
        }

        reject({
          httpStatus: res.statusCode
        })
      },
      fail: reject
    })
  })
}

module.exports = {
  uploadAvatar,
  uploadAppFile,
  downloadPreviewFile
}
