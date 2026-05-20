/**
 * 首页。
 *
 * 功能：
 * 1. 检查是否登录。
 * 2. 登录后加载当前用户信息。
 */

const auth = require('../../utils/auth')
const userService = require('../../services/user')
const storage = require('../../utils/storage')

Page({
  data: {
    userInfo: null
  },

  onShow() {
    if (!auth.requireLogin()) {
      return
    }

    this.loadCurrentUser()
  },

  async loadCurrentUser() {
    try {
      const userInfo = await userService.getCurrentUser()

      this.setData({
        userInfo
      })

      storage.setUserInfo(userInfo)
    } catch (error) {
      console.error('首页加载当前用户失败：', error)
    }
  }
})