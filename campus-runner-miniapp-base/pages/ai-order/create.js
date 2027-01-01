const auth = require('../../utils/auth')
const aiOrderService = require('../../services/ai-order')
const { createRequestId } = require('../../utils/request-id')
const { formatMoney, formatDateTime, formatText } = require('../../utils/format')

const DRAFT_VERSION_CONFLICT_CODE = 67005

const NORMALIZED_FIELD_LABELS = {
  categoryId: '服务分类',
  pickupLocationId: '取件地点',
  pickupAddressDetail: '取件详细地址',
  pickupCode: '取件码',
  deliveryLocationId: '送达地点',
  deliveryAddressDetail: '送达详细地址',
  contactName: '联系人',
  contactPhone: '联系电话',
  itemDescription: '物品描述',
  orderRemark: '备注',
  weightKg: '重量',
  expectDeliveryTime: '期望送达时间'
}

Page({
  data: {
    parsing: false,
    clarifying: false,
    quoting: false,
    confirming: false,
    deleting: false,
    refreshingDraft: false,
    showAdvancedFields: false,
    text: '',
    clarifyAnswer: '',
    slotOverridesJson: '{}',
    draft: null,
    quote: null,
    quoteExpired: false,
    countdownText: ''
  },

  quoteTimer: null,
  parseRequestId: null,
  clarifyRequestId: null,
  quoteRequestId: null,
  confirmRequestId: null,

  onLoad() {
    auth.requireLogin()
  },

  onUnload() {
    this.clearQuoteTimer()
  },

  onTextInput(event) {
    this.clearOperationRequestId('parse')
    this.setData({ text: event.detail.value || '' })
  },

  onClarifyInput(event) {
    this.clearOperationRequestId('clarify')
    this.setData({ clarifyAnswer: event.detail.value || '' })
  },

  onOverridesInput(event) {
    this.clearOperationRequestId('clarify')
    this.setData({ slotOverridesJson: event.detail.value || '{}' })
  },

  getOperationRequestId(type) {
    const key = `${type}RequestId`
    if (!this[key]) {
      this[key] = createRequestId()
    }
    return this[key]
  },

  clearOperationRequestId(type) {
    this[`${type}RequestId`] = null
  },

  clearAllOperationRequestIds() {
    this.clearOperationRequestId('parse')
    this.clearOperationRequestId('clarify')
    this.clearOperationRequestId('quote')
    this.clearOperationRequestId('confirm')
  },

  parseJson(value) {
    try {
      return value && value.trim() ? JSON.parse(value) : {}
    } catch (error) {
      wx.showToast({ title: '字段覆盖必须是合法 JSON', icon: 'none' })
      throw error
    }
  },

  isDraftVersionConflict(error) {
    return (
      error &&
      (Number(error.code) === DRAFT_VERSION_CONFLICT_CODE ||
        String(error.message || '').indexOf('版本冲突') !== -1)
    )
  },

  async handleDraftVersionConflict(message) {
    this.clearQuoteTimer()
    this.clearOperationRequestId('clarify')
    this.clearOperationRequestId('quote')
    this.clearOperationRequestId('confirm')
    this.setData({
      refreshingDraft: true,
      quote: null,
      quoteExpired: false,
      countdownText: ''
    })
    try {
      await this.refreshDraft()
      wx.showToast({
        title: message || '草稿已更新，请重新确认后再提交',
        icon: 'none'
      })
    } finally {
      this.setData({ refreshingDraft: false })
    }
  },

  formatNormalizedFields(normalizedOrder) {
    const order = normalizedOrder || {}
    return Object.keys(NORMALIZED_FIELD_LABELS)
      .map(function (key) {
        const value = order[key]
        if (value === undefined || value === null || value === '') return null
        return {
          key,
          label: NORMALIZED_FIELD_LABELS[key],
          valueText: typeof value === 'object' ? JSON.stringify(value) : String(value)
        }
      })
      .filter(Boolean)
  },

  formatDraft(draft) {
    if (!draft) return null
    return {
      ...draft,
      statusText: formatText(draft.status),
      createTimeText: formatDateTime(draft.createTime),
      expiresAtText: formatDateTime(draft.expiresAt),
      slots: (draft.slots || []).map(function (slot) {
        return {
          ...slot,
          valueText:
            slot.value === undefined || slot.value === null || slot.value === ''
              ? '-'
              : typeof slot.value === 'object'
                ? JSON.stringify(slot.value)
                : String(slot.value),
          statusClass: slot.status === 'MISSING' || slot.status === 'INVALID' ? 'missing' : ''
        }
      }),
      normalizedFields: this.formatNormalizedFields(draft.normalizedOrder),
      normalizedOrderText: JSON.stringify(draft.normalizedOrder || {}, null, 2)
    }
  },

  formatQuote(quote) {
    if (!quote) return null
    const payableAmount = quote.payableAmount === undefined || quote.payableAmount === null
      ? quote.totalAmount
      : quote.payableAmount

    return {
      ...quote,
      originalAmountText: formatMoney(quote.originalAmount, '-'),
      discountAmountText: formatMoney(quote.discountAmount, '-'),
      payableAmountText: formatMoney(payableAmount, '-'),
      generatedAtText: formatDateTime(quote.generatedAt),
      expiresAtText: formatDateTime(quote.expiresAt),
      components: (quote.components || []).map(function (component, index) {
        return {
          ...component,
          componentKey: component.id || component.ruleCode || component.componentType || index,
          componentNameText: formatText(
            component.componentTypeName || component.ruleCode || component.description
          ),
          amountText: formatMoney(component.amount, '-')
        }
      })
    }
  },

  async parseDraft() {
    if (this.data.parsing) return
    const text = (this.data.text || '').trim()
    if (text.length < 2) {
      wx.showToast({ title: '请输入下单描述', icon: 'none' })
      return
    }

    this.clearQuoteTimer()
    this.setData({ parsing: true, quote: null })
    try {
      const draft = await aiOrderService.parseNaturalLanguageOrder({
        requestId: this.getOperationRequestId('parse'),
        text
      })
      this.clearOperationRequestId('parse')
      this.clearOperationRequestId('clarify')
      this.clearOperationRequestId('quote')
      this.clearOperationRequestId('confirm')
      this.setData({
        draft: this.formatDraft(draft),
        clarifyAnswer: '',
        slotOverridesJson: '{}',
        showAdvancedFields: false,
        quoteExpired: false,
        countdownText: ''
      })
    } finally {
      this.setData({ parsing: false })
    }
  },

  async clarifyDraft() {
    if (!this.data.draft || this.data.clarifying) return
    const answer = (this.data.clarifyAnswer || '').trim()
    if (!answer) {
      wx.showToast({ title: '请输入补充信息', icon: 'none' })
      return
    }

    this.clearQuoteTimer()
    this.setData({ clarifying: true, quote: null })
    try {
      const slotOverrides = this.parseJson(this.data.slotOverridesJson)
      const draft = await aiOrderService.clarifyAiOrderDraft(this.data.draft.draftId, {
        requestId: this.getOperationRequestId('clarify'),
        answer,
        slotOverrides,
        version: this.data.draft.version || 0
      })
      this.clearOperationRequestId('clarify')
      this.clearOperationRequestId('quote')
      this.clearOperationRequestId('confirm')
      this.setData({
        draft: this.formatDraft(draft),
        clarifyAnswer: '',
        slotOverridesJson: '{}',
        showAdvancedFields: false,
        quoteExpired: false,
        countdownText: ''
      })
    } catch (error) {
      if (this.isDraftVersionConflict(error)) {
        await this.handleDraftVersionConflict('草稿内容已变化，请查看最新结果后重新补充')
      }
    } finally {
      this.setData({ clarifying: false })
    }
  },

  async refreshDraft() {
    if (!this.data.draft) return
    const draft = await aiOrderService.getAiOrderDraft(this.data.draft.draftId)
    this.setData({ draft: this.formatDraft(draft) })
  },

  toggleAdvancedFields() {
    this.setData({
      showAdvancedFields: !this.data.showAdvancedFields
    })
  },

  async quoteDraft() {
    if (!this.data.draft || this.data.quoting) return
    this.clearQuoteTimer()
    this.setData({ quoting: true, quote: null, quoteExpired: false, countdownText: '' })
    try {
      const quote = await aiOrderService.quoteAiOrderDraft(this.data.draft.draftId, {
        requestId: this.getOperationRequestId('quote')
      })
      this.clearOperationRequestId('quote')
      this.clearOperationRequestId('confirm')
      this.setData({ quote: this.formatQuote(quote), quoteExpired: false })
      this.startQuoteTimer()
      await this.refreshDraft()
    } catch (error) {
      if (this.isDraftVersionConflict(error)) {
        await this.handleDraftVersionConflict('草稿版本已变化，请重新生成报价')
      }
    } finally {
      this.setData({ quoting: false })
    }
  },

  startQuoteTimer() {
    this.clearQuoteTimer()
    this.quoteTimer = setInterval(() => {
      const quote = this.data.quote
      if (!quote || !quote.expiresAt) return
      const left = new Date(quote.expiresAt).getTime() - Date.now()
      if (left <= 0) {
        this.setData({ quoteExpired: true, countdownText: '报价已过期' })
        this.clearQuoteTimer()
        return
      }
      const seconds = Math.ceil(left / 1000)
      this.setData({ countdownText: `${seconds} 秒后过期` })
    }, 1000)
  },

  clearQuoteTimer() {
    if (this.quoteTimer) {
      clearInterval(this.quoteTimer)
      this.quoteTimer = null
    }
  },

  confirmDraft() {
    if (!this.data.draft || !this.data.quote || this.data.quoteExpired) {
      wx.showToast({ title: '请先生成有效报价', icon: 'none' })
      return
    }

    wx.showModal({
      title: '确认创建订单',
      content: '请确认 AI 解析字段和报价无误。确认后将创建真实订单。',
      confirmText: '创建订单',
      success: async (res) => {
        if (!res.confirm) return
        await this.doConfirmDraft()
      }
    })
  },

  async doConfirmDraft() {
    if (this.data.confirming) return
    this.setData({ confirming: true })
    try {
      const order = await aiOrderService.confirmAiOrderDraft(this.data.draft.draftId, {
        requestId: this.getOperationRequestId('confirm'),
        draftVersion: this.data.draft.version || 0,
        quoteId: this.data.quote.quoteId || this.data.quote.id,
        confirm: true
      })
      this.clearOperationRequestId('confirm')
      const orderId = order.orderId || (order.order && order.order.orderId)
      wx.showToast({ title: '订单已创建', icon: 'success' })
      setTimeout(() => {
        wx.redirectTo({ url: `/pages/order-detail/order-detail?orderId=${orderId}` })
      }, 500)
    } catch (error) {
      if (this.isDraftVersionConflict(error)) {
        await this.handleDraftVersionConflict('草稿已更新，请重新生成报价后再创建订单')
      }
    } finally {
      this.setData({ confirming: false })
    }
  },

  deleteDraft() {
    if (!this.data.draft || this.data.deleting) return
    wx.showModal({
      title: '删除草稿',
      content: '确认删除当前智能下单草稿？',
      confirmText: '删除',
      success: async (res) => {
        if (!res.confirm) return
        this.setData({ deleting: true })
        try {
          await aiOrderService.deleteAiOrderDraft(this.data.draft.draftId)
          this.clearQuoteTimer()
          this.clearAllOperationRequestIds()
          this.setData({ draft: null, quote: null, quoteExpired: false, countdownText: '' })
          wx.showToast({ title: '草稿已删除', icon: 'success' })
        } finally {
          this.setData({ deleting: false })
        }
      }
    })
  }
})
