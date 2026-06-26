const auth = require('../../utils/auth')
const afterSalesService = require('../../services/after-sales')
const { createRequestId } = require('../../utils/request-id')
const { FILE_BIZ_TYPE } = require('../../constants/file')

const PARAM_ERROR_CODES = [10001, 10002, 42002, 62002, 62003, 62010]
const MAX_EVIDENCE_COUNT = 9

Page({
  data: {
    complaintId: null,
    submitting: false,
    confirmingSubmit: false,
    evidenceFiles: [],
    evidenceFileIds: [],
    remark: '',
    requestId: '',
    evidenceBizType: FILE_BIZ_TYPE.COMPLAINT_EVIDENCE,
    maxEvidenceCount: MAX_EVIDENCE_COUNT
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const complaintId = options.complaintId ? Number(options.complaintId) : null
    if (!complaintId) {
      wx.showToast({
        title: '投诉ID为空',
        icon: 'none'
      })
      setTimeout(() => wx.navigateBack(), 800)
      return
    }

    this.setData({ complaintId })
  },

  onEvidenceChange(event) {
    this.setData({
      evidenceFiles: event.detail.files || [],
      evidenceFileIds: event.detail.fileIds || [],
      requestId: ''
    })
  },

  onEvidenceUploadFailed() {
    this.setData({
      requestId: ''
    })
  },

  onRemarkInput(event) {
    this.setData({
      remark: event.detail.value || '',
      requestId: ''
    })
  },

  ensureRequestId() {
    if (!this.data.requestId) {
      this.setData({
        requestId: createRequestId()
      })
    }
  },

  validateForm() {
    if (!this.data.evidenceFileIds.length) {
      wx.showToast({
        title: '请先上传证据图片',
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

    if ((this.data.remark || '').length > 500) {
      wx.showToast({
        title: '补充说明不能超过500字',
        icon: 'none'
      })
      return false
    }

    return true
  },

  submitEvidence() {
    if (this.data.submitting || this.data.confirmingSubmit || !this.validateForm()) return

    this.setData({ confirmingSubmit: true })

    wx.showModal({
      title: '补充证据',
      content: '确认提交补充证据吗？提交后将写入售后进度。',
      confirmText: '提交证据',
      success: async (result) => {
        if (result.confirm) {
          await this.doSubmitEvidence()
        }
      },
      complete: () => {
        this.setData({ confirmingSubmit: false })
      }
    })
  },

  async doSubmitEvidence() {
    this.ensureRequestId()
    this.setData({ submitting: true })

    try {
      await afterSalesService.addComplaintEvidences(this.data.complaintId, {
        requestId: this.data.requestId,
        evidenceFileIds: this.data.evidenceFileIds,
        remark: (this.data.remark || '').trim()
      })

      wx.showToast({
        title: '证据已提交',
        icon: 'success'
      })

      this.setData({ requestId: '' })
      setTimeout(() => wx.navigateBack(), 600)
    } catch (error) {
      console.error('补充投诉证据失败：', error)
      if (error && error.code === 62003) {
        wx.showToast({
          title: '状态已变化，请刷新后重试',
          icon: 'none'
        })
      }
      if (error && PARAM_ERROR_CODES.indexOf(error.code) >= 0) {
        this.setData({ requestId: '' })
      }
    } finally {
      this.setData({ submitting: false })
    }
  }
})
