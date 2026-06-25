const auth = require('../../utils/auth')
const reviewCreditService = require('../../services/review-credit')
const { formatReviewItem } = require('../../constants/review-credit')

Page({
  data: {
    runnerId: null,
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
    requestSeq: 0
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const runnerId = options.runnerId ? Number(options.runnerId) : null
    if (!runnerId) {
      wx.showToast({
        title: '跑腿员ID为空',
        icon: 'none'
      })
      setTimeout(() => {
        wx.navigateBack()
      }, 800)
      return
    }

    this.setData({ runnerId })
    this.refreshList()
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
      const pageResult = await reviewCreditService.pageRunnerPublicReviews(this.data.runnerId, {
        pageNo: this.data.pageNo,
        pageSize: this.data.pageSize
      })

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
      console.error('加载跑腿员公开评价失败：', error)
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

  handleRetry() {
    this.refreshList()
  }
})
