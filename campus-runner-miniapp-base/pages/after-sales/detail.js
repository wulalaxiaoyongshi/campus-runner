const auth = require('../../utils/auth')
const afterSalesService = require('../../services/after-sales')
const { formatAfterSalesCase, formatTimeline, isVisibleTimeline } = require('../../constants/after-sales')

Page({
  data: {
    caseId: null,
    loading: false,
    loaded: false,
    loadError: false,
    detail: null,
    timelines: [],
    sourceDetailText: ''
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const caseId = options.caseId ? Number(options.caseId) : null
    if (!caseId) {
      wx.showToast({
        title: '售后案件ID为空',
        icon: 'none'
      })
      setTimeout(() => wx.navigateBack(), 800)
      return
    }

    this.setData({ caseId })
    this.loadDetail()
  },

  onPullDownRefresh() {
    this.loadDetail().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadDetail() {
    if (!this.data.caseId || this.data.loading) return

    this.setData({
      loading: true,
      loadError: false
    })

    try {
      const detail = await afterSalesService.getMyAfterSalesCaseDetail(this.data.caseId)
      const formatted = formatAfterSalesCase(detail || {})
      const timelines = (Array.isArray(detail && detail.timelines) ? detail.timelines : [])
        .filter(isVisibleTimeline)
        .map(formatTimeline)
      const sourceDetailText = this.formatSourceDetail(detail && detail.sourceDetail)

      this.setData({
        loaded: true,
        detail: formatted,
        timelines,
        sourceDetailText
      })
    } catch (error) {
      console.error('加载售后详情失败：', error)
      this.setData({
        loaded: true,
        loadError: true,
        detail: null,
        timelines: [],
        sourceDetailText: ''
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  formatSourceDetail(sourceDetail) {
    if (!sourceDetail) return ''

    try {
      return JSON.stringify(sourceDetail, null, 2)
    } catch (error) {
      return String(sourceDetail)
    }
  },

  goSourceDetail() {
    const detail = this.data.detail
    if (!detail || !detail.sourceId) {
      wx.showToast({
        title: '暂无来源详情',
        icon: 'none'
      })
      return
    }

    if (detail.sourceType === 'COMPLAINT') {
      wx.navigateTo({
        url: `/pages/complaint/detail?complaintId=${detail.sourceId}`
      })
      return
    }

    if (detail.sourceType === 'ORDER_CANCEL') {
      wx.navigateTo({
        url: `/pages/cancel-request/detail?requestId=${detail.sourceId}`
      })
      return
    }

    if (detail.sourceType === 'REFUND') {
      wx.navigateTo({
        url: `/pages/refund/detail?refundId=${detail.sourceId}`
      })
      return
    }

    wx.showToast({
      title: '当前来源暂无详情页',
      icon: 'none'
    })
  },

  handleRetry() {
    this.loadDetail()
  }
})
