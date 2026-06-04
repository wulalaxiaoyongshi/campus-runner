/**
 * 我的页面。
 *
 * 功能：
 * 1. 查询当前用户信息。
 * 2. 跳转修改资料页面。
 * 3. 跑腿员申请入口。
 * 4. 跑腿员状态入口。
 * 5. 退出登录。
 */

const auth = require('../../utils/auth')
const storage = require('../../utils/storage')
const userService = require('../../services/user')
const authService = require('../../services/auth')
const { getRunnerStatusText, canApplyRunner } = require('../../constants/runner')

Page({
  data: {
    loading: false,
    userInfo: null,
    runnerStatusText: '',
    runnerActionText: ''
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
        userInfo,
        runnerStatusText: getRunnerStatusText(userInfo.runnerStatus),
        runnerActionText: this.buildRunnerActionText(userInfo.runnerStatus)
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

  buildRunnerActionText(runnerStatus) {
    if (runnerStatus === 0) return '申请成为跑腿员'
    if (runnerStatus === 1) return '查看申请状态'
    if (runnerStatus === 2) return '跑腿员已认证'
    if (runnerStatus === 3) return '重新申请跑腿员'
    if (runnerStatus === 4) return '跑腿员已冻结'
    return '查看跑腿员状态'
  },

  goEditProfile() {
    wx.navigateTo({
      url: '/pages/profile-edit/profile-edit'
    })
  },

  goRunnerAction() {
    const userInfo = this.data.userInfo

    if (!userInfo) {
      return
    }

    if (canApplyRunner(userInfo.runnerStatus)) {
      wx.navigateTo({
        url: '/pages/runner-apply/runner-apply'
      })
      return
    }

    wx.navigateTo({
      url: '/pages/runner-status/runner-status'
    })
  },

  goRunnerStatus() {
    wx.navigateTo({
      url: '/pages/runner-status/runner-status'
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