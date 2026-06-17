const auth = require('../../utils/auth')
const walletService = require('../../services/wallet')
const { formatMoney, formatDateTime } = require('../../utils/format')
const {
  WALLET_FLOW_TYPE_OPTIONS,
  getFlowTypeText,
  getFlowDirectionText,
  getFlowStatusText,
  getFlowDirectionClass,
  getFlowAmountPrefix
} = require('../../constants/wallet')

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

    flowTypeTabs: WALLET_FLOW_TYPE_OPTIONS,
    flowType: '',
    beginTime: '',
    endTime: ''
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

      if (this.data.flowType !== '') {
        params.flowType = this.data.flowType
      }
      if (this.data.beginTime) {
        params.beginTime = this.data.beginTime
      }
      if (this.data.endTime) {
        params.endTime = this.data.endTime
      }

      const pageResult = await walletService.getMyWalletFlows(params)

      if (seq !== this.data.requestSeq) return

      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const total = Number((pageResult && pageResult.total) || 0)
      const formattedRecords = records.map((item) => this.formatFlowItem(item))
      const baseList = reset ? [] : this.data.records
      const idMap = {}
      baseList.forEach((item) => {
        idMap[item.flowId] = true
      })
      const appendList = formattedRecords.filter((item) => {
        if (idMap[item.flowId]) return false
        idMap[item.flowId] = true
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
      console.error('加载钱包流水失败：', error)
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

  formatFlowItem(item) {
    const prefix = getFlowAmountPrefix(item)
    return {
      ...item,
      flowTypeTextDisplay: getFlowTypeText(item),
      directionTextDisplay: getFlowDirectionText(item),
      flowStatusTextDisplay: getFlowStatusText(item),
      directionClass: getFlowDirectionClass(item),
      amountText: `${prefix}${formatMoney(item.amount)}`,
      availableBeforeText: formatMoney(item.availableBefore),
      availableAfterText: formatMoney(item.availableAfter),
      frozenBeforeText: formatMoney(item.frozenBefore),
      frozenAfterText: formatMoney(item.frozenAfter),
      createTimeText: formatDateTime(item.createTime)
    }
  },

  handleTypeChange(event) {
    const value = event.currentTarget.dataset.value
    if (value === this.data.flowType) return

    this.setData({
      flowType: value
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
      flowType: '',
      beginTime: '',
      endTime: ''
    })
    this.refreshList()
  },

  handleRetry() {
    this.refreshList()
  }
})
