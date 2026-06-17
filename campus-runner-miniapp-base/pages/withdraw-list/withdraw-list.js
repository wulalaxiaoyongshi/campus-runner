const auth = require('../../utils/auth')
const withdrawService = require('../../services/withdraw')
const { formatMoney, formatDateTime } = require('../../utils/format')
const {
  WITHDRAW_STATUS_TABS,
  getWithdrawStatusText,
  getWithdrawStatusClass,
  getWithdrawAccountTypeText
} = require('../../constants/withdraw')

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

    statusTabs: WITHDRAW_STATUS_TABS,
    withdrawStatus: '',
    beginTime: '',
    endTime: ''
  },

  onLoad() {
    if (!auth.requireLogin()) return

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

      if (this.data.withdrawStatus !== '') {
        params.withdrawStatus = this.data.withdrawStatus
      }
      if (this.data.beginTime) {
        params.beginTime = this.data.beginTime
      }
      if (this.data.endTime) {
        params.endTime = this.data.endTime
      }

      const pageResult = await withdrawService.getMyWithdraws(params)

      if (seq !== this.data.requestSeq) return

      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const total = Number((pageResult && pageResult.total) || 0)
      const formattedRecords = records.map((item) => this.formatWithdrawItem(item))
      const baseList = reset ? [] : this.data.records
      const idMap = {}
      baseList.forEach((item) => {
        idMap[item.withdrawId] = true
      })
      const appendList = formattedRecords.filter((item) => {
        if (idMap[item.withdrawId]) return false
        idMap[item.withdrawId] = true
        return true
      })
      const nextRecords = baseList.concat(appendList)

      this.setData({
        loaded: true,
        loadError: false,
        total,
        records: nextRecords,
        noMore: nextRecords.length >= total
      })
    } catch (error) {
      console.error('加载提现记录失败：', error)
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

  formatWithdrawItem(item) {
    return {
      ...item,
      withdrawAmountText: formatMoney(item.withdrawAmount),
      withdrawFeeText: formatMoney(item.withdrawFee),
      actualArrivalAmountText: formatMoney(item.actualArrivalAmount),
      accountTypeTextDisplay:
        item.withdrawAccountTypeText || getWithdrawAccountTypeText(item.withdrawAccountType),
      statusTextDisplay: getWithdrawStatusText(item),
      statusClass: getWithdrawStatusClass(item),
      createTimeText: formatDateTime(item.createTime),
      auditTimeText: formatDateTime(item.auditTime),
      completeTimeText: formatDateTime(item.completeTime)
    }
  },

  handleStatusChange(event) {
    const value = event.currentTarget.dataset.value
    if (value === this.data.withdrawStatus) return

    this.setData({
      withdrawStatus: value
    })
    this.refreshList()
  },

  onBeginDateChange(event) {
    this.setData({
      beginTime: `${event.detail.value} 00:00:00`
    })
    this.refreshList()
  },

  onEndDateChange(event) {
    this.setData({
      endTime: `${event.detail.value} 23:59:59`
    })
    this.refreshList()
  },

  clearFilters() {
    this.setData({
      withdrawStatus: '',
      beginTime: '',
      endTime: ''
    })
    this.refreshList()
  },

  goApply() {
    wx.navigateTo({
      url: '/pages/withdraw-apply/withdraw-apply'
    })
  },

  handleRetry() {
    this.refreshList()
  }
})
