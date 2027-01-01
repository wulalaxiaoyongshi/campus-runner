const auth = require('../../utils/auth')
const aiCustomerService = require('../../services/ai-customer-service')
const { formatDateTime, formatText } = require('../../utils/format')

Page({
  data: {
    loading: false,
    refreshing: false,
    creating: false,
    pageNo: 1,
    pageSize: 10,
    hasMore: true,
    sessions: [],
    newTitle: ''
  },

  onLoad() {
    if (!auth.requireLogin()) return
    this.loadSessions(true)
  },

  onPullDownRefresh() {
    this.loadSessions(true).finally(function () {
      wx.stopPullDownRefresh()
    })
  },

  onReachBottom() {
    if (!this.data.hasMore || this.data.loading) return
    this.setData({ pageNo: this.data.pageNo + 1 })
    this.loadSessions(false)
  },

  onTitleInput(event) {
    this.setData({
      newTitle: event.detail.value || ''
    })
  },

  async loadSessions(reset) {
    if (this.data.loading) return

    const pageNo = reset ? 1 : this.data.pageNo
    this.setData({
      loading: true,
      pageNo
    })

    try {
      const page = await aiCustomerService.pageAiCustomerSessions({
        pageNo,
        pageSize: this.data.pageSize
      })
      const records = (page && page.records ? page.records : []).map(this.formatSession)
      const merged = reset ? records : this.data.sessions.concat(records)
      const total = page && page.total ? page.total : merged.length

      this.setData({
        sessions: merged,
        hasMore: merged.length < total
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  formatSession(item) {
    return {
      ...item,
      titleText: item.title || item.summary || `AI 客服会话 ${item.sessionId}`,
      statusText: formatText(item.statusName || item.status),
      lastMessageText: formatText(item.lastMessagePreview || item.aiSummary, '暂无消息'),
      createTimeText: formatDateTime(item.createTime)
    }
  },

  async createSession() {
    if (this.data.creating) return

    this.setData({ creating: true })
    try {
      const session = await aiCustomerService.createAiCustomerSession({
        title: this.data.newTitle || 'AI 客服咨询',
        entryScene: 'HELP_CENTER'
      })
      this.setData({ newTitle: '' })
      wx.navigateTo({
        url: `/pages/ai-customer-service/chat?sessionId=${session.sessionId}`
      })
    } finally {
      this.setData({ creating: false })
    }
  },

  goChat(event) {
    const sessionId = event.currentTarget.dataset.id
    if (!sessionId) return
    wx.navigateTo({
      url: `/pages/ai-customer-service/chat?sessionId=${sessionId}`
    })
  }
})
