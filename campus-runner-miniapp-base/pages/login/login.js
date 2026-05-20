/**
 * 登录页。
 *
 * 功能：
 * 1. 调用 wx.login 获取微信临时 code。
 * 2. 调用后端 /auth/wx-login。
 * 3. 保存后端返回的 app token。
 * 4. 登录成功后跳转首页。
 */

const authService = require('../../services/auth')
const storage = require('../../utils/storage')

Page({
  data: {
    loading: false
  },

  onLoad() {
    const token = storage.getToken()

    if (token) {
      wx.switchTab({
        url: '/pages/index/index'
      })
    }
  },

  handleLogin() {
    if (this.data.loading) {
      return
    }

    this.setData({
      loading: true
    })

    wx.login({
      success: async (loginResult) => {
        try {
          if (!loginResult.code) {
            wx.showToast({
              title: '获取微信登录凭证失败',
              icon: 'none'
            })
            return
          }

          const loginData = await authService.wxLogin({
            code: loginResult.code,
            nickname: '微信用户',
            avatarUrl: ''
          })

          storage.setToken(loginData.token)
          storage.setUserInfo(loginData)

          wx.showToast({
            title: '登录成功',
            icon: 'success'
          })

          wx.switchTab({
            url: '/pages/index/index'
          })
        } catch (error) {
          console.error('微信登录失败：', error)
        } finally {
          this.setData({
            loading: false
          })
        }
      },

      fail: (error) => {
        console.error('wx.login 调用失败：', error)

        this.setData({
          loading: false
        })

        wx.showToast({
          title: '微信登录失败',
          icon: 'none'
        })
      }
    })
  }
})