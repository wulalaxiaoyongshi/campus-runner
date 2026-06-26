const auth = require('../../utils/auth')
const afterSalesService = require('../../services/after-sales')
const { createRequestId } = require('../../utils/request-id')
const { formatComplaint } = require('../../constants/after-sales')

const PARAM_ERROR_CODES = [10001, 10002, 42002, 62002, 62003]

Page({
  data: {
    complaintId: null,
    loading: false,
    loaded: false,
    loadError: false,
    detail: null,
    cancelDialogVisible: false,
    cancelReason: '',
    canceling: false,
    cancelRequestId: ''
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const complaintId = options.complaintId ? Number(options.complaintId) : null
    if (!complaintId) {
      wx.showToast({
        title: '投诉ID为空',
        icon: 'none'
      })
      setTimeout(() => wx.navigateBack(), 800)
      return
    }

    this.setData({ complaintId })
    this.loadDetail()
  },

  onShow() {
    if (this.data.loaded) {
      this.loadDetail()
    }
  },

  onPullDownRefresh() {
    this.loadDetail().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadDetail() {
    if (!this.data.complaintId || this.data.loading) return

    this.setData({
      loading: true,
      loadError: false
    })

    try {
      const detail = await afterSalesService.getMyComplaintDetail(this.data.complaintId)
      this.setData({
        loaded: true,
        detail: formatComplaint(detail || {})
      })
    } catch (error) {
      console.error('加载投诉详情失败：', error)
      this.setData({
        loaded: true,
        loadError: true,
        detail: null
      })
    } finally {
      this.setData({ loading: false })
    }
  },

  goEvidence() {
    if (!this.data.detail || !this.data.detail.canAppendEvidence) {
      wx.showToast({
        title: '当前投诉暂不能补充证据',
        icon: 'none'
      })
      this.loadDetail()
      return
    }

    wx.navigateTo({
      url: `/pages/complaint/evidence?complaintId=${this.data.complaintId}`
    })
  },

  openCancelDialog() {
    if (!this.data.detail || !this.data.detail.canCancel || this.data.canceling) return

    this.setData({
      cancelDialogVisible: true,
      cancelReason: '',
      cancelRequestId: createRequestId()
    })
  },

  closeCancelDialog() {
    if (this.data.canceling) return

    this.setData({
      cancelDialogVisible: false,
      cancelReason: '',
      cancelRequestId: ''
    })
  },

  onCancelReasonInput(event) {
    this.setData({
      cancelReason: event.detail.value || '',
      cancelRequestId: ''
    })
  },

  ensureCancelRequestId() {
    if (!this.data.cancelRequestId) {
      this.setData({
        cancelRequestId: createRequestId()
      })
    }
  },

  submitCancel() {
    if (this.data.canceling) return

    const cancelReason = (this.data.cancelReason || '').trim()
    if (cancelReason.length > 500) {
      wx.showToast({
        title: '撤回原因不能超过500字',
        icon: 'none'
      })
      return
    }

    wx.showModal({
      title: '撤回投诉',
      content: '确认撤回该投诉吗？撤回后售后进度将以服务端状态为准。',
      confirmText: '确认撤回',
      confirmColor: '#ee0a24',
      success: async (result) => {
        if (result.confirm) {
          await this.doCancelComplaint(cancelReason)
        }
      }
    })
  },

  async doCancelComplaint(cancelReason) {
    this.ensureCancelRequestId()

    this.setData({ canceling: true })

    try {
      await afterSalesService.cancelComplaint(this.data.complaintId, {
        requestId: this.data.cancelRequestId,
        cancelReason
      })

      wx.showToast({
        title: '投诉已撤回',
        icon: 'success'
      })

      this.setData({
        cancelDialogVisible: false,
        cancelReason: '',
        cancelRequestId: ''
      })
      await this.loadDetail()
    } catch (error) {
      console.error('撤回投诉失败：', error)
      if (error && error.code === 62003) {
        wx.showToast({
          title: '状态已变化，请刷新后重试',
          icon: 'none'
        })
      }
      if (error && PARAM_ERROR_CODES.indexOf(error.code) >= 0) {
        this.setData({ cancelRequestId: '' })
      }
      await this.loadDetail()
    } finally {
      this.setData({ canceling: false })
    }
  },

  goAfterSalesCase() {
    const detail = this.data.detail
    if (!detail || !detail.afterSalesCaseId) return

    wx.navigateTo({
      url: `/pages/after-sales/detail?caseId=${detail.afterSalesCaseId}`
    })
  },

  handleRetry() {
    this.loadDetail()
  }
})
