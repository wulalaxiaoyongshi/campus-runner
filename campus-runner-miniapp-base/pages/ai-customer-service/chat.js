const auth = require('../../utils/auth')
const aiCustomerService = require('../../services/ai-customer-service')
const { createRequestId } = require('../../utils/request-id')
const { formatDateTime, formatText } = require('../../utils/format')

Page({
  data: {
    sessionId: null,
    loading: false,
    sending: false,
    handoffLoading: false,
    session: null,
    messages: [],
    nextCursor: '',
    hasMore: true,
    scrollIntoView: '',
    inputContent: '',
    streamMessage: '',
    requestSignal: null
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const sessionId = options.sessionId ? Number(options.sessionId) : null
    if (!sessionId) {
      wx.showToast({ title: '会话不存在', icon: 'none' })
      wx.navigateBack()
      return
    }

    this.setData({ sessionId })
    this.loadSession()
    this.loadMessages(true)
  },

  onPullDownRefresh() {
    this.loadMessages(true).finally(function () {
      wx.stopPullDownRefresh()
    })
  },

  onUnload() {
    this.cancelStream()
  },

  async loadSession() {
    try {
      const session = await aiCustomerService.getAiCustomerSession(this.data.sessionId)
      this.setData({
        session: {
          ...session,
          statusText: formatText(session.statusName || session.status),
          titleText: session.title || session.summary || 'AI 客服咨询'
        }
      })
    } catch (error) {
      wx.showToast({ title: '会话加载失败', icon: 'none' })
    }
  },

  scrollToBottom() {
    this.setData({
      scrollIntoView: ''
    })
    setTimeout(() => {
      this.setData({
        scrollIntoView: 'message-bottom'
      })
    }, 50)
  },

  async loadMessages(reset) {
    const shouldReset = reset === true
    if (this.data.loading) return
    if (!shouldReset && !this.data.hasMore) return

    this.setData({ loading: true })
    try {
      const params = { limit: 20 }
      if (!shouldReset && this.data.nextCursor) {
        params.cursor = this.data.nextCursor
      }
      const page = await aiCustomerService.pageAiCustomerMessages(this.data.sessionId, params)
      const records = (page && page.records ? page.records : []).map(this.formatMessage)
      this.setData({
        messages: shouldReset ? records : records.concat(this.data.messages),
        nextCursor: page && page.nextCursor ? page.nextCursor : '',
        hasMore: !!(page && page.hasMore)
      })
      if (shouldReset) {
        this.scrollToBottom()
      }
    } catch (error) {
      wx.showToast({ title: (error && error.message) || '消息加载失败', icon: 'none' })
    } finally {
      this.setData({ loading: false })
    }
  },

  formatMessage(item) {
    const role = item.role || item.senderType || ''
    const isUser = role === 'USER'
    const status = item.messageStatus || item.status || 'SUCCESS'
    return {
      ...item,
      isUser,
      isSystem: role === 'SYSTEM',
      roleText: item.roleName || (isUser ? '我' : role === 'SYSTEM' ? '系统' : 'AI'),
      contentText: formatText(item.content || item.contentPreview),
      createTimeText: formatDateTime(item.createTime),
      statusText: item.messageStatusName || status,
      failed: status === 'FAILED',
      citationsExpanded: false,
      toolCallsExpanded: false,
      safeToolCalls: (item.toolCalls || []).map(function (tool) {
        return {
          toolName: tool.toolName || tool.name || 'tool',
          status: tool.status || tool.resultStatus || '-',
          summary: tool.summary || tool.resultSummary || tool.description || '-'
        }
      })
    }
  },

  onInput(event) {
    this.setData({ inputContent: event.detail.value || '' })
  },

  loadEarlierMessages() {
    this.loadMessages(false)
  },

  cancelStream() {
    const signal = this.data.requestSignal
    if (signal && typeof signal.cancel === 'function') {
      signal.cancel()
    }
    this.setData({ requestSignal: null })
  },

  async sendMessage() {
    if (this.data.sending) return
    const content = (this.data.inputContent || '').trim()
    if (!content) {
      wx.showToast({ title: '请输入问题', icon: 'none' })
      return
    }

    const requestId = createRequestId()
    const userMessage = this.formatMessage({
      messageId: `local-${Date.now()}`,
      role: 'USER',
      content,
      createTime: new Date().toISOString()
    })

    this.setData({
      sending: true,
      inputContent: '',
      streamMessage: '',
      messages: this.data.messages.concat(userMessage)
    })
    this.scrollToBottom()

    const payload = {
      requestId,
      content
    }

    try {
      await this.tryStreamChat(payload)
    } catch (error) {
      await this.fallbackChat(payload)
    } finally {
      this.setData({ sending: false, requestSignal: null })
      this.loadSession()
    }
  },

  async tryStreamChat(payload) {
    const signal = {}
    this.setData({ requestSignal: signal })
    await aiCustomerService.streamAiCustomerServiceChat(this.data.sessionId, payload, {
      signal,
      onEvent: (event) => {
        if (event.event === 'error') {
          wx.showToast({ title: event.data || 'AI 回复失败', icon: 'none' })
          return
        }
        if (event.event === 'complete') {
          this.setData({ streamMessage: '' })
          this.loadMessages(true)
          return
        }
        if (!event.data || event.event === 'heartbeat') return

        try {
          const parsed = JSON.parse(event.data)
          const delta = parsed.delta || parsed.content || parsed.answer || ''
          if (delta) {
            this.setData({
              streamMessage: event.event === 'message' ? delta : this.data.streamMessage + delta
            })
            this.scrollToBottom()
          }
        } catch (error) {
          this.setData({
            streamMessage: this.data.streamMessage + event.data
          })
          this.scrollToBottom()
        }
      }
    })
  },

  async fallbackChat(payload) {
    const result = await aiCustomerService.chatWithAiCustomerService(this.data.sessionId, payload)
    const aiMessage =
      result &&
      (result.assistantMessage || result.aiMessage || result.message || result.replyMessage)
    if (aiMessage) {
      this.setData({
        messages: this.data.messages.concat(this.formatMessage(aiMessage)),
        streamMessage: ''
      })
      this.scrollToBottom()
      return
    }

    await this.loadMessages(true)
  },

  toggleCitations(event) {
    const index = Number(event.currentTarget.dataset.index)
    const key = `messages[${index}].citationsExpanded`
    this.setData({
      [key]: !this.data.messages[index].citationsExpanded
    })
  },

  toggleToolCalls(event) {
    const index = Number(event.currentTarget.dataset.index)
    const key = `messages[${index}].toolCallsExpanded`
    this.setData({
      [key]: !this.data.messages[index].toolCallsExpanded
    })
  },

  async feedbackMessage(event) {
    const messageId = event.currentTarget.dataset.id
    const helpful = event.currentTarget.dataset.helpful === 'true'
    if (!messageId) return

    await aiCustomerService.feedbackAiCustomerMessage(messageId, {
      requestId: createRequestId(),
      feedbackType: helpful ? 'HELPFUL' : 'NOT_HELPFUL'
    })
    wx.showToast({ title: '反馈已提交', icon: 'success' })
  },

  handoffToHuman() {
    if (this.data.handoffLoading) return
    wx.showModal({
      title: '转人工客服',
      content: '确认将当前 AI 咨询转接给人工客服？',
      confirmText: '转人工',
      success: async (res) => {
        if (!res.confirm) return
        this.setData({ handoffLoading: true })
        try {
          await aiCustomerService.handoffAiSessionToHuman(this.data.sessionId, {
            requestId: createRequestId(),
            reason: 'USER_REQUEST'
          })
          wx.showToast({ title: '已转人工', icon: 'success' })
          wx.navigateTo({ url: '/pages/conversation/list' })
        } finally {
          this.setData({ handoffLoading: false })
        }
      }
    })
  },

  closeSession() {
    wx.showModal({
      title: '归档会话',
      content: '确认关闭并归档当前 AI 客服会话？',
      confirmText: '归档',
      success: async (res) => {
        if (!res.confirm) return
        await aiCustomerService.closeAiCustomerSession(this.data.sessionId)
        wx.showToast({ title: '已归档', icon: 'success' })
        wx.navigateBack()
      }
    })
  }
})
