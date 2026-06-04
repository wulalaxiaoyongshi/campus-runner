/**
 * 文件预览工具。
 */

const fileApi = require('../services/file')
const fileConst = require('../constants/file')

/**
 * 根据 fileId 和文件信息预览文件。
 *
 * @param {Object} file 文件对象
 * @param {number} file.fileId 文件 ID
 * @param {string} file.fileExt 文件扩展名
 * @param {string} file.mimeType MIME 类型
 */
async function previewFile(file) {
  if (!file || !file.fileId) {
    wx.showToast({
      title: '文件信息不存在',
      icon: 'none'
    })
    return
  }

  wx.showLoading({
    title: '加载中',
    mask: true
  })

  try {
    const result = await fileApi.downloadPreviewFile(file.fileId)
    const tempFilePath = result.tempFilePath
    const ext = String(file.fileExt || fileConst.getFileExt(file.originalName || '')).toLowerCase()
    const mimeType = file.mimeType || result.contentType || ''

    if (fileConst.isImageExt(ext) || mimeType.indexOf('image/') === 0) {
      wx.previewImage({
        current: tempFilePath,
        urls: [tempFilePath]
      })
      return
    }

    if (fileConst.isPdfExt(ext) || mimeType.indexOf('pdf') >= 0) {
      wx.openDocument({
        filePath: tempFilePath,
        fileType: 'pdf',
        showMenu: true,
        fail() {
          wx.showToast({
            title: 'PDF 打开失败',
            icon: 'none'
          })
        }
      })
      return
    }

    wx.openDocument({
      filePath: tempFilePath,
      showMenu: true,
      fail() {
        wx.showToast({
          title: '该文件暂不支持预览',
          icon: 'none'
        })
      }
    })
  } finally {
    wx.hideLoading()
  }
}

module.exports = {
  previewFile
}