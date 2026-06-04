/**
 * 我的跑腿员申请状态页面。
 */

const auth = require('../../utils/auth')
const runnerService = require('../../services/runner')
const fileService = require('../../services/file')
const {
  RUNNER_STATUS,
  getRunnerStatusText,
  getAuditStatusText,
  canApplyRunner
} = require('../../constants/runner')

Page({
  data: {
    loading: false,
    statusInfo: null,

    runnerStatusText: '',
    auditStatusText: '',

    canApply: false,
    canPreviewStudentCard: false
  },

  onShow() {
    if (!auth.requireLogin()) {
      return
    }

    this.loadStatus()
  },

  onPullDownRefresh() {
    this.loadStatus().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadStatus() {
    this.setData({
      loading: true
    })

    try {
      const statusInfo = await runnerService.getMyRunnerApplicationStatus()

      const runnerStatus = statusInfo ? statusInfo.runnerStatus : RUNNER_STATUS.NOT_APPLIED
      const auditStatus = statusInfo ? statusInfo.auditStatus : null

      this.setData({
        statusInfo,
        runnerStatusText: getRunnerStatusText(runnerStatus),
        auditStatusText: getAuditStatusText(auditStatus),
        canApply: canApplyRunner(runnerStatus),
        canPreviewStudentCard: !!(statusInfo && statusInfo.studentCardFileId)
      })
    } catch (error) {
      console.error('加载跑腿员状态失败：', error)
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  goApply() {
    wx.navigateTo({
      url: '/pages/runner-apply/runner-apply'
    })
  },

  async previewStudentCard() {
    const statusInfo = this.data.statusInfo

    if (!statusInfo || !statusInfo.studentCardFileId) {
      wx.showToast({
        title: '学生证照片不存在',
        icon: 'none'
      })
      return
    }

    try {
      const result = await fileService.downloadPreviewFile(statusInfo.studentCardFileId)
      const contentType = result.contentType || ''

      if (contentType.indexOf('image/') >= 0) {
        wx.previewImage({
          urls: [result.tempFilePath],
          current: result.tempFilePath
        })
        return
      }

      wx.openDocument({
        filePath: result.tempFilePath,
        showMenu: true,
        fail() {
          wx.showToast({
            title: '该文件暂不支持预览',
            icon: 'none'
          })
        }
      })
    } catch (error) {
      console.error('预览学生证照片失败：', error)
    }
  }
})