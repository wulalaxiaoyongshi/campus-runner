/**
 * 我的页面。
 *
 * 功能：
 * 1. 查询当前用户信息。
 * 2. 展示用户头像。
 * 3. 跳转修改资料页面。
 * 4. 跑腿员申请入口。
 * 5. 跑腿员状态入口。
 * 6. 退出登录。
 */

const auth = require('../../utils/auth')
const storage = require('../../utils/storage')
const userService = require('../../services/user')
const authService = require('../../services/auth')
const { BASE_URL } = require('../../constants/api')
const { getRunnerStatusText, canApplyRunner } = require('../../constants/runner')

Page({
  data: {
    loading: false,
    userInfo: null,
    runnerStatusText: '',
    runnerStatusClass: '',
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

      const normalizedUserInfo = {
        ...userInfo,
        avatarUrl: this.normalizeAvatarUrl(userInfo.avatarUrl)
      }

      this.setData({
        userInfo: normalizedUserInfo,
        runnerStatusText: getRunnerStatusText(userInfo.runnerStatus),
        runnerStatusClass: this.getRunnerStatusClass(userInfo.runnerStatus),
        runnerActionText: this.buildRunnerActionText(userInfo.runnerStatus)
      })

      storage.setUserInfo(normalizedUserInfo)
    } catch (error) {
      console.error('加载当前用户失败：', error)
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  /**
   * 标准化头像地址。
   *
   * 后端可能返回：
   * 1. https://xxx.com/uploads/a.jpg
   * 2. http://localhost:8080/uploads/a.jpg
   * 3. /uploads/a.jpg
   * 4. uploads/a.jpg
   *
   * 小程序 image 需要完整可访问地址。
   */
  normalizeAvatarUrl(avatarUrl) {
    if (!avatarUrl) {
      return ''
    }

    if (avatarUrl.indexOf('http://') === 0 || avatarUrl.indexOf('https://') === 0) {
      return avatarUrl
    }

    const apiOrigin = BASE_URL.replace(/\/app-api\/v1\/?$/, '')

    if (avatarUrl.indexOf('/') === 0) {
      return apiOrigin + avatarUrl
    }

    return apiOrigin + '/' + avatarUrl
  },

  buildRunnerActionText(runnerStatus) {
    if (runnerStatus === 0) return '申请成为跑腿员'
    if (runnerStatus === 1) return '查看申请状态'
    if (runnerStatus === 2) return '跑腿员已认证'
    if (runnerStatus === 3) return '重新申请跑腿员'
    if (runnerStatus === 4) return '跑腿员已冻结'
    return '查看跑腿员状态'
  },

  getRunnerStatusClass(runnerStatus) {
    if (runnerStatus === 2) return 'status-success'
    if (runnerStatus === 1) return 'status-warning'
    if (runnerStatus === 3 || runnerStatus === 4) return 'status-danger'
    return 'status-muted'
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
  goWallet() {
    wx.navigateTo({
      url: '/pages/wallet/wallet'
    })
  },
  goMessages() {
    wx.navigateTo({
      url: '/pages/message-center/message-center'
    })
  },
  goConversations() {
    wx.navigateTo({
      url: '/pages/conversation/list'
    })
  },
  goAiCustomerService() {
    wx.navigateTo({
      url: '/pages/ai-customer-service/list'
    })
  },
  goAiOrderCreate() {
    wx.navigateTo({
      url: '/pages/ai-order/create'
    })
  },
  goCredit() {
    wx.navigateTo({
      url: '/pages/credit/index'
    })
  },
  goMyReviews() {
    wx.navigateTo({
      url: '/pages/review/my'
    })
  },
  goAfterSales() {
    wx.navigateTo({
      url: '/pages/after-sales/index'
    })
  },
  goRiskAppeals() {
    wx.navigateTo({
      url: '/pages/risk/myAppeals/index'
    })
  },
  goOcr() {
    wx.navigateTo({
      url: '/pages/ocr/index/index'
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
