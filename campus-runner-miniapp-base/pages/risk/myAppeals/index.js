const auth = require('../../../utils/auth')
const riskService = require('../../../services/risk')
const { formatDateTime, formatText } = require('../../../utils/format')

const STATUS_TABS = [
  { label: '全部', value: '' },
  { label: '待处理', value: 0 },
  { label: '处理中', value: 1 },
  { label: '通过', value: 2 },
  { label: '驳回', value: 3 },
  { label: '关闭', value: 4 }
]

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
    statusTabs: STATUS_TABS,
    statusIndex: 0,
    appealStatus: ''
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

  onShow() {
    if (this.data.loaded && this.needRefreshOnShow) {
      this.needRefreshOnShow = false
      this.refreshList()
    }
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

      if (this.data.appealStatus !== '') {
        params.appealStatus = this.data.appealStatus
      }

      const pageResult = await riskService.getMyRiskAppeals(params)

      if (seq !== this.data.requestSeq) return

      const total = Number((pageResult && pageResult.total) || 0)
      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const baseList = reset ? [] : this.data.records
      const idMap = {}

      baseList.forEach((item) => {
        idMap[item.idKey] = true
      })

      const appendList = records
        .map((item, index) => this.formatAppeal(item, index))
        .filter((item) => {
          if (idMap[item.idKey]) return false
          idMap[item.idKey] = true
          return true
        })
      const nextRecords = baseList.concat(appendList)

      this.setData({
        loaded: true,
        records: nextRecords,
        total,
        noMore: nextRecords.length >= total,
        loadError: false
      })
    } catch (error) {
      console.error('加载风控申诉失败:', error)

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

  formatAppeal(item, index) {
    const status = Number(item.appealStatus)

    return {
      ...item,
      idKey: item.id || item.appealNo || `${item.riskCaseId || 'case'}-${item.riskEventId || 'event'}-${index}`,
      appealTypeText: this.formatAppealType(item.appealType),
      appealReasonText: formatText(item.appealReason, '-'),
      riskCaseNoText: formatText(item.riskCaseNo, '-'),
      riskEventNoText: formatText(item.riskEventNo, '-'),
      handleResultText: formatText(item.handleResult, ''),
      createTimeText: formatDateTime(item.createTime),
      handleTimeText: formatDateTime(item.handleTime, ''),
      statusClass: this.getStatusClass(status)
    }
  },

  formatAppealType(type) {
    const map = {
      MISJUDGMENT: '误判申诉',
      ACCOUNT_NORMAL: '账号正常说明',
      DEVICE_NORMAL: '设备正常说明',
      OTHER: '其他'
    }

    return map[type] || type || '-'
  },

  getStatusClass(status) {
    if (status === 1) return 'status-processing'
    if (status === 2) return 'status-success'
    if (status === 3) return 'status-warning'
    if (status === 4) return 'status-muted'
    return 'status-pending'
  },

  onStatusChange(event) {
    const index = Number(event.currentTarget.dataset.index)
    const tab = this.data.statusTabs[index]

    if (!tab || index === this.data.statusIndex) return

    this.setData({
      statusIndex: index,
      appealStatus: tab.value
    })

    this.refreshList()
  },

  handleRetry() {
    this.refreshList()
  }
})
