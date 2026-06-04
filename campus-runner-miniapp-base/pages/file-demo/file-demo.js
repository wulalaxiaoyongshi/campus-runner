/**
 * 文件上传演示页面。
 */

const auth = require('../../utils/auth')
const { FILE_BIZ_TYPE_OPTIONS } = require('../../constants/file')

Page({
  data: {
    bizTypeOptions: FILE_BIZ_TYPE_OPTIONS,
    bizType: 1,
    fileList: [],
    fileIds: []
  },

  onLoad() {
    auth.requireLogin()
  },

  onBizTypeChange(event) {
    const index = Number(event.detail.value)
    const selected = this.data.bizTypeOptions[index]

    this.setData({
      bizType: selected.value,
      fileList: [],
      fileIds: []
    })
  },

  onFileChange(event) {
    this.setData({
      fileList: event.detail.files,
      fileIds: event.detail.fileIds
    })
  },

  onFileUploaded(event) {
    console.log('上传成功：', event.detail)
  },

  submit() {
    if (!this.data.fileIds.length) {
      wx.showToast({
        title: '请先上传文件',
        icon: 'none'
      })
      return
    }

    wx.showModal({
      title: '上传完成',
      content: '已上传文件ID：' + this.data.fileIds.join(','),
      showCancel: false
    })
  }
})