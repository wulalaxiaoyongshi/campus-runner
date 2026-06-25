const auth = require('../../utils/auth')
const reviewCreditService = require('../../services/review-credit')
const { createRequestId } = require('../../utils/request-id')
const { FILE_BIZ_TYPE } = require('../../constants/file')
const { REVIEW_TAG_OPTIONS, getRatingStars } = require('../../constants/review-credit')

const PARAM_ERROR_CODE = 10001
const REQUEST_BODY_ERROR_CODE = 10002
const CONTENT_MAX_LENGTH = 1000
const MAX_TAG_COUNT = 10
const MAX_EVIDENCE_COUNT = 9

Page({
  data: {
    orderId: null,
    loading: false,
    loaded: false,
    loadError: false,
    submitting: false,
    confirmingSubmit: false,
    reviewStatus: null,
    canReview: false,

    rating: 5,
    ratingStars: getRatingStars(5),
    content: '',
    tags: REVIEW_TAG_OPTIONS.map((item) => ({ label: item, selected: false })),
    selectedTags: [],
    anonymous: false,
    evidenceFiles: [],
    evidenceFileIds: [],
    evidenceBizType: FILE_BIZ_TYPE.OTHER,
    contentMaxLength: CONTENT_MAX_LENGTH,
    maxEvidenceCount: MAX_EVIDENCE_COUNT,
    reviewRequestId: ''
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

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
    this.loadReviewStatus()
  },

  onPullDownRefresh() {
    this.loadReviewStatus().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadReviewStatus() {
    if (!this.data.orderId || this.data.loading) return

    this.setData({
      loading: true,
      loadError: false
    })

    try {
      const status = await reviewCreditService.getOrderReviewStatus(this.data.orderId)
      this.setData({
        loaded: true,
        reviewStatus: status,
        canReview: !!(status && status.canReview)
      })
    } catch (error) {
      console.error('加载评价状态失败：', error)
      this.setData({
        loaded: true,
        loadError: true,
        reviewStatus: null,
        canReview: false
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  selectRating(event) {
    const rating = Number(event.currentTarget.dataset.value)
    if (!rating || rating === this.data.rating) return

    this.setData({
      rating,
      ratingStars: getRatingStars(rating),
      reviewRequestId: ''
    })
  },

  toggleTag(event) {
    const tag = event.currentTarget.dataset.tag
    if (!tag) return

    const selectedTags = this.data.selectedTags.slice()
    const index = selectedTags.indexOf(tag)
    if (index >= 0) {
      selectedTags.splice(index, 1)
    } else {
      if (selectedTags.length >= MAX_TAG_COUNT) {
        wx.showToast({
          title: '标签最多选择10个',
          icon: 'none'
        })
        return
      }
      selectedTags.push(tag)
    }

    this.setData({
      selectedTags,
      tags: this.data.tags.map((item) => ({
        ...item,
        selected: selectedTags.indexOf(item.label) >= 0
      })),
      reviewRequestId: ''
    })
  },

  onContentInput(event) {
    this.setData({
      content: event.detail.value || '',
      reviewRequestId: ''
    })
  },

  onAnonymousChange(event) {
    this.setData({
      anonymous: !!event.detail.value,
      reviewRequestId: ''
    })
  },

  onEvidenceChange(event) {
    this.setData({
      evidenceFiles: event.detail.files || [],
      evidenceFileIds: event.detail.fileIds || [],
      reviewRequestId: ''
    })
  },

  onEvidenceUploadFailed() {
    this.setData({
      reviewRequestId: ''
    })
  },

  ensureReviewRequestId() {
    if (!this.data.reviewRequestId) {
      this.setData({
        reviewRequestId: createRequestId()
      })
    }
  },

  validateForm() {
    if (!this.data.canReview) {
      wx.showToast({
        title: this.data.reviewStatus && this.data.reviewStatus.cannotReviewReason
          ? this.data.reviewStatus.cannotReviewReason
          : '当前订单暂不能评价',
        icon: 'none'
      })
      this.loadReviewStatus()
      return false
    }

    if (this.data.rating < 1 || this.data.rating > 5) {
      wx.showToast({
        title: '请选择1-5星评分',
        icon: 'none'
      })
      return false
    }

    if ((this.data.content || '').length > CONTENT_MAX_LENGTH) {
      wx.showToast({
        title: '评价内容不能超过1000字',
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

  submitReview() {
    if (this.data.submitting || this.data.confirmingSubmit || !this.validateForm()) return

    this.setData({
      confirmingSubmit: true
    })

    wx.showModal({
      title: '提交评价',
      content: '提交后评价将影响双方信用记录，请确认内容真实、客观。',
      confirmText: '提交评价',
      success: async (result) => {
        if (result.confirm) {
          await this.doSubmitReview()
        }
      },
      complete: () => {
        this.setData({
          confirmingSubmit: false
        })
      }
    })
  },

  async doSubmitReview() {
    this.ensureReviewRequestId()

    this.setData({
      submitting: true
    })

    try {
      await reviewCreditService.createOrderReview(this.data.orderId, {
        requestId: this.data.reviewRequestId,
        rating: this.data.rating,
        content: (this.data.content || '').trim(),
        tags: this.data.selectedTags,
        anonymous: this.data.anonymous,
        evidenceFileIds: this.data.evidenceFileIds
      })

      wx.showToast({
        title: '评价已提交',
        icon: 'success'
      })

      this.setData({
        reviewRequestId: ''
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
      console.error('提交评价失败：', error)
      if (error && (error.code === PARAM_ERROR_CODE || error.code === REQUEST_BODY_ERROR_CODE)) {
        this.setData({
          reviewRequestId: ''
        })
      }
      await this.loadReviewStatus()
    } finally {
      this.setData({
        submitting: false
      })
    }
  },

  handleRetry() {
    this.loadReviewStatus()
  }
})
