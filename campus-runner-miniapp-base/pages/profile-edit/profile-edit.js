/**
 * 修改个人信息页面。
 *
 * 对接后端：
 * PATCH /app-api/v1/users/me
 */

const auth = require('../../utils/auth')
const storage = require('../../utils/storage')
const userService = require('../../services/user')
const fileService = require('../../services/file')
const validator = require('../../utils/validator')

Page({
  data: {
    loading: false,
    avatarUploading: false,

    form: {
      nickname: '',
      avatarUrl: '',
      phone: '',
      realName: '',
      studentNo: '',
      college: '',
      gender: 0
    },

    genderOptions: [
      { label: '未知', value: 0 },
      { label: '男', value: 1 },
      { label: '女', value: 2 }
    ],

    genderIndex: 0
  },

  onLoad() {
    if (!auth.requireLogin()) {
      return
    }

    this.initForm()
  },

  initForm() {
    const userInfo = storage.getUserInfo()

    if (!userInfo) {
      this.loadCurrentUser()
      return
    }

    this.fillForm(userInfo)
  },

  async loadCurrentUser() {
    try {
      const userInfo = await userService.getCurrentUser()
      storage.setUserInfo(userInfo)
      this.fillForm(userInfo)
    } catch (error) {
      console.error('加载用户信息失败：', error)
    }
  },

  fillForm(userInfo) {
    const gender = userInfo.gender === undefined || userInfo.gender === null ? 0 : userInfo.gender
    const genderIndex = this.getGenderIndex(gender)

    this.setData({
      form: {
        nickname: userInfo.nickname || '',
        avatarUrl: userInfo.avatarUrl || '',
        phone: userInfo.phone || '',
        realName: userInfo.realName || '',
        studentNo: userInfo.studentNo || '',
        college: userInfo.college || '',
        gender
      },
      genderIndex
    })
  },

  getGenderIndex(gender) {
    const index = this.data.genderOptions.findIndex((item) => item.value === gender)
    return index >= 0 ? index : 0
  },

  onInputNickname(event) {
    this.setData({
      'form.nickname': event.detail.value
    })
  },

  onInputPhone(event) {
    this.setData({
      'form.phone': event.detail.value
    })
  },

  onInputRealName(event) {
    this.setData({
      'form.realName': event.detail.value
    })
  },

  onInputStudentNo(event) {
    this.setData({
      'form.studentNo': event.detail.value
    })
  },

  onInputCollege(event) {
    this.setData({
      'form.college': event.detail.value
    })
  },

  onGenderChange(event) {
    const genderIndex = Number(event.detail.value)
    const selected = this.data.genderOptions[genderIndex]

    this.setData({
      genderIndex,
      'form.gender': selected.value
    })
  },

  /**
   * 选择头像。
   *
   * 用户点击头像后，从相册或相机选择图片，然后自动上传。
   */
  chooseAvatar() {
    if (this.data.avatarUploading) {
      return
    }

    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      sizeType: ['compressed'],
      success: async (res) => {
        const tempFile = res.tempFiles && res.tempFiles[0]

        if (!tempFile || !tempFile.tempFilePath) {
          wx.showToast({
            title: '未选择图片',
            icon: 'none'
          })
          return
        }

        await this.uploadAvatar(tempFile.tempFilePath)
      }
    })
  },

  /**
   * 上传头像。
   */
  async uploadAvatar(filePath) {
    this.setData({
      avatarUploading: true
    })

    wx.showLoading({
      title: '头像上传中'
    })

    try {
      const result = await fileService.uploadAvatar(filePath)

      this.setData({
        'form.avatarUrl': result.avatarUrl
      })

      wx.showToast({
        title: '头像上传成功',
        icon: 'success'
      })
    } catch (error) {
      console.error('头像上传失败：', error)

      wx.showToast({
        title: error.message || '头像上传失败',
        icon: 'none'
      })
    } finally {
      wx.hideLoading()

      this.setData({
        avatarUploading: false
      })
    }
  },

  validateForm(form) {
    if (form.phone && !validator.isMobile(form.phone)) {
      wx.showToast({
        title: '手机号格式不正确',
        icon: 'none'
      })
      return false
    }

    if (!validator.isValidGender(form.gender)) {
      wx.showToast({
        title: '性别参数不合法',
        icon: 'none'
      })
      return false
    }

    return true
  },

  buildSubmitData() {
    const form = this.data.form

    return {
      nickname: validator.trim(form.nickname),
      avatarUrl: validator.trim(form.avatarUrl),
      phone: validator.trim(form.phone),
      realName: validator.trim(form.realName),
      studentNo: validator.trim(form.studentNo),
      college: validator.trim(form.college),
      gender: form.gender
    }
  },

  async handleSubmit() {
    if (this.data.loading || this.data.avatarUploading) {
      return
    }

    const submitData = this.buildSubmitData()

    if (!this.validateForm(submitData)) {
      return
    }

    this.setData({
      loading: true
    })

    try {
      const updatedUser = await userService.updateCurrentUser(submitData)

      storage.setUserInfo(updatedUser)

      wx.showToast({
        title: '保存成功',
        icon: 'success'
      })

      setTimeout(() => {
        wx.navigateBack()
      }, 500)
    } catch (error) {
      console.error('修改用户信息失败：', error)
    } finally {
      this.setData({
        loading: false
      })
    }
  }
})