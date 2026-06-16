/**
 * 通用文件上传组件。
 *
 * 功能：
 * 1. 支持图片上传。
 * 2. 支持 PDF 上传。
 * 3. 支持单文件/多文件。
 * 4. 上传成功后向父组件返回 fileId。
 * 5. 点击文件可预览。
 */

const fileApi = require('../../services/file')
const filePreview = require('../../utils/file-preview')
const fileConst = require('../../constants/file')

Component({
  properties: {
    /**
     * 业务类型。
     *
     * 1 学生证照片
     * 2 投诉证据
     * 3 取件凭证
     * 4 送达凭证
     * 5 其他
     */
    bizType: {
      type: Number,
      value: 5
    },

    /**
     * 最大文件数量。
     */
    maxCount: {
      type: Number,
      value: 1
    },

    /**
     * 是否禁用。
     */
    disabled: {
      type: Boolean,
      value: false
    },

    /**
     * 已上传文件列表。
     */
    value: {
      type: Array,
      value: []
    },

    /**
     * 是否显示 PDF 选择按钮。
     */
    showPdf: {
      type: Boolean,
      value: true
    }
  },

  data: {
    files: [],
    uploading: false
  },

  observers: {
    value(value) {
      if (Array.isArray(value)) {
        this.setData({
          files: value
        })
      }
    }
  },

  methods: {
    /**
     * 选择图片。
     */
    chooseImage() {
      if (!this.checkCanAdd()) {
        return
      }

      const remainCount = this.properties.maxCount - this.data.files.length

      wx.chooseMedia({
        count: remainCount,
        mediaType: ['image'],
        sourceType: ['album', 'camera'],
        sizeType: ['compressed'],
        success: (res) => {
          const selectedFiles = res.tempFiles.map((item) => ({
            path: item.tempFilePath,
            name: fileConst.getFileName(item.tempFilePath),
            size: item.size
          }))

          this.uploadSelectedFiles(selectedFiles)
        }
      })
    },

    /**
     * 选择 PDF 文件。
     */
    choosePdf() {
      if (!this.checkCanAdd()) {
        return
      }

      const remainCount = this.properties.maxCount - this.data.files.length

      wx.chooseMessageFile({
        count: remainCount,
        type: 'file',
        extension: ['pdf'],
        success: (res) => {
          const selectedFiles = res.tempFiles.map((item) => ({
            path: item.path,
            name: item.name,
            size: item.size
          }))

          this.uploadSelectedFiles(selectedFiles)
        }
      })
    },

    /**
     * 校验是否还能添加文件。
     */
    checkCanAdd() {
      if (this.properties.disabled || this.data.uploading) {
        return false
      }

      if (this.data.files.length >= this.properties.maxCount) {
        wx.showToast({
          title: '文件数量已达上限',
          icon: 'none'
        })
        return false
      }

      return true
    },

    /**
     * 上传已选择文件。
     */
    async uploadSelectedFiles(selectedFiles) {
      if (!selectedFiles || !selectedFiles.length) {
        return
      }

      for (let i = 0; i < selectedFiles.length; i++) {
        const localFile = selectedFiles[i]

        if (!this.validateLocalFile(localFile)) {
          continue
        }

        await this.uploadOneFile(localFile)
      }
    },

    /**
     * 前端文件校验。
     */
    validateLocalFile(localFile) {
      const ext = fileConst.getFileExt(localFile.name || localFile.path)

      if (!fileConst.isAllowedExt(ext)) {
        wx.showToast({
          title: '仅支持 jpg、png、webp、pdf',
          icon: 'none'
        })
        return false
      }

      if (localFile.size > fileConst.MAX_FILE_SIZE) {
        wx.showToast({
          title: '文件不能超过10MB',
          icon: 'none'
        })
        return false
      }

      return true
    },

    /**
     * 上传单个文件。
     */
    async uploadOneFile(localFile) {
      const tempId = 'local_' + Date.now() + '_' + Math.floor(Math.random() * 10000)

      const uploadingFile = {
        tempId,
        fileId: null,
        originalName: localFile.name || fileConst.getFileName(localFile.path),
        fileExt: fileConst.getFileExt(localFile.name || localFile.path),
        fileSize: localFile.size,
        fileSizeText: fileConst.formatFileSize(localFile.size),
        mimeType: '',
        bizType: this.properties.bizType,
        previewUrl: '',
        localPath: localFile.path,
        progress: 0,
        uploading: true,
        failed: false,
        errorMessage: ''
      }

      const nextFiles = this.data.files.concat([uploadingFile])

      this.setData({
        files: nextFiles,
        uploading: true
      })

      this.emitChange()

      try {
        const uploaded = await fileApi.uploadAppFile({
          filePath: localFile.path,
          bizType: this.properties.bizType,
          onProgress: (progress) => {
            this.updateFile(tempId, {
              progress
            })
          }
        })

        this.updateFile(tempId, {
          fileId: uploaded.fileId,
          originalName: uploaded.originalName,
          fileExt: uploaded.fileExt,
          mimeType: uploaded.mimeType,
          fileSize: uploaded.fileSize,
          fileSizeText: fileConst.formatFileSize(uploaded.fileSize || localFile.size),
          bizType: uploaded.bizType,
          previewUrl: uploaded.previewUrl,
          progress: 100,
          uploading: false,
          failed: false,
          errorMessage: ''
        })

        this.triggerEvent('uploaded', uploaded)
        this.emitChange()

        wx.showToast({
          title: '上传成功',
          icon: 'success'
        })
      } catch (error) {
        this.updateFile(tempId, {
          uploading: false,
          failed: true,
          progress: 0,
          errorMessage: (error && error.message) || '上传失败'
        })
        this.triggerEvent('uploadfailed', {
          file: localFile,
          error
        })
        this.emitChange()
      } finally {
        this.setData({
          uploading: false
        })
      }
    },

    /**
     * 重试失败文件上传。
     */
    async retryFile(event) {
      if (this.properties.disabled || this.data.uploading) {
        return
      }

      const index = event.currentTarget.dataset.index
      const file = this.data.files[index]

      if (!file || !file.failed || !file.localPath) {
        return
      }

      this.updateFile(file.tempId, {
        uploading: true,
        failed: false,
        progress: 0,
        errorMessage: ''
      })

      this.setData({
        uploading: true
      })

      this.emitChange()

      try {
        const uploaded = await fileApi.uploadAppFile({
          filePath: file.localPath,
          bizType: this.properties.bizType,
          onProgress: (progress) => {
            this.updateFile(file.tempId, {
              progress
            })
          }
        })

        this.updateFile(file.tempId, {
          fileId: uploaded.fileId,
          originalName: uploaded.originalName,
          fileExt: uploaded.fileExt,
          mimeType: uploaded.mimeType,
          fileSize: uploaded.fileSize,
          fileSizeText: fileConst.formatFileSize(uploaded.fileSize || file.fileSize),
          bizType: uploaded.bizType,
          previewUrl: uploaded.previewUrl,
          progress: 100,
          uploading: false,
          failed: false,
          errorMessage: ''
        })

        this.triggerEvent('uploaded', uploaded)
        this.emitChange()

        wx.showToast({
          title: '上传成功',
          icon: 'success'
        })
      } catch (error) {
        this.updateFile(file.tempId, {
          uploading: false,
          failed: true,
          progress: 0,
          errorMessage: (error && error.message) || '上传失败'
        })
        this.triggerEvent('uploadfailed', {
          file,
          error
        })
        this.emitChange()
      } finally {
        this.setData({
          uploading: false
        })
      }
    },

    /**
     * 更新某个文件。
     */
    updateFile(tempId, patch) {
      const files = this.data.files.map((item) => {
        if (item.tempId === tempId) {
          return Object.assign({}, item, patch)
        }

        return item
      })

      this.setData({
        files
      })
    },

    /**
     * 删除文件。
     *
     * 注意：
     * 当前后端没有删除文件接口，所以这里仅从当前表单中移除。
     */
    removeFile(event) {
      if (this.properties.disabled) {
        return
      }

      const index = event.currentTarget.dataset.index
      const files = this.data.files.filter((_item, itemIndex) => itemIndex !== index)

      this.setData({
        files
      })

      this.emitChange()
    },

    /**
     * 预览文件。
     */
    previewFile(event) {
      const index = event.currentTarget.dataset.index
      const file = this.data.files[index]

      if (!file || !file.fileId || file.uploading) {
        return
      }

      filePreview.previewFile(file)
    },

    /**
     * 通知父组件文件列表变化。
     */
    emitChange() {
      this.triggerEvent('change', {
        files: this.data.files,
        fileIds: this.data.files
          .filter((item) => !!item.fileId)
          .map((item) => item.fileId)
      })
    }
  }
})
