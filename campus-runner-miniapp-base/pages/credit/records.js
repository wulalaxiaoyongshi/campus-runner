const auth = require('../../utils/auth')
const reviewCreditService = require('../../services/review-credit')
const {
  CREDIT_CHANGE_TYPE_OPTIONS,
  formatCreditRecord
} = require('../../constants/review-credit')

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
    changeTypeTabs: CREDIT_CHANGE_TYPE_OPTIONS,
    changeType: ''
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

      if (this.data.changeType !== '') {
        params.changeType = this.data.changeType
      }

      const pageResult = await reviewCreditService.pageMyCreditRecords(params)

      if (seq !== this.data.requestSeq) return

      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const total = Number((pageResult && pageResult.total) || 0)
      const formattedRecords = records.map((item) => formatCreditRecord(item))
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
      console.error('加载信用流水失败：', error)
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

  handleTypeChange(event) {
    const value = event.currentTarget.dataset.value
    if (value === this.data.changeType) return

    this.setData({
      changeType: value
    })
    this.refreshList()
  },

  handleRetry() {
    this.refreshList()
  }
})
