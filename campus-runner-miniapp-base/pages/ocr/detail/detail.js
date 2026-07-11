const auth = require('../../../utils/auth')
const ocrService = require('../../../services/ocr')
const { createRequestId } = require('../../../utils/request-id')
const {
  getOcrBusinessTypeText,
  getOcrStatusClass,
  getOcrStatusText,
  getOcrTypeText,
  isOcrRunning
} = require('../../../constants/ocr')
const { formatDateTime } = require('../../../utils/format')

const POLLING_INTERVAL = 2000

Page({
  data: {
    jobId: null,
    loading: false,
    loaded: false,
    retrying: false,
    polling: false,
    retryRequestId: '',
    detail: null,
    fields: []
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const jobId = options.jobId ? Number(options.jobId) : null
    if (!jobId) {
      wx.showToast({
        title: 'OCR任务ID为空',
        icon: 'none'
      })
      setTimeout(() => {
        wx.navigateBack()
      }, 800)
      return
    }

    this.setData({
      jobId
    })
    this.loadDetail()
  },

  onShow() {
    if (this.data.detail && isOcrRunning(this.data.detail.jobStatus)) {
      this.startPolling()
    }
  },

  onHide() {
    this.stopPolling()
  },

  onUnload() {
    this.stopPolling()
  },

  async loadDetail(silent) {
    if (!this.data.jobId || (this.data.loading && !silent)) return

    if (!silent) {
      this.setData({
        loading: true
      })
    }

    try {
      const detail = await ocrService.getOcrJobDetail(this.data.jobId)
      const formattedDetail = this.formatDetail(detail)

      this.setData({
        loaded: true,
        detail: formattedDetail,
        fields: (Array.isArray(detail && detail.fields) ? detail.fields : []).map((item, index) =>
          this.formatField(item, index)
        )
      })

      if (isOcrRunning(formattedDetail.jobStatus)) {
        this.startPolling()
      } else {
        this.stopPolling()
      }
    } catch (error) {
      console.error('加载 OCR 详情失败:', error)
      this.setData({
        loaded: true
      })
    } finally {
      if (!silent) {
        this.setData({
          loading: false
        })
      }
    }
  },

  startPolling() {
    if (this.pollingTimer) {
      this.setData({
        polling: true
      })
      return
    }

    this.setData({
      polling: true
    })

    this.pollingTimer = setInterval(() => {
      this.loadDetail(true)
    }, POLLING_INTERVAL)
  },

  stopPolling() {
    if (this.pollingTimer) {
      clearInterval(this.pollingTimer)
      this.pollingTimer = null
    }

    if (this.data.polling) {
      this.setData({
        polling: false
      })
    }
  },

  formatDetail(detail) {
    if (!detail) return null

    return {
      ...detail,
      ocrTypeTextDisplay: getOcrTypeText(detail.ocrType, detail.ocrTypeText),
      businessTypeTextDisplay: getOcrBusinessTypeText(detail.businessType, detail.businessTypeText),
      jobStatusTextDisplay: getOcrStatusText(detail.jobStatus, detail.jobStatusText),
      statusClass: getOcrStatusClass(detail.jobStatus),
      qualityScoreText: this.formatScore(detail.qualityScore),
      createTimeText: formatDateTime(detail.createTime),
      finishTimeText: formatDateTime(detail.finishTime),
      retryText: `${detail.retryCount || 0}/${detail.maxRetryCount || 0}`,
      running: isOcrRunning(detail.jobStatus),
      failed: detail.jobStatus === 'FAILED',
      manualReview: detail.jobStatus === 'MANUAL_REVIEW',
      success: detail.jobStatus === 'SUCCESS'
    }
  },

  formatField(field, index) {
    return {
      ...field,
      idKey: field.fieldId || `${field.fieldName || 'field'}-${index}`,
      confidenceText: this.formatScore(field.confidence),
      fieldStatusTextDisplay: field.fieldStatusText || field.fieldStatus || '-'
    }
  },

  formatScore(value) {
    if (value === undefined || value === null || value === '') return '-'
    const numberValue = Number(value)
    return Number.isNaN(numberValue) ? String(value) : numberValue.toFixed(2)
  },

  ensureRetryRequestId() {
    if (!this.data.retryRequestId) {
      this.setData({
        retryRequestId: `OCR_RETRY_${Date.now()}_${createRequestId()}`
      })
    }
  },

  async handleRetry() {
    if (!this.data.detail || !this.data.detail.failed || this.data.retrying) return

    wx.showModal({
      title: '重试识别',
      content: '确认重新提交该 OCR 任务进行识别吗？',
      confirmText: '重试',
      success: async (result) => {
        if (!result.confirm) return

        await this.submitRetry()
      }
    })
  },

  async submitRetry() {
    this.ensureRetryRequestId()

    this.setData({
      retrying: true
    })

    try {
      await ocrService.retryOcrJob(this.data.jobId, {
        requestId: this.data.retryRequestId
      })

      wx.showToast({
        title: '已重新提交',
        icon: 'success'
      })

      this.setData({
        retryRequestId: ''
      })

      await this.loadDetail()
      this.startPolling()
    } catch (error) {
      console.error('重试 OCR 任务失败:', error)
    } finally {
      this.setData({
        retrying: false
      })
    }
  },

  previewFile() {
    const detail = this.data.detail
    if (!detail || !detail.filePreviewUrl) {
      wx.showToast({
        title: '暂无文件预览地址',
        icon: 'none'
      })
      return
    }

    wx.previewImage({
      urls: [detail.filePreviewUrl],
      current: detail.filePreviewUrl
    })
  },

  handleRefresh() {
    this.loadDetail()
  }
})
