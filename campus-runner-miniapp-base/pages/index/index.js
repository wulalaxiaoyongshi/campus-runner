/**
 * 首页。
 *
 * 功能：
 * 1. 加载当前学校校区信息。
 * 2. 加载启用分类列表。
 * 3. 检查是否登录。
 * 4. 登录后加载当前用户信息。
 */

const auth = require('../../utils/auth')
const userService = require('../../services/user')
const campusService = require('../../services/campus')
const categoryService = require('../../services/category')
const storage = require('../../utils/storage')
const riskDevice = require('../../utils/riskDevice')

Page({
  data: {
    userInfo: null,

    campusInfo: null,
    campusLoading: false,

    categoryList: [],
    categoryLoading: false
  },

  onShow() {
    /**
     * 这两个接口都不需要登录。
     */
    this.loadCurrentCampus()
    this.loadCategoryList()

    /**
     * 你当前首页仍然保持必须登录。
     * 如果后续想让未登录用户也能看首页，可以把 requireLogin 去掉。
     */
    if (!auth.requireLogin()) {
      return
    }

    riskDevice.reportRiskDeviceContext('home_show')
    this.loadCurrentUser()
  },

  /**
   * 加载当前学校校区信息。
   */
  async loadCurrentCampus() {
    this.setData({
      campusLoading: true
    })

    try {
      const campusInfo = await campusService.getCurrentCampus()

      this.setData({
        campusInfo
      })
    } catch (error) {
      console.error('首页加载当前学校校区失败：', error)
    } finally {
      this.setData({
        campusLoading: false
      })
    }
  },

  /**
   * 加载启用分类列表。
   */
  async loadCategoryList() {
    this.setData({
      categoryLoading: true
    })

    try {
      const list = await categoryService.getEnabledCategories()

      const categoryList = (list || []).map((item) => {
        return {
          ...item,
          feeText: this.formatFeeRange(item.minFee, item.maxFee)
        }
      })

      this.setData({
        categoryList
      })
    } catch (error) {
      console.error('首页加载分类列表失败：', error)

      wx.showToast({
        title: '分类加载失败',
        icon: 'none'
      })
    } finally {
      this.setData({
        categoryLoading: false
      })
    }
  },

  /**
   * 加载当前登录用户信息。
   */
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
  },

  /**
   * 格式化费用区间。
   */
  formatFeeRange(minFee, maxFee) {
    const min = Number(minFee || 0).toFixed(2)
    const max = Number(maxFee || 0).toFixed(2)
    return `¥${min} - ¥${max}`
  },

  /**
   * 点击分类。
   */
  handleCategoryTap(event) {
    const category = event.currentTarget.dataset.category

    if (!category) {
      return
    }

    wx.navigateTo({
      url: `/pages/order-create/order-create?categoryId=${category.categoryId}`
    })
  },

  /**
   * 跳转公告中心。
   */
  goNotice() {
    wx.navigateTo({
      url: '/pages/notice/notice'
    })
  },
  goLocation() {
    wx.navigateTo({
      url: '/pages/location/location'
    })
  },
  /**
 * 跳转我的地址。
 */
  goAddress() {
   wx.navigateTo({
     url: '/pages/address/address'
   })
  },
  goOrderCreate() {
    wx.navigateTo({
      url: '/pages/order-create/order-create'
    })
  },
  goAiOrderCreate() {
    wx.navigateTo({
      url: '/pages/ai-order/create'
    })
  },
  goAiCustomerService() {
    wx.navigateTo({
      url: '/pages/ai-customer-service/list'
    })
  },
  goOrderList() {
    wx.navigateTo({
      url: '/pages/order-list/order-list'
    })
  },
  goRunnerStatus() {
    wx.navigateTo({
      url: '/pages/runner-status/runner-status'
    })
  },
  goRunnerOrderHall() {
    wx.navigateTo({
      url: '/pages/runner-order-hall/runner-order-hall'
    })
  },
  goRunnerOrders() {
    wx.navigateTo({
      url: '/pages/runner-orders/runner-orders'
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
  }
})
