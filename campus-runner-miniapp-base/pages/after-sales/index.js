const auth = require('../../utils/auth')
const afterSalesService = require('../../services/after-sales')
const { CASE_STATUS_TABS, formatAfterSalesCase } = require('../../constants/after-sales')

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
    statusTabs: CASE_STATUS_TABS,
    caseStatus: '',
    orderId: null
  },

  onLoad(options) {
    if (!auth.requireLogin()) return
    const orderId = options && options.orderId ? Number(options.orderId) : null
    this.setData({
      orderId
    })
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

      if (this.data.caseStatus !== '') {
        params.caseStatus = this.data.caseStatus
      }
      if (this.data.orderId) {
        params.orderId = this.data.orderId
      }

      const pageResult = await afterSalesService.pageMyAfterSalesCases(params)

      if (seq !== this.data.requestSeq) return

      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const total = Number((pageResult && pageResult.total) || 0)
      const formattedRecords = records.map((item) => formatAfterSalesCase(item))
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
      console.error('加载售后案件失败：', error)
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
    if (value === this.data.caseStatus) return

    this.setData({
      caseStatus: value
    })
    this.refreshList()
  },

  goDetail(event) {
    const caseId = event.currentTarget.dataset.id
    if (!caseId) return

    wx.navigateTo({
      url: `/pages/after-sales/detail?caseId=${caseId}`
    })
  },

  goRefunds() {
    wx.navigateTo({
      url: '/pages/refund/list'
    })
  },

  goCancelRequests() {
    wx.navigateTo({
      url: '/pages/cancel-request/list'
    })
  },

  handleRetry() {
    this.refreshList()
  }
})
