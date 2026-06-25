const auth = require('../../utils/auth')
const reviewCreditService = require('../../services/review-credit')
const { REVIEW_TABS, formatReviewItem } = require('../../constants/review-credit')

const REVIEW_APPEAL_CACHE_KEY = 'review_appeal_cache'

Page({
  data: {
    loading: false,
    loaded: false,
    loadError: false,
    refreshing: false,
    loadingMore: false,
    noMore: false,
    pageNo: 1,
    pageSize: 10,
    total: 0,
    records: [],
    requestSeq: 0,
    tabs: REVIEW_TABS,
    activeTab: 'given'
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const activeTab = options.type === 'received' ? 'received' : 'given'
    this.setData({ activeTab })
    this.refreshList()
  },

  onShow() {
    if (this.data.loaded) {
      this.refreshList()
    }
  },

  onPullDownRefresh() {
    this.refreshList().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  onReachBottom() {
    this.loadMore()
  },

  async refreshList() {
    if (this.data.loading) return

    this.setData({
      refreshing: true,
      pageNo: 1,
      total: 0,
      noMore: false,
      records: [],
      loadError: false
    })

    await this.loadList(true)
  },

  async loadMore() {
    if (this.data.loading || this.data.loadingMore || this.data.noMore) return

    this.setData({
      loadingMore: true,
      pageNo: this.data.pageNo + 1
    })

    await this.loadList(false)
  },

  async loadList(reset) {
    const seq = this.data.requestSeq + 1
    this.setData({
      requestSeq: seq,
      loading: reset,
      loadError: false
    })

    try {
      const params = {
        pageNo: this.data.pageNo,
        pageSize: this.data.pageSize
      }
      const pageResult =
        this.data.activeTab === 'received'
          ? await reviewCreditService.pageReceivedReviews(params)
          : await reviewCreditService.pageGivenReviews(params)

      if (seq !== this.data.requestSeq) return

      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const total = Number((pageResult && pageResult.total) || 0)
      const formattedRecords = records.map((item) => formatReviewItem(item))
      const baseList = reset ? [] : this.data.records
      const existed = {}
      baseList.forEach((item) => {
        existed[item.idKey] = true
      })
      const appendList = formattedRecords.filter((item) => {
        if (existed[item.idKey]) return false
        existed[item.idKey] = true
        return true
      })
      const nextRecords = baseList.concat(appendList)

      this.setData({
        loaded: true,
        total,
        records: nextRecords,
        noMore: nextRecords.length >= total
      })
    } catch (error) {
      console.error('加载评价列表失败：', error)
      if (seq !== this.data.requestSeq) return

      this.setData({
        loaded: true,
        loadError: true,
        noMore: true
      })
    } finally {
      if (seq === this.data.requestSeq) {
        this.setData({
          loading: false,
          refreshing: false,
          loadingMore: false
        })
      }
    }
  },

  handleTabChange(event) {
    const value = event.currentTarget.dataset.value
    if (!value || value === this.data.activeTab) return

    this.setData({
      activeTab: value
    })
    this.refreshList()
  },

  goAppeal(event) {
    const index = Number(event.currentTarget.dataset.index)
    const review = this.data.records[index]

    if (!review || !review.id) {
      wx.showToast({
        title: '评价信息不存在',
        icon: 'none'
      })
      return
    }

    if (!review.canAppeal) {
      wx.showToast({
        title: '当前评价暂不能申诉',
        icon: 'none'
      })
      return
    }

    wx.setStorageSync(REVIEW_APPEAL_CACHE_KEY, review)
    wx.navigateTo({
      url: `/pages/review/appeal?reviewId=${review.id}`
    })
  },

  goOrderDetail(event) {
    const orderId = event.currentTarget.dataset.orderId
    if (!orderId) return

    wx.navigateTo({
      url: `/pages/order-detail/order-detail?orderId=${orderId}`
    })
  },

  handleRetry() {
    this.refreshList()
  }
})
