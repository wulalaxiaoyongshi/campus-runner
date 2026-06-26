const auth = require('../../utils/auth')
const afterSalesService = require('../../services/after-sales')
const { formatCancelRequest } = require('../../constants/after-sales')

Page({
  data: {
    requestId: null,
    loading: false,
    loaded: false,
    loadError: false,
    detail: null
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const requestId = options.requestId ? Number(options.requestId) : null
    if (!requestId) {
      wx.showToast({
        title: '申请ID为空',
        icon: 'none'
      })
      setTimeout(() => wx.navigateBack(), 800)
      return
    }

    this.setData({ requestId })
    this.loadDetail()
  },

  onPullDownRefresh() {
    this.loadDetail().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadDetail() {
    if (!this.data.requestId || this.data.loading) return

    this.setData({
      loading: true,
      loadError: false
    })

    try {
      const detail = await afterSalesService.getMyCancelRequestDetail(this.data.requestId)
      this.setData({
        loaded: true,
        detail: formatCancelRequest(detail || {})
      })
    } catch (error) {
      console.error('加载取消申请详情失败：', error)
      this.setData({
        loaded: true,
        loadError: true,
        detail: null
      })
    } finally {
      this.setData({ loading: false })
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
