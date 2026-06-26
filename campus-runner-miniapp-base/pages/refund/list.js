const auth = require('../../utils/auth')
const afterSalesService = require('../../services/after-sales')
const { REFUND_STATUS_TABS, formatRefund } = require('../../constants/after-sales')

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
    statusTabs: REFUND_STATUS_TABS,
    refundStatus: ''
  },

  onLoad() {
    if (!auth.requireLogin()) return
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
      records: [],
      noMore: false,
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

      if (this.data.refundStatus !== '') {
        params.refundStatus = this.data.refundStatus
      }

      const pageResult = await afterSalesService.pageMyRefunds(params)
      if (seq !== this.data.requestSeq) return

      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const total = Number((pageResult && pageResult.total) || 0)
      const formattedRecords = records.map((item) => formatRefund(item))
      const baseList = reset ? [] : this.data.records
      const idMap = {}
      baseList.forEach((item) => {
        idMap[item.idKey] = true
      })
      const appendList = formattedRecords.filter((item) => {
        if (idMap[item.idKey]) return false
        idMap[item.idKey] = true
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
      console.error('加载退款记录失败：', error)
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

  handleStatusChange(event) {
    const value = event.currentTarget.dataset.value
    if (value === this.data.refundStatus) return

    this.setData({
      refundStatus: value
    })
    this.refreshList()
  },

  goDetail(event) {
    const refundId = event.currentTarget.dataset.id
    if (!refundId) return

    wx.navigateTo({
      url: `/pages/refund/detail?refundId=${refundId}`
    })
  },

  handleRetry() {
    this.refreshList()
  }
})
