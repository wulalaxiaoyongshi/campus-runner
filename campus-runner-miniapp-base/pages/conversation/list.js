const auth = require('../../utils/auth')
const realtimeService = require('../../services/realtime')
const { CONVERSATION_STATUS_TABS, formatConversation } = require('../../constants/realtime')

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
    statusTabs: CONVERSATION_STATUS_TABS,
    conversationStatus: '',
    keyword: ''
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

      if (this.data.conversationStatus) params.conversationStatus = this.data.conversationStatus
      if (this.data.keyword) params.keyword = this.data.keyword

      const pageResult = await realtimeService.pageMyConversations(params)
      if (seq !== this.data.requestSeq) return

      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const total = Number((pageResult && pageResult.total) || 0)
      const formattedRecords = records.map((item) => formatConversation(item))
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
        loadError: false,
        total,
        records: nextRecords,
        noMore: nextRecords.length >= total
      })
    } catch (error) {
      console.error('load conversations failed:', error)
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
    if (value === this.data.conversationStatus) return
    this.setData({
      conversationStatus: value
    })
    this.refreshList()
  },

  onKeywordInput(event) {
    this.setData({
      keyword: event.detail.value
    })
  },

  handleSearch() {
    this.refreshList()
  },

  handleReset() {
    this.setData({
      keyword: '',
      conversationStatus: ''
    })
    this.refreshList()
  },

  goDetail(event) {
    const conversationId = event.currentTarget.dataset.id
    if (!conversationId) return

    wx.navigateTo({
      url: `/pages/conversation/detail?conversationId=${conversationId}`
    })
  },

  handleRetry() {
    this.refreshList()
  }
})
