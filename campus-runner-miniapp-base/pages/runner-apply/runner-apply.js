/**
 * 跑腿员申请页面。
 *
 * 功能：
 * 1. 自动读取当前用户资料。
 * 2. 加载宿舍楼地点。
 * 3. 选择并上传学生证照片。
 * 4. 拿到 studentCardFileId 后提交跑腿员申请。
 */

const auth = require('../../utils/auth')
const storage = require('../../utils/storage')
const userService = require('../../services/user')
const locationService = require('../../services/location')
const runnerService = require('../../services/runner')
const fileService = require('../../services/file')
const { FILE_BIZ_TYPE, MAX_FILE_SIZE, formatFileSize } = require('../../constants/file')
const { canApplyRunner, getRunnerStatusText } = require('../../constants/runner')

Page({
  data: {
    loading: false,
    submitting: false,

    userInfo: null,

    form: {
      realName: '',
      phone: '',
      studentNo: '',
      college: '',
      dormLocationId: null,
      studentCardFileId: null
    },

    dormList: [],
    dormPickerList: [],
    dormPickerIndex: -1,

    /**
     * 学生证照片上传状态。
     */
    studentCardUploading: false,
    studentCardUploadProgress: 0,
    studentCardPreviewPath: '',
    studentCardFileName: '',
    studentCardFileSizeText: '',
    studentCardFileId: null
  },

  async onLoad() {
    if (!auth.requireLogin()) {
      return
    }

    await this.initPage()
  },

  async initPage() {
    this.setData({
      loading: true
    })

    try {
      await Promise.all([this.loadCurrentUser(), this.loadDormLocations()])
    } catch (error) {
      console.error('初始化跑腿员申请页面失败：', error)
      wx.showToast({
        title: '页面加载失败',
        icon: 'none'
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  async loadCurrentUser() {
    const userInfo = await userService.getCurrentUser()

    storage.setUserInfo(userInfo)

    if (!canApplyRunner(userInfo.runnerStatus)) {
      wx.showModal({
        title: '暂不能申请',
        content: `当前跑腿员状态：${getRunnerStatusText(userInfo.runnerStatus)}`,
        showCancel: false,
        success: () => {
          wx.redirectTo({
            url: '/pages/runner-status/runner-status'
          })
        }
      })
      return
    }

    this.setData({
      userInfo,
      form: {
        ...this.data.form,
        realName: userInfo.realName || '',
        phone: userInfo.phone || '',
        studentNo: userInfo.studentNo || '',
        college: userInfo.college || ''
      }
    })
  },

  async loadDormLocations() {
    const list = await locationService.getLocationList()
    const safeList = Array.isArray(list) ? list : []

    const dormList = safeList
      .filter((item) => Number(item.locationType) === 2)
      .sort((a, b) => {
        const sortA = Number(a.sortNo || 0)
        const sortB = Number(b.sortNo || 0)

        if (sortA !== sortB) {
          return sortA - sortB
        }

        return Number(a.locationId || 0) - Number(b.locationId || 0)
      })

    this.setData({
      dormList,
      dormPickerList: dormList.map((item) => item.locationName)
    })
  },

  onInput(event) {
    const field = event.currentTarget.dataset.field
    const value = event.detail.value

    this.setData({
      [`form.${field}`]: value
    })
  },

  onDormChange(event) {
    const index = Number(event.detail.value)
    const dorm = this.data.dormList[index]

    if (!dorm) {
      return
    }

    this.setData({
      dormPickerIndex: index,
      'form.dormLocationId': dorm.locationId
    })
  },

  /**
   * 选择学生证照片。
   *
   * 这里不需要单独的学生证上传接口。
   * 选择图片后，直接调用通用文件上传：
   * POST /app-api/v1/files
   * formData.bizType = 1
   */
  chooseStudentCardImage() {
    if (this.data.studentCardUploading) {
      return
    }

    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      sizeType: ['compressed'],
      success: (res) => {
        const file = res.tempFiles && res.tempFiles[0]

        if (!file || !file.tempFilePath) {
          wx.showToast({
            title: '未选择图片',
            icon: 'none'
          })
          return
        }

        if (!this.validateStudentCardFile(file)) {
          return
        }

        this.uploadStudentCardFile(file)
      },
      fail: (error) => {
        console.warn('选择学生证照片取消或失败：', error)
      }
    })
  },

  /**
   * 校验学生证图片。
   */
  validateStudentCardFile(file) {
    const size = Number(file.size || 0)

    if (size <= 0) {
      wx.showToast({
        title: '文件大小异常',
        icon: 'none'
      })
      return false
    }

    if (size > MAX_FILE_SIZE) {
      wx.showToast({
        title: `文件不能超过${formatFileSize(MAX_FILE_SIZE)}`,
        icon: 'none'
      })
      return false
    }

    return true
  },

  /**
   * 上传学生证照片。
   *
   * 后端返回里一般是 fileId。
   * 为了兼容不同字段，这里同时兼容 fileId 和 id。
   */
  async uploadStudentCardFile(file) {
    this.setData({
      studentCardUploading: true,
      studentCardUploadProgress: 0
    })

    try {
      const uploadResult = await fileService.uploadAppFile({
        filePath: file.tempFilePath,
        bizType: FILE_BIZ_TYPE.STUDENT_CARD,
        onProgress: (progress) => {
          this.setData({
            studentCardUploadProgress: progress
          })
        }
      })

      const fileId = uploadResult.fileId || uploadResult.id

      if (!fileId) {
        wx.showToast({
          title: '上传结果缺少文件ID',
          icon: 'none'
        })
        return
      }

      this.setData({
        studentCardPreviewPath: file.tempFilePath,
        studentCardFileName: uploadResult.originalName || '学生证照片',
        studentCardFileSizeText: formatFileSize(uploadResult.fileSize || file.size),
        studentCardFileId: fileId,
        'form.studentCardFileId': fileId
      })

      wx.showToast({
        title: '学生证上传成功',
        icon: 'success'
      })
    } catch (error) {
      console.error('学生证照片上传失败：', error)
    } finally {
      this.setData({
        studentCardUploading: false
      })
    }
  },

  /**
   * 预览本地已选择的学生证照片。
   */
  previewStudentCardImage() {
    if (!this.data.studentCardPreviewPath) {
      return
    }

    wx.previewImage({
      urls: [this.data.studentCardPreviewPath],
      current: this.data.studentCardPreviewPath
    })
  },

  /**
   * 移除已上传的学生证照片。
   *
   * 注意：
   * 这里只是前端移除引用。
   * 后端 file_resource 仍是未绑定或已上传状态。
   * 过期清理后续可以由定时任务处理。
   */
  removeStudentCardImage() {
    this.setData({
      studentCardPreviewPath: '',
      studentCardFileName: '',
      studentCardFileSizeText: '',
      studentCardFileId: null,
      'form.studentCardFileId': null,
      studentCardUploadProgress: 0
    })
  },

  validateForm() {
    const form = this.data.form

    if (!form.realName || !form.realName.trim()) {
      wx.showToast({
        title: '请输入真实姓名',
        icon: 'none'
      })
      return false
    }

    if (form.realName.trim().length > 32) {
      wx.showToast({
        title: '真实姓名过长',
        icon: 'none'
      })
      return false
    }

    if (!form.phone || !/^1[3-9]\d{9}$/.test(form.phone.trim())) {
      wx.showToast({
        title: '请输入正确手机号',
        icon: 'none'
      })
      return false
    }

    if (form.studentNo && form.studentNo.length > 64) {
      wx.showToast({
        title: '学号过长',
        icon: 'none'
      })
      return false
    }

    if (form.college && form.college.length > 128) {
      wx.showToast({
        title: '学院名称过长',
        icon: 'none'
      })
      return false
    }

    if (!form.dormLocationId) {
      wx.showToast({
        title: '请选择宿舍楼',
        icon: 'none'
      })
      return false
    }

    if (!form.studentCardFileId) {
      wx.showToast({
        title: '请上传学生证照片',
        icon: 'none'
      })
      return false
    }

    return true
  },

  handleSubmit() {
    if (this.data.studentCardUploading) {
      wx.showToast({
        title: '学生证正在上传',
        icon: 'none'
      })
      return
    }

    if (!this.validateForm()) {
      return
    }

    wx.showModal({
      title: '提交申请',
      content: '确认提交跑腿员认证申请吗？',
      confirmText: '提交',
      success: async (modalResult) => {
        if (!modalResult.confirm) {
          return
        }

        await this.submitApplication()
      }
    })
  },

  async submitApplication() {
    if (this.data.submitting) {
      return
    }

    const form = this.data.form

    this.setData({
      submitting: true
    })

    try {
      await runnerService.submitRunnerApplication({
        realName: form.realName.trim(),
        phone: form.phone.trim(),
        studentNo: form.studentNo ? form.studentNo.trim() : '',
        college: form.college ? form.college.trim() : '',
        dormLocationId: form.dormLocationId,
        studentCardFileId: form.studentCardFileId
      })

      wx.showModal({
        title: '提交成功',
        content: '跑腿员申请已提交，请等待管理员审核。',
        showCancel: false,
        success: () => {
          wx.redirectTo({
            url: '/pages/runner-status/runner-status'
          })
        }
      })
    } catch (error) {
      console.error('提交跑腿员申请失败：', error)
    } finally {
      this.setData({
        submitting: false
      })
    }
  }
})