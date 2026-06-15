/**
 * 我的订单列表页面。
 */

const auth = require('../../utils/auth')
const orderService = require('../../services/order')
const {
  ORDER_STATUS_TABS,
  getOrderStatusText,
  getPayStatusText
} = require('../../constants/order')

Page({
  data: {
    loading: false,
    loaded: false,
    loadError: false,
    pageNo: 1,
    pageSize: 10,
    total: 0,
    hasMore: true,
    orderStatus: '',
    statusTabs: ORDER_STATUS_TABS,
    orderList: []
  },

  onShow() {
    if (!auth.requireLogin()) {
      return
    }

    this.refreshOrderList()
  },

  onPullDownRefresh() {
    this.refreshOrderList().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  onReachBottom() {
    this.loadMoreOrders()
  },

  async refreshOrderList() {
    if (this.data.loading) {
      return
    }

    this.setData({
      pageNo: 1,
      total: 0,
      hasMore: true,
      orderList: [],
      loadError: false
    })

    await this.loadOrderList(true)
  },

  async loadMoreOrders() {
    if (this.data.loading || !this.data.hasMore) {
      return
    }

    this.setData({
      pageNo: this.data.pageNo + 1
    })

    await this.loadOrderList(false)
  },

  async loadOrderList(reset) {
    this.setData({
      loading: true
    })

    try {
      const params = {
        pageNo: this.data.pageNo,
        pageSize: this.data.pageSize
      }

      if (this.data.orderStatus !== '') {
        params.orderStatus = this.data.orderStatus
      }

      const pageResult = await orderService.getMyOrderPage(params)
      const records = Array.isArray(pageResult && pageResult.records)
        ? pageResult.records
        : []
      const total = Number((pageResult && pageResult.total) || 0)
      const formattedRecords = records.map((item) => this.formatOrderItem(item))

      const existingIds = {}
      const baseList = reset ? [] : this.data.orderList
      baseList.forEach((item) => {
        existingIds[item.orderId] = true
      })

      const appendList = formattedRecords.filter((item) => {
        if (existingIds[item.orderId]) {
          return false
        }
        existingIds[item.orderId] = true
        return true
      })

      const nextList = reset ? formattedRecords : baseList.concat(appendList)

      this.setData({
        loaded: true,
        loadError: false,
        total,
        orderList: nextList,
        hasMore: nextList.length < total
      })
    } catch (error) {
      console.error('加载订单列表失败：', error)

      wx.showToast({
        title: '订单加载失败',
        icon: 'none'
      })

      this.setData({
        loaded: true,
        loadError: true,
        hasMore: false
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  handleStatusChange(event) {
    const value = event.currentTarget.dataset.value

    if (this.data.loading || value === this.data.orderStatus) {
      return
    }

    this.setData({
      orderStatus: value
    })

    this.refreshOrderList()
  },

  formatOrderItem(item) {
    return {
      ...item,
      orderStatusTextDisplay: getOrderStatusText(item),
      payStatusTextDisplay: getPayStatusText(item),
      amountText: this.formatMoney(item.orderAmount),
      createTimeText: this.formatDateTime(item.createTime),
      expectDeliveryTimeText: this.formatDateTime(item.expectDeliveryTime),
      mainAddress: item.deliveryAddressDetail || item.deliveryLocationName || '-'
    }
  },

  formatMoney(value) {
    const numberValue = Number(value || 0)
    return `¥${numberValue.toFixed(2)}`
  },

  formatDateTime(value) {
    if (!value) {
      return ''
    }

    return String(value).replace(/-/g, '/').slice(0, 16)
  },

  goOrderDetail(event) {
    const orderId = event.currentTarget.dataset.id

    if (!orderId) {
      wx.showToast({
        title: '订单ID为空',
        icon: 'none'
      })
      return
    }

    wx.navigateTo({
      url: `/pages/order-detail/order-detail?orderId=${orderId}`
    })
  },

  goCreateOrder() {
    wx.navigateTo({
      url: '/pages/order-create/order-create'
    })
  },

  handleRetry() {
    this.refreshOrderList()
  }
})
