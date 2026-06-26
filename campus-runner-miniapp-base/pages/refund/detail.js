const auth = require('../../utils/auth')
const afterSalesService = require('../../services/after-sales')
const { formatRefund } = require('../../constants/after-sales')

Page({
  data: {
    refundId: null,
    loading: false,
    loaded: false,
    loadError: false,
    detail: null
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const refundId = options.refundId ? Number(options.refundId) : null
    if (!refundId) {
      wx.showToast({
        title: '退款ID为空',
        icon: 'none'
      })
      setTimeout(() => wx.navigateBack(), 800)
      return
    }

    this.setData({ refundId })
    this.loadDetail()
  },

  onPullDownRefresh() {
    this.loadDetail().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadDetail() {
    if (!this.data.refundId || this.data.loading) return

    this.setData({
      loading: true,
      loadError: false
    })

    try {
      const detail = await afterSalesService.getMyRefundDetail(this.data.refundId)
      this.setData({
        loaded: true,
        detail: formatRefund(detail || {})
      })
    } catch (error) {
      console.error('加载退款详情失败：', error)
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
