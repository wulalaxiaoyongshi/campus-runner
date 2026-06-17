const auth = require('../../utils/auth')
const messageService = require('../../services/message')
const { formatDateTime } = require('../../utils/format')
const {
  MESSAGE_READ_STATUS,
  MESSAGE_READ_TABS,
  MESSAGE_BIZ_TYPE,
  getReadStatusText,
  getMessageTypeText
} = require('../../constants/message')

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

    readTabs: MESSAGE_READ_TABS,
    readStatus: '',
    readSubmittingId: null,
    readAllSubmitting: false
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

      if (this.data.readStatus !== '') {
        params.readStatus = this.data.readStatus
      }

      const pageResult = await messageService.getMyMessages(params)

      if (seq !== this.data.requestSeq) return

      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const total = Number((pageResult && pageResult.total) || 0)
      const formattedRecords = records.map((item) => this.formatMessageItem(item))
      const baseList = reset ? [] : this.data.records
      const idMap = {}
      baseList.forEach((item) => {
        idMap[item.messageId] = true
      })
      const appendList = formattedRecords.filter((item) => {
        if (idMap[item.messageId]) return false
        idMap[item.messageId] = true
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
      console.error('加载消息失败：', error)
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

  formatMessageItem(item) {
    return {
      ...item,
      readStatusTextDisplay: getReadStatusText(item),
      messageTypeTextDisplay: getMessageTypeText(item),
      createTimeText: formatDateTime(item.createTime),
      readTimeText: formatDateTime(item.readTime),
      unread: item.readStatus === MESSAGE_READ_STATUS.UNREAD
    }
  },

  handleReadStatusChange(event) {
    const value = event.currentTarget.dataset.value
    if (value === this.data.readStatus) return

    this.setData({
      readStatus: value
    })
    this.refreshList()
  },

  async markLocalRead(messageId) {
    const records = this.data.records.map((item) => {
      if (String(item.messageId) !== String(messageId)) return item

      return {
        ...item,
        readStatus: MESSAGE_READ_STATUS.READ,
        readStatusText: '已读',
        readStatusTextDisplay: '已读',
        unread: false
      }
    })

    this.setData({
      records
    })
  },

  async markMessageRead(messageId) {
    const target = this.data.records.find((item) => String(item.messageId) === String(messageId))
    if (!target || target.readStatus === MESSAGE_READ_STATUS.READ) return true
    if (this.data.readSubmittingId) return false

    this.setData({
      readSubmittingId: messageId
    })

    try {
      await messageService.markMessageRead(messageId)
      this.markLocalRead(messageId)
      return true
    } catch (error) {
      console.error('标记消息已读失败：', error)
      return false
    } finally {
      this.setData({
        readSubmittingId: null
      })
    }
  },

  handleMarkRead(event) {
    const messageId = event.currentTarget.dataset.id
    this.markMessageRead(messageId)
  },

  handleReadAll() {
    if (this.data.readAllSubmitting) return

    wx.showModal({
      title: '全部标记已读',
      content: '确认将全部未读消息标记为已读吗？',
      confirmText: '全部已读',
      success: async (result) => {
        if (!result.confirm) return
        await this.submitReadAll()
      }
    })
  },

  async submitReadAll() {
    if (this.data.readAllSubmitting) return

    this.setData({
      readAllSubmitting: true
    })

    try {
      await messageService.markAllMessagesRead()
      wx.showToast({
        title: '已全部标记',
        icon: 'success'
      })
      await this.refreshList()
    } catch (error) {
      console.error('全部标记已读失败：', error)
    } finally {
      this.setData({
        readAllSubmitting: false
      })
    }
  },

  async handleMessageTap(event) {
    const messageId = event.currentTarget.dataset.id
    const message = this.data.records.find((item) => String(item.messageId) === String(messageId))

    if (!message) return

    const readOk = await this.markMessageRead(messageId)
    if (!readOk) return

    this.goBusiness(message)
  },

  goBusiness(message) {
    if (!message || !message.bizType || message.bizType === MESSAGE_BIZ_TYPE.NONE) {
      wx.showToast({
        title: '这条消息暂无关联页面',
        icon: 'none'
      })
      return
    }

    if (message.bizType === MESSAGE_BIZ_TYPE.ORDER) {
      if (!message.bizId) {
        wx.showToast({
          title: '订单信息不完整',
          icon: 'none'
        })
        return
      }

      wx.navigateTo({
        url: `/pages/order-detail/order-detail?orderId=${message.bizId}`
      })
      return
    }

    if (message.bizType === MESSAGE_BIZ_TYPE.RUNNER_APPLICATION) {
      wx.navigateTo({
        url: '/pages/runner-status/runner-status'
      })
      return
    }

    if (message.bizType === MESSAGE_BIZ_TYPE.WITHDRAW) {
      wx.navigateTo({
        url: '/pages/withdraw-list/withdraw-list'
      })
      return
    }

    if (message.bizType === MESSAGE_BIZ_TYPE.COMPLAINT) {
      wx.showToast({
        title: '当前暂无投诉详情页',
        icon: 'none'
      })
      return
    }

    wx.showToast({
      title: '暂不支持打开该业务',
      icon: 'none'
    })
  },

  handleRetry() {
    this.refreshList()
  }
})
