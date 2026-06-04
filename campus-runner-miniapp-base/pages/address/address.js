/**
 * 我的地址页面。
 *
 * 功能：
 * 1. 查询我的地址列表。
 * 2. 新增地址。
 * 3. 编辑地址。
 * 4. 删除地址。
 * 5. 设置默认地址。
 */

const auth = require('../../utils/auth')
const addressService = require('../../services/address')

const EDIT_ADDRESS_CACHE_KEY = 'CAMPUS_RUNNER_EDIT_ADDRESS'

Page({
  data: {
    loading: false,
    loaded: false,
    addressList: []
  },

  onShow() {
    if (!auth.requireLogin()) {
      return
    }

    this.loadAddressList()
  },

  onPullDownRefresh() {
    this.loadAddressList().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  /**
   * 加载地址列表。
   */
  async loadAddressList() {
    this.setData({
      loading: true
    })

    try {
      const list = await addressService.getAddressList()
      const addressList = Array.isArray(list) ? list : []

      this.setData({
        loaded: true,
        addressList
      })
    } catch (error) {
      console.error('加载地址列表失败：', error)

      wx.showToast({
        title: '地址加载失败',
        icon: 'none'
      })

      this.setData({
        loaded: true,
        addressList: []
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  /**
   * 新增地址。
   */
  handleAdd() {
    wx.removeStorageSync(EDIT_ADDRESS_CACHE_KEY)

    wx.navigateTo({
      url: '/pages/address-edit/address-edit?mode=create'
    })
  },

  /**
   * 编辑地址。
   */
  handleEdit(event) {
    const address = event.currentTarget.dataset.address

    if (!address || !address.addressId) {
      wx.showToast({
        title: '地址数据异常',
        icon: 'none'
      })
      return
    }

    wx.setStorageSync(EDIT_ADDRESS_CACHE_KEY, address)

    wx.navigateTo({
      url: `/pages/address-edit/address-edit?mode=edit&addressId=${address.addressId}`
    })
  },

  /**
   * 设置默认地址。
   */
  async handleSetDefault(event) {
    const addressId = event.currentTarget.dataset.id

    if (!addressId) {
      return
    }

    try {
      await addressService.setDefaultAddress(addressId)

      wx.showToast({
        title: '已设为默认',
        icon: 'success'
      })

      this.loadAddressList()
    } catch (error) {
      console.error('设置默认地址失败：', error)
    }
  },

  /**
   * 删除地址。
   */
  handleDelete(event) {
    const addressId = event.currentTarget.dataset.id

    if (!addressId) {
      return
    }

    wx.showModal({
      title: '确认删除',
      content: '删除后不可恢复，是否继续？',
      confirmText: '删除',
      confirmColor: '#ee0a24',
      success: async (res) => {
        if (!res.confirm) {
          return
        }

        try {
          await addressService.deleteAddress(addressId)

          wx.showToast({
            title: '删除成功',
            icon: 'success'
          })

          this.loadAddressList()
        } catch (error) {
          console.error('删除地址失败：', error)
        }
      }
    })
  },

  /**
   * 重新加载。
   */
  handleRetry() {
    this.loadAddressList()
  }
})