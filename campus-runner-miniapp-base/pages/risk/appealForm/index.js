const auth = require('../../../utils/auth')
const riskService = require('../../../services/risk')
const { createRequestId } = require('../../../utils/request-id')
const { FILE_BIZ_TYPE } = require('../../../constants/file')

const MAX_EVIDENCE_COUNT = 9

const APPEAL_TYPES = [
  { label: '误判申诉', value: 'MISJUDGMENT' },
  { label: '账号正常说明', value: 'ACCOUNT_NORMAL' },
  { label: '设备正常说明', value: 'DEVICE_NORMAL' },
  { label: '其他', value: 'OTHER' }
]

Page({
  data: {
    submitting: false,
    submitRequestId: '',
    appealTypes: APPEAL_TYPES,
    appealTypeRange: APPEAL_TYPES.map((item) => item.label),
    appealTypeIndex: -1,
    reasonLength: 0,
    evidenceFiles: [],
    evidenceFileIds: [],
    evidenceBizType: FILE_BIZ_TYPE.COMPLAINT_EVIDENCE,
    maxEvidenceCount: MAX_EVIDENCE_COUNT,
    form: {
      riskCaseId: null,
      riskEventId: null,
      appealType: '',
      appealReason: '',
      evidenceFileIds: []
    }
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    this.setData({
      'form.riskCaseId': options.riskCaseId ? Number(options.riskCaseId) : null,
      'form.riskEventId': options.riskEventId ? Number(options.riskEventId) : null
    })
  },

  clearSubmitRequestId() {
    if (this.data.submitRequestId) {
      this.setData({
        submitRequestId: ''
      })
    }
  },

  ensureSubmitRequestId() {
    if (!this.data.submitRequestId) {
      this.setData({
        submitRequestId: `risk-appeal-${createRequestId()}`
      })
    }
  },

  onAppealTypeChange(event) {
    const index = Number(event.detail.value)
    const option = this.data.appealTypes[index]

    if (!option) return

    this.setData({
      appealTypeIndex: index,
      'form.appealType': option.value
    })
    this.clearSubmitRequestId()
  },

  onReasonInput(event) {
    const value = event.detail.value || ''

    this.setData({
      'form.appealReason': value,
      reasonLength: value.length
    })
    this.clearSubmitRequestId()
  },

  onEvidenceChange(event) {
    this.setData({
      evidenceFiles: event.detail.files || [],
      evidenceFileIds: event.detail.fileIds || [],
      'form.evidenceFileIds': event.detail.fileIds || []
    })
    this.clearSubmitRequestId()
  },

  onEvidenceUploadFailed() {
    this.clearSubmitRequestId()
  },

  validateForm() {
    const form = this.data.form
    const reason = (form.appealReason || '').trim()

    if (!form.riskCaseId && !form.riskEventId) {
      return '缺少风险记录，请从风控记录入口发起申诉'
    }

    if (!form.appealType) {
      return '请选择申诉类型'
    }

    if (!reason) {
      return '请填写申诉原因'
    }

    if (reason.length > 1000) {
      return '申诉原因不能超过1000字'
    }

    if (this.data.evidenceFiles.some((item) => item.uploading)) {
      return '请等待证据上传完成'
    }

    if (this.data.evidenceFiles.some((item) => item.failed)) {
      return '请重试或删除上传失败的证据'
    }

    if (this.data.evidenceFileIds.length > MAX_EVIDENCE_COUNT) {
      return '证据数量不能超过9个'
    }

    return ''
  },

  buildPayload() {
    const form = this.data.form

    return {
      requestId: this.data.submitRequestId,
      riskCaseId: form.riskCaseId || null,
      riskEventId: form.riskEventId || null,
      appealType: form.appealType,
      appealReason: (form.appealReason || '').trim(),
      evidenceFileIds: this.data.evidenceFileIds || []
    }
  },

  async handleSubmit() {
    if (this.data.submitting) return

    const validMessage = this.validateForm()
    if (validMessage) {
      wx.showToast({
        title: validMessage,
        icon: 'none'
      })
      return
    }

    wx.showModal({
      title: '提交申诉',
      content: '确认提交该风控申诉吗？平台会根据说明和证据进行核实。',
      confirmText: '提交',
      success: async (result) => {
        if (!result.confirm) return

        await this.submitAppeal()
      }
    })
  },

  async submitAppeal() {
    this.ensureSubmitRequestId()

    this.setData({
      submitting: true
    })

    try {
      await riskService.submitRiskAppeal(this.buildPayload())

      wx.showToast({
        title: '申诉已提交',
        icon: 'success'
      })

      this.setData({
        submitRequestId: ''
      })

      setTimeout(() => {
        const pages = getCurrentPages()
        const previousPage = pages[pages.length - 2]

        if (previousPage && previousPage.route === 'pages/risk/myAppeals/index') {
          previousPage.needRefreshOnShow = true
          wx.navigateBack()
          return
        }

        wx.redirectTo({
          url: '/pages/risk/myAppeals/index'
        })
      }, 500)
    } catch (error) {
      console.error('提交风控申诉失败:', error)

      if (error && error.code === 67403) {
        wx.showToast({
          title: '已存在风控申诉，请勿重复提交',
          icon: 'none'
        })
      } else if (error && error.code === 67402) {
        wx.showToast({
          title: '当前风险记录不属于你，无法申诉',
          icon: 'none'
        })
      } else if (error && error.code && error.code !== 10003) {
        // request 封装已展示后端 message，这里保留 requestId 以支持网络失败重试。
      }
    } finally {
      this.setData({
        submitting: false
      })
    }
  }
})
