const auth = require('../../utils/auth')
const reviewCreditService = require('../../services/review-credit')
const { createRequestId } = require('../../utils/request-id')
const { FILE_BIZ_TYPE } = require('../../constants/file')
const {
  APPEAL_REASON_TYPE_OPTIONS,
  formatReviewItem
} = require('../../constants/review-credit')

const PARAM_ERROR_CODE = 10001
const REQUEST_BODY_ERROR_CODE = 10002
const REASON_MAX_LENGTH = 1000
const MAX_EVIDENCE_COUNT = 9
const REVIEW_APPEAL_CACHE_KEY = 'review_appeal_cache'

Page({
  data: {
    reviewId: null,
    review: null,
    submitting: false,
    confirmingSubmit: false,
    reasonTypes: APPEAL_REASON_TYPE_OPTIONS,
    reasonTypePickerRange: APPEAL_REASON_TYPE_OPTIONS.map((item) => item.label),
    reasonTypePickerIndex: 0,
    reasonType: APPEAL_REASON_TYPE_OPTIONS[0].value,
    reason: '',
    evidenceFiles: [],
    evidenceFileIds: [],
    evidenceBizType: FILE_BIZ_TYPE.OTHER,
    reasonMaxLength: REASON_MAX_LENGTH,
    maxEvidenceCount: MAX_EVIDENCE_COUNT,
    appealRequestId: ''
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const reviewId = options.reviewId ? Number(options.reviewId) : null
    if (!reviewId) {
      wx.showToast({
        title: '评价ID为空',
        icon: 'none'
      })
      setTimeout(() => {
        wx.navigateBack()
      }, 800)
      return
    }

    const cachedReview = wx.getStorageSync(REVIEW_APPEAL_CACHE_KEY)
    const review = cachedReview && String(cachedReview.id) === String(reviewId)
      ? formatReviewItem(cachedReview)
      : null

    this.setData({
      reviewId,
      review
    })
  },

  onReasonTypeChange(event) {
    const index = Number(event.detail.value)
    const option = this.data.reasonTypes[index]
    if (!option) return

    this.setData({
      reasonTypePickerIndex: index,
      reasonType: option.value,
      appealRequestId: ''
    })
  },

  onReasonInput(event) {
    this.setData({
      reason: event.detail.value || '',
      appealRequestId: ''
    })
  },

  onEvidenceChange(event) {
    this.setData({
      evidenceFiles: event.detail.files || [],
      evidenceFileIds: event.detail.fileIds || [],
      appealRequestId: ''
    })
  },

  onEvidenceUploadFailed() {
    this.setData({
      appealRequestId: ''
    })
  },

  ensureAppealRequestId() {
    if (!this.data.appealRequestId) {
      this.setData({
        appealRequestId: createRequestId()
      })
    }
  },

  validateForm() {
    const reason = (this.data.reason || '').trim()
    if (!reason) {
      wx.showToast({
        title: '请填写申诉原因',
        icon: 'none'
      })
      return false
    }

    if (reason.length > REASON_MAX_LENGTH) {
      wx.showToast({
        title: '申诉原因不能超过1000字',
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
        title: '证据最多上传9个',
        icon: 'none'
      })
      return false
    }

    return true
  },

  submitAppeal() {
    if (this.data.submitting || this.data.confirmingSubmit || !this.validateForm()) return

    this.setData({
      confirmingSubmit: true
    })

    wx.showModal({
      title: '提交评价申诉',
      content: '申诉会提交给平台审核，审核期间评价状态以服务端为准。',
      confirmText: '提交申诉',
      success: async (result) => {
        if (result.confirm) {
          await this.doSubmitAppeal()
        }
      },
      complete: () => {
        this.setData({
          confirmingSubmit: false
        })
      }
    })
  },

  async doSubmitAppeal() {
    this.ensureAppealRequestId()

    this.setData({
      submitting: true
    })

    try {
      await reviewCreditService.createReviewAppeal(this.data.reviewId, {
        requestId: this.data.appealRequestId,
        reasonType: this.data.reasonType,
        reason: (this.data.reason || '').trim(),
        evidenceFileIds: this.data.evidenceFileIds
      })

      wx.showToast({
        title: '申诉已提交',
        icon: 'success'
      })

      this.setData({
        appealRequestId: ''
      })
      wx.removeStorageSync(REVIEW_APPEAL_CACHE_KEY)

      setTimeout(() => {
        wx.navigateBack()
      }, 600)
    } catch (error) {
      console.error('提交评价申诉失败：', error)
      if (error && (error.code === PARAM_ERROR_CODE || error.code === REQUEST_BODY_ERROR_CODE)) {
        this.setData({
          appealRequestId: ''
        })
      }
    } finally {
      this.setData({
        submitting: false
      })
    }
  }
})
