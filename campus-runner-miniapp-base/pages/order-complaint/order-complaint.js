/**
 * 用户发起订单投诉页面。
 */

const auth = require('../../utils/auth')
const orderService = require('../../services/order')
const aiComplaintService = require('../../services/ai-complaint')
const { createRequestId } = require('../../utils/request-id')
const { FILE_BIZ_TYPE } = require('../../constants/file')
const { COMPLAINT_TYPE_OPTIONS, getComplaintTypeText } = require('../../constants/complaint')
const {
  ORDER_STATUS,
  canComplain,
  getFundStatusText,
  getOrderStatusClass,
  getOrderStatusText,
  getPayStatusText
} = require('../../constants/order')

const PARAM_ERROR_CODE = 10001
const REQUEST_BODY_ERROR_CODE = 10002
const CONTENT_MIN_LENGTH = 5
const CONTENT_MAX_LENGTH = 1000
const MAX_EVIDENCE_COUNT = 9

Page({
  data: {
    orderId: null,
    loading: false,
    loaded: false,
    submitting: false,
    confirmingSubmit: false,
    order: null,
    canSubmitComplaint: false,
    statusClass: '',

    complaintTypes: COMPLAINT_TYPE_OPTIONS,
    complaintType: null,
    complaintTypeText: '',
    complaintContent: '',
    evidenceFiles: [],
    evidenceFileIds: [],
    evidenceBizType: FILE_BIZ_TYPE.COMPLAINT_EVIDENCE,
    contentMinLength: CONTENT_MIN_LENGTH,
    contentMaxLength: CONTENT_MAX_LENGTH,
    maxEvidenceCount: MAX_EVIDENCE_COUNT,
    complaintRequestId: '',

    aiRawContent: '',
    aiAnalyzing: false,
    aiAnalysis: null
  },

  onLoad(options) {
    if (!auth.requireLogin()) {
      return
    }

    const orderId = options.orderId ? Number(options.orderId) : null

    if (!orderId) {
      wx.showToast({
        title: '订单ID为空',
        icon: 'none'
      })
      setTimeout(() => {
        wx.navigateBack()
      }, 800)
      return
    }

    this.setData({
      orderId
    })

    this.loadOrderDetail()
  },

  onPullDownRefresh() {
    this.loadOrderDetail().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadOrderDetail() {
    if (!this.data.orderId || this.data.loading) {
      return
    }

    this.setData({
      loading: true
    })

    try {
      const detail = await orderService.getOrderDetail(this.data.orderId)
      const formattedOrder = this.formatOrder(detail)
      const canSubmitComplaint = canComplain(detail)

      this.setData({
        loaded: true,
        order: formattedOrder,
        canSubmitComplaint,
        statusClass: getOrderStatusClass(detail)
      })
    } catch (error) {
      console.error('加载投诉订单失败：', error)
      this.setData({
        loaded: true,
        order: null,
        canSubmitComplaint: false,
        statusClass: ''
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  formatOrder(order) {
    if (!order) return null

    return {
      ...order,
      orderStatusTextDisplay: getOrderStatusText(order),
      payStatusTextDisplay: getPayStatusText(order),
      fundStatusTextDisplay: getFundStatusText(order),
      statusHint: this.getComplaintStatusHint(order)
    }
  },

  getComplaintStatusHint(order) {
    if (!order) return '订单不存在，无法发起投诉。'

    if (canComplain(order)) {
      return '订单已送达并等待确认，可提交投诉交由平台处理。'
    }

    if (order.orderStatus !== ORDER_STATUS.WAIT_CONFIRM) {
      return '只有待确认订单可以发起投诉。'
    }

    return '当前订单支付、资金或送达状态不满足投诉条件，请刷新订单后重试。'
  },

  onComplaintTypeTap(event) {
    const value = Number(event.currentTarget.dataset.value)
    const typeText = getComplaintTypeText(value)

    if (!typeText) return

    this.setData({
      complaintType: value,
      complaintTypeText: typeText,
      complaintRequestId: ''
    })
  },

  onComplaintContentInput(event) {
    this.setData({
      complaintContent: event.detail.value || '',
      complaintRequestId: ''
    })
  },

  onAiRawContentInput(event) {
    this.setData({
      aiRawContent: event.detail.value || ''
    })
  },

  formatAiAnalysis(analysis) {
    if (!analysis) return null

    return {
      ...analysis,
      keyIssuesText: (analysis.keyIssues || []).join('、'),
      missingEvidenceText: (analysis.missingEvidence || []).join('、'),
      riskSignalsText: (analysis.riskSignals || []).join('、'),
      recommendedActionsText: (analysis.recommendedActions || []).join('、'),
      suggestedComplaintTypeText:
        getComplaintTypeText(analysis.suggestedComplaintType) || analysis.suggestedComplaintType || '-',
      timelineText: (analysis.timeline || [])
        .map(function (item) {
          if (!item) return ''
          const time = item.occurredAt || item.time || ''
          const title = item.title || item.event || item.eventType || ''
          const content = item.content || item.summary || ''
          return [time, title, content].filter(Boolean).join(' ')
        })
        .filter(Boolean)
        .join('\n'),
      confidenceText:
        analysis.confidence === undefined || analysis.confidence === null
          ? '-'
          : `${Math.round(Number(analysis.confidence) * 100)}%`
    }
  },

  async analyzeComplaintDraft() {
    const rawContent = (this.data.aiRawContent || this.data.complaintContent || '').trim()

    if (rawContent.length < CONTENT_MIN_LENGTH) {
      wx.showToast({
        title: '请先输入投诉原始内容',
        icon: 'none'
      })
      return
    }

    this.setData({
      aiAnalyzing: true
    })

    try {
      const analysis = await aiComplaintService.analyzeComplaintDraft({
        requestId: createRequestId(),
        orderId: this.data.orderId,
        complaintText: rawContent,
        evidenceFileIds: this.data.evidenceFileIds
      })

      this.setData({
        aiAnalysis: this.formatAiAnalysis(analysis)
      })
    } catch (error) {
      wx.showToast({
        title: 'AI 整理失败，可继续普通投诉',
        icon: 'none'
      })
    } finally {
      this.setData({
        aiAnalyzing: false
      })
    }
  },

  applyAiSuggestedText() {
    const analysis = this.data.aiAnalysis

    if (!analysis || !analysis.suggestedText) {
      wx.showToast({
        title: '暂无建议文案',
        icon: 'none'
      })
      return
    }

    this.setData({
      complaintContent: analysis.suggestedText,
      complaintRequestId: ''
    })
  },

  onEvidenceChange(event) {
    this.setData({
      evidenceFiles: event.detail.files || [],
      evidenceFileIds: event.detail.fileIds || [],
      complaintRequestId: ''
    })
  },

  onEvidenceUploadFailed() {
    this.setData({
      complaintRequestId: ''
    })
  },

  ensureComplaintRequestId() {
    if (!this.data.complaintRequestId) {
      this.setData({
        complaintRequestId: createRequestId()
      })
    }
  },

  validateForm() {
    if (!this.data.order || !this.data.canSubmitComplaint) {
      wx.showToast({
        title: '当前订单暂不能投诉',
        icon: 'none'
      })
      this.loadOrderDetail()
      return false
    }

    if (!this.data.complaintType) {
      wx.showToast({
        title: '请选择投诉类型',
        icon: 'none'
      })
      return false
    }

    const content = (this.data.complaintContent || '').trim()
    if (content.length < CONTENT_MIN_LENGTH) {
      wx.showToast({
        title: '投诉内容至少5个字',
        icon: 'none'
      })
      return false
    }

    if (content.length > CONTENT_MAX_LENGTH) {
      wx.showToast({
        title: '投诉内容不能超过1000字',
        icon: 'none'
      })
      return false
    }

    if (this.data.evidenceFiles.some((item) => item.uploading)) {
      wx.showToast({
        title: '请等待证据上传完成',
        icon: 'none'
      })
      return false
    }

    if (this.data.evidenceFiles.some((item) => item.failed)) {
      wx.showToast({
        title: '请重试或删除上传失败的证据',
        icon: 'none'
      })
      return false
    }

    if (this.data.evidenceFileIds.length > MAX_EVIDENCE_COUNT) {
      wx.showToast({
        title: '证据数量不能超过9个',
        icon: 'none'
      })
      return false
    }

    return true
  },

  submitComplaint() {
    if (this.data.submitting || this.data.confirmingSubmit || !this.validateForm()) {
      return
    }

    this.setData({
      confirmingSubmit: true
    })

    wx.showModal({
      title: '提交投诉',
      content: '提交后订单将进入投诉处理中，由平台介入处理。确认提交投诉吗？',
      confirmText: '提交投诉',
      success: async (result) => {
        if (result.confirm) {
          await this.doSubmitComplaint()
        }
      },
      complete: () => {
        this.setData({
          confirmingSubmit: false
        })
      }
    })
  },

  async doSubmitComplaint() {
    const complaintContent = (this.data.complaintContent || '').trim()

    this.ensureComplaintRequestId()

    this.setData({
      submitting: true
    })

    try {
      await orderService.createComplaint(this.data.orderId, {
        requestId: this.data.complaintRequestId,
        complaintType: this.data.complaintType,
        complaintContent,
        evidenceFileIds: this.data.evidenceFileIds
      })

      wx.showToast({
        title: '投诉已提交',
        icon: 'success'
      })

      this.setData({
        complaintRequestId: ''
      })

      setTimeout(() => {
        const pages = getCurrentPages()
        if (pages.length > 1) {
          wx.navigateBack()
          return
        }

        wx.redirectTo({
          url: `/pages/order-detail/order-detail?orderId=${this.data.orderId}`
        })
      }, 600)
    } catch (error) {
      console.error('提交投诉失败：', error)

      if (error && (error.code === PARAM_ERROR_CODE || error.code === REQUEST_BODY_ERROR_CODE)) {
        this.setData({
          complaintRequestId: ''
        })
      }

      await this.loadOrderDetail()
    } finally {
      this.setData({
        submitting: false
      })
    }
  }
})
