/**
 * 我的页面。
 *
 * 功能：
 * 1. 查询当前用户信息。
 * 2. 跳转修改资料页面。
 * 3. 退出登录。
 */

const auth = require('../../utils/auth')
const storage = require('../../utils/storage')
const userService = require('../../services/user')
const authService = require('../../services/auth')

Page({
  data: {
    loading: false,
    userInfo: null
  },

  onShow() {
    if (!auth.requireLogin()) {
      return
    }

    this.loadCurrentUser()
  },

  async loadCurrentUser() {
    this.setData({
      loading: true
    })

    try {
      const userInfo = await userService.getCurrentUser()

      this.setData({
        userInfo
      })

      storage.setUserInfo(userInfo)
    } catch (error) {
      console.error('加载当前用户失败：', error)
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  goEditProfile() {
    wx.navigateTo({
      url: '/pages/profile-edit/profile-edit'
    })
  },

  async handleLogout() {
    wx.showModal({
      title: '提示',
      content: '确定要退出登录吗？',
      confirmText: '退出',
      confirmColor: '#ee0a24',
      success: async (modalResult) => {
        if (!modalResult.confirm) {
          return
        }

        try {
          await authService.logout()
        } catch (error) {
          console.warn('后端退出失败，本地仍清理登录态：', error)
        } finally {
          storage.clearLoginStorage()

          wx.reLaunch({
            url: '/pages/login/login'
          })
        }
      }
    })
  }
})