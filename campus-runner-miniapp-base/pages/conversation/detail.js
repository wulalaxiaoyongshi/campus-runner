const auth = require('../../utils/auth')
const realtimeService = require('../../services/realtime')
const realtimeSocket = require('../../utils/realtimeSocket')
const { createRequestId } = require('../../utils/request-id')
const { MESSAGE_TYPE, MESSAGE_STATUS, formatConversation, formatMessage } = require('../../constants/realtime')

const PAGE_SIZE = 20

Page({
  data: {
    conversationId: null,
    conversation: null,
    loading: false,
    loaded: false,
    loadError: false,
    messageLoading: false,
    olderLoading: false,
    hasMore: false,
    nextCursorMessageId: null,
    messages: [],
    inputContent: '',
    sending: false,
    socketStatusText: '连接中',
    scrollIntoView: 'bottom-anchor',
    lastReadMessageId: null
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const conversationId = options && options.conversationId ? Number(options.conversationId) : null
    if (!conversationId) {
      wx.showToast({
        title: '会话ID为空',
        icon: 'none'
      })
      setTimeout(() => wx.navigateBack(), 800)
      return
    }

    this.setData({ conversationId })
    this.handleCreatedEvent = this.handleSocketMessageCreated.bind(this)
    this.handleStatusEvent = this.handleSocketMessageStatus.bind(this)
    this.handleConnectedEvent = this.handleSocketConnected.bind(this)
    this.handleErrorEvent = this.handleSocketError.bind(this)
    realtimeSocket.on('CHAT.MESSAGE.CREATED', this.handleCreatedEvent)
    realtimeSocket.on('CHAT.MESSAGE.STATUS', this.handleStatusEvent)
    realtimeSocket.on('WS.CONNECTED', this.handleConnectedEvent)
    realtimeSocket.on('WS.ERROR', this.handleErrorEvent)
    this.initPage()
  },

  onUnload() {
    realtimeSocket.off('CHAT.MESSAGE.CREATED', this.handleCreatedEvent)
    realtimeSocket.off('CHAT.MESSAGE.STATUS', this.handleStatusEvent)
    realtimeSocket.off('WS.CONNECTED', this.handleConnectedEvent)
    realtimeSocket.off('WS.ERROR', this.handleErrorEvent)
    realtimeSocket.close()
  },

  async initPage() {
    await Promise.all([
      this.loadDetail(),
      this.loadMessages()
    ])
    this.connectSocket()
  },

  async loadDetail() {
    this.setData({
      loading: true,
      loadError: false
    })

    try {
      const detail = await realtimeService.getConversationDetail(this.data.conversationId)
      this.setData({
        loaded: true,
        conversation: formatConversation(detail)
      })
    } catch (error) {
      console.error('load conversation detail failed:', error)
      this.setData({
        loaded: true,
        loadError: true
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  async loadMessages() {
    this.setData({
      messageLoading: true
    })

    try {
      const pageResult = await realtimeService.pageMessages(this.data.conversationId, {
        pageSize: PAGE_SIZE
      })
      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const messages = records.map((item) => formatMessage(item))

      this.setData({
        messages,
        hasMore: !!(pageResult && pageResult.hasMore),
        nextCursorMessageId: pageResult && pageResult.nextCursorMessageId,
        scrollIntoView: 'bottom-anchor'
      })

      this.markReadByLastMessage()
    } catch (error) {
      console.error('load messages failed:', error)
      wx.showToast({
        title: '消息加载失败',
        icon: 'none'
      })
    } finally {
      this.setData({
        messageLoading: false
      })
    }
  },

  async loadOlderMessages() {
    if (this.data.olderLoading || !this.data.hasMore || !this.data.messages.length) return

    const firstServerMessage = this.data.messages.find((item) => item.id || item.messageId)
    if (!firstServerMessage) return

    this.setData({
      olderLoading: true
    })

    try {
      const pageResult = await realtimeService.pageMessages(this.data.conversationId, {
        cursorMessageId: firstServerMessage.id || firstServerMessage.messageId,
        direction: 'BEFORE',
        pageSize: PAGE_SIZE
      })
      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const olderMessages = records.map((item) => formatMessage(item))
      const idMap = {}
      this.data.messages.forEach((item) => {
        idMap[item.idKey] = true
      })
      const prependList = olderMessages.filter((item) => {
        if (idMap[item.idKey]) return false
        idMap[item.idKey] = true
        return true
      })

      this.setData({
        messages: prependList.concat(this.data.messages),
        hasMore: !!(pageResult && pageResult.hasMore),
        nextCursorMessageId: pageResult && pageResult.nextCursorMessageId
      })
    } catch (error) {
      console.error('load older messages failed:', error)
    } finally {
      this.setData({
        olderLoading: false
      })
    }
  },

  connectSocket() {
    this.setData({
      socketStatusText: realtimeSocket.isConnected() ? '已连接' : '连接中'
    })

    realtimeSocket.connect().then(() => {
      this.setData({
        socketStatusText: '已连接'
      })
      this.subscribeOrder()
    }).catch((error) => {
      console.warn('connect realtime socket failed:', error)
      this.setData({
        socketStatusText: '连接中'
      })
    })
  },

  subscribeOrder() {
    const orderId = this.data.conversation && this.data.conversation.orderId
    if (orderId) {
      realtimeSocket.sendEvent('SUBSCRIBE.ORDER', { orderId })
    }
  },

  handleSocketConnected() {
    this.setData({
      socketStatusText: '已连接'
    })
    this.subscribeOrder()
  },

  handleSocketError(event) {
    const data = event && event.data ? event.data : event
    const code = data && data.code
    if (code === 63017 || code === 63003) {
      wx.showToast({
        title: '连接状态已变化，请刷新后重试',
        icon: 'none'
      })
    }
    this.setData({
      socketStatusText: '连接中'
    })
  },

  handleSocketMessageCreated(envelope) {
    const message = this.extractSocketData(envelope)
    if (!message || String(message.conversationId) !== String(this.data.conversationId)) return

    const formatted = formatMessage(message)
    const nextMessages = this.mergeIncomingMessage(formatted)
    this.setData({
      messages: nextMessages,
      scrollIntoView: 'bottom-anchor'
    })
    this.markReadByLastMessage()
  },

  handleSocketMessageStatus(envelope) {
    const result = this.extractSocketData(envelope)
    if (!result) return

    const messageId = result.messageId || result.id
    if (!messageId) {
      this.loadMessages()
      return
    }

    const messages = this.data.messages.map((item) => {
      if (String(item.id || item.messageId) !== String(messageId)) return item
      return formatMessage({
        ...item,
        messageStatus: result.messageStatus || result.afterStatus || item.messageStatus,
        messageStatusText: result.messageStatusText || item.messageStatusText,
        auditStatus: result.auditStatus || item.auditStatus,
        auditStatusText: result.auditStatusText || item.auditStatusText
      })
    })

    this.setData({ messages })
  },

  extractSocketData(envelope) {
    if (!envelope) return null
    return envelope.data || envelope
  },

  mergeIncomingMessage(message) {
    const messages = this.data.messages.slice()
    const clientMessageId = message.clientMessageId
    const existingIndex = messages.findIndex((item) => {
      if (clientMessageId && item.clientMessageId === clientMessageId) return true
      return String(item.id || item.messageId) === String(message.id || message.messageId)
    })

    if (existingIndex >= 0) {
      messages[existingIndex] = {
        ...message,
        sending: false,
        sendFailed: false
      }
      return messages
    }

    return messages.concat(message)
  },

  onInput(event) {
    this.setData({
      inputContent: event.detail.value
    })
  },

  handleSend() {
    const content = (this.data.inputContent || '').trim()
    if (!content || this.data.sending) return

    const requestId = createRequestId()
    const clientMessageId = `msg-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
    const payload = {
      requestId,
      clientMessageId,
      messageType: MESSAGE_TYPE.TEXT,
      content
    }
    const localMessage = formatMessage({
      localId: clientMessageId,
      clientMessageId,
      conversationId: this.data.conversationId,
      messageType: MESSAGE_TYPE.TEXT,
      messageStatus: MESSAGE_STATUS.NORMAL,
      content,
      mine: true,
      sending: true,
      sendFailed: false,
      createTime: new Date().toISOString().slice(0, 19),
      requestPayload: payload
    })

    this.setData({
      inputContent: '',
      messages: this.data.messages.concat(localMessage),
      sending: true,
      scrollIntoView: 'bottom-anchor'
    })

    if (realtimeSocket.isConnected()) {
      const sent = realtimeSocket.sendEvent('CHAT.SEND', {
        conversationId: this.data.conversationId,
        ...payload
      })
      this.setData({ sending: false })
      if (sent) {
        setTimeout(() => {
          this.markSendTimeout(clientMessageId)
        }, 8000)
        return
      }
    }

    this.sendMessageByRest(clientMessageId, payload)
  },

  async sendMessageByRest(clientMessageId, payload) {
    this.setData({ sending: true })

    try {
      const message = await realtimeService.sendMessage(this.data.conversationId, payload)
      const formatted = formatMessage(message)
      this.setData({
        messages: this.mergeIncomingMessage(formatted),
        scrollIntoView: 'bottom-anchor'
      })
    } catch (error) {
      console.error('send message failed:', error)
      this.markMessageFailed(clientMessageId)
    } finally {
      this.setData({ sending: false })
    }
  },

  markSendTimeout(clientMessageId) {
    const target = this.data.messages.find((item) => item.clientMessageId === clientMessageId)
    if (!target || !target.sending) return
    this.markMessageFailed(clientMessageId)
  },

  markMessageFailed(clientMessageId) {
    const messages = this.data.messages.map((item) => {
      if (item.clientMessageId !== clientMessageId) return item
      return {
        ...item,
        sending: false,
        sendFailed: true
      }
    })
    this.setData({ messages })
  },

  retrySend(event) {
    const clientMessageId = event.currentTarget.dataset.clientMessageId
    const message = this.data.messages.find((item) => item.clientMessageId === clientMessageId)
    if (!message || !message.requestPayload) return

    const messages = this.data.messages.map((item) => {
      if (item.clientMessageId !== clientMessageId) return item
      return {
        ...item,
        sending: true,
        sendFailed: false
      }
    })
    this.setData({ messages })

    if (realtimeSocket.isConnected()) {
      const sent = realtimeSocket.sendEvent('CHAT.SEND', {
        conversationId: this.data.conversationId,
        ...message.requestPayload
      })
      if (sent) return
    }

    this.sendMessageByRest(clientMessageId, message.requestPayload)
  },

  handleMessageLongPress(event) {
    const id = event.currentTarget.dataset.id
    const message = this.data.messages.find((item) => String(item.id || item.messageId) === String(id))
    if (!message || !message.canRecall) return

    wx.showActionSheet({
      itemList: ['撤回'],
      success: async (result) => {
        if (result.tapIndex === 0) {
          await this.recallMessage(message)
        }
      }
    })
  },

  async recallMessage(message) {
    const messageId = message.id || message.messageId
    if (!messageId) return

    try {
      await realtimeService.recallMessage(this.data.conversationId, messageId, {
        requestId: createRequestId(),
        recallReason: '用户主动撤回'
      })
      const messages = this.data.messages.map((item) => {
        if (String(item.id || item.messageId) !== String(messageId)) return item
        return formatMessage({
          ...item,
          messageStatus: MESSAGE_STATUS.RECALLED,
          messageStatusText: '已撤回',
          content: ''
        })
      })
      this.setData({ messages })
    } catch (error) {
      console.error('recall message failed:', error)
    }
  },

  async markReadByLastMessage() {
    const serverMessages = this.data.messages.filter((item) => item.id || item.messageId)
    if (!serverMessages.length) return

    const lastMessage = serverMessages[serverMessages.length - 1]
    const lastReadMessageId = lastMessage.id || lastMessage.messageId
    if (!lastReadMessageId || String(lastReadMessageId) === String(this.data.lastReadMessageId)) return

    this.setData({
      lastReadMessageId
    })

    const payload = {
      requestId: createRequestId(),
      lastReadMessageId
    }

    if (realtimeSocket.isConnected()) {
      const sent = realtimeSocket.sendEvent('CHAT.READ', {
        conversationId: this.data.conversationId,
        ...payload
      })
      if (sent) return
    }

    try {
      await realtimeService.markConversationRead(this.data.conversationId, payload)
    } catch (error) {
      console.warn('mark conversation read failed:', error)
    }
  },

  previewImage(event) {
    const url = event.currentTarget.dataset.url
    if (!url) return
    wx.previewImage({
      urls: [url],
      current: url
    })
  },

  openLocation(event) {
    const longitude = Number(event.currentTarget.dataset.longitude)
    const latitude = Number(event.currentTarget.dataset.latitude)
    const name = event.currentTarget.dataset.name || '位置'
    if (!longitude || !latitude) return

    wx.openLocation({
      longitude,
      latitude,
      name
    })
  },

  handleRetry() {
    this.initPage()
  }
})
