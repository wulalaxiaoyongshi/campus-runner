const auth = require('../../../utils/auth')
const fileService = require('../../../services/file')
const ocrService = require('../../../services/ocr')
const { createRequestId } = require('../../../utils/request-id')
const {
  OCR_BUSINESS_TYPE_OPTIONS,
  OCR_TYPE_OPTIONS,
  getOcrBusinessTypeText,
  getOcrTypeText,
  getOcrUploadBizType
} = require('../../../constants/ocr')

Page({
  data: {
    loading: false,
    ocrTypeOptions: OCR_TYPE_OPTIONS,
    businessTypeOptions: OCR_BUSINESS_TYPE_OPTIONS,
    ocrTypeRange: OCR_TYPE_OPTIONS.map((item) => item.label),
    businessTypeRange: OCR_BUSINESS_TYPE_OPTIONS.map((item) => item.label),
    ocrTypeIndex: 0,
    businessTypeIndex: OCR_BUSINESS_TYPE_OPTIONS.findIndex((item) => item.value === 'OTHER'),
    businessId: '',
    selectedFile: null,
    selectedFileName: '',
    selectedPreview: ''
  },

  onLoad() {
    if (!auth.requireLogin()) return
  },

  getCurrentOcrType() {
    const option = this.data.ocrTypeOptions[this.data.ocrTypeIndex]
    return option ? option.value : ''
  },

  getCurrentBusinessType() {
    const option = this.data.businessTypeOptions[this.data.businessTypeIndex]
    return option ? option.value : ''
  },

  onOcrTypeChange(event) {
    this.setData({
      ocrTypeIndex: Number(event.detail.value)
    })
  },

  onBusinessTypeChange(event) {
    this.setData({
      businessTypeIndex: Number(event.detail.value)
    })
  },

  onBusinessIdInput(event) {
    this.setData({
      businessId: event.detail.value || ''
    })
  },

  chooseImage() {
    if (this.data.loading) return

    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      sizeType: ['compressed'],
      success: (res) => {
        const file = res.tempFiles && res.tempFiles[0]
        if (!file) return

        this.setData({
          selectedFile: file,
          selectedFileName: this.getFileName(file.tempFilePath),
          selectedPreview: file.tempFilePath
        })
      }
    })
  },

  getFileName(filePath) {
    if (!filePath) return '已选择图片'
    const normalized = filePath.replace(/\\/g, '/')
    const index = normalized.lastIndexOf('/')
    return index >= 0 ? normalized.slice(index + 1) : normalized
  },

  previewSelectedImage() {
    if (!this.data.selectedPreview) return

    wx.previewImage({
      urls: [this.data.selectedPreview],
      current: this.data.selectedPreview
    })
  },

  validateForm() {
    if (!this.getCurrentOcrType()) return '请选择 OCR 类型'
    if (!this.getCurrentBusinessType()) return '请选择业务类型'
    if (!this.data.selectedFile || !this.data.selectedFile.tempFilePath) return '请选择图片'

    const businessId = String(this.data.businessId || '').trim()
    if (businessId && (!/^\d+$/.test(businessId) || Number(businessId) <= 0)) {
      return '业务ID必须是正整数'
    }

    return ''
  },

  buildCreatePayload(fileId) {
    const businessId = String(this.data.businessId || '').trim()
    const ocrType = this.getCurrentOcrType()
    const businessType = this.getCurrentBusinessType()

    return {
      requestId: `OCR_CREATE_${Date.now()}_${createRequestId()}`,
      ocrType,
      businessType,
      businessId: businessId ? Number(businessId) : null,
      fileId
    }
  },

  async handleUploadAndRecognize() {
    if (this.data.loading) return

    const validMessage = this.validateForm()
    if (validMessage) {
      wx.showToast({
        title: validMessage,
        icon: 'none'
      })
      return
    }

    const ocrType = this.getCurrentOcrType()
    const businessType = this.getCurrentBusinessType()
    const selectedFile = this.data.selectedFile

    this.setData({
      loading: true
    })

    try {
      wx.showLoading({
        title: '上传中...',
        mask: true
      })

      const uploadResult = await fileService.uploadAppFile({
        filePath: selectedFile.tempFilePath,
        bizType: getOcrUploadBizType(ocrType, businessType),
        accessLevel: 1
      })

      const fileId = uploadResult.fileId
      if (!fileId) {
        throw new Error('上传成功但未返回 fileId')
      }

      wx.showLoading({
        title: '创建任务...',
        mask: true
      })

      const job = await ocrService.createOcrJob(this.buildCreatePayload(fileId))
      const jobId = job && (job.jobId || job.id)

      if (!jobId) {
        throw new Error('OCR 任务创建成功但未返回 jobId')
      }

      wx.showToast({
        title: 'OCR任务已创建',
        icon: 'success'
      })

      setTimeout(() => {
        wx.redirectTo({
          url: `/pages/ocr/detail/detail?jobId=${jobId}`
        })
      }, 500)
    } catch (error) {
      console.error('创建 OCR 任务失败:', error)
      wx.showToast({
        title: (error && error.message) || 'OCR任务创建失败',
        icon: 'none'
      })
    } finally {
      wx.hideLoading()
      this.setData({
        loading: false
      })
    }
  },

  getOcrTypeText,
  getOcrBusinessTypeText
})
