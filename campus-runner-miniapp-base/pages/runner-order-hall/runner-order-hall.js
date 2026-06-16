const auth = require('../../utils/auth')
const runnerOrderService = require('../../services/runner-order')
const categoryService = require('../../services/category')
const locationService = require('../../services/location')
const { createRequestId } = require('../../utils/request-id')
const {
  canRunnerAccept,
  getOrderStatusClass,
  getOrderStatusText
} = require('../../constants/order')

Page({
  data: {
    loading: false,
    loaded: false,
    loadError: false,
    refreshing: false,
    loadingMore: false,
    noMore: false,
    pageNo: 1,
    pageSize: 10,
    total: 0,
    records: [],
    requestSeq: 0,

    categoryList: [],
    categoryRange: ['全部分类'],
    categoryIndex: 0,
    locationList: [],
    locationRange: ['全部地点'],
    pickupLocationIndex: 0,
    deliveryLocationIndex: 0,
    filters: {
      categoryId: '',
      pickupLocationId: '',
      deliveryLocationId: '',
      beginTime: '',
      endTime: ''
    },

    acceptingOrderId: null,
    acceptRequestId: '',
    acceptRequestOrderId: null
  },

  onLoad() {
    if (!auth.requireLogin()) return

    this.loadFilterOptions()
    this.refreshList()
  },

  onShow() {
    if (this.data.loaded) {
      this.refreshList()
    }
  },

  onPullDownRefresh() {
    this.refreshList().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  onReachBottom() {
    this.loadMore()
  },

  async loadFilterOptions() {
    try {
      const results = await Promise.all([
        categoryService.getEnabledCategories().catch(() => []),
        locationService.getLocationList().catch(() => [])
      ])
      const categoryList = Array.isArray(results[0]) ? results[0] : []
      const locationList = Array.isArray(results[1]) ? results[1] : []

      this.setData({
        categoryList,
        categoryRange: ['全部分类'].concat(categoryList.map((item) => item.categoryName || '-')),
        locationList,
        locationRange: ['全部地点'].concat(locationList.map((item) => item.locationName || '-'))
      })
    } catch (error) {
      console.error('加载筛选项失败：', error)
    }
  },

  async refreshList() {
    if (this.data.loading) return

    this.setData({
      refreshing: true,
      pageNo: 1,
      total: 0,
      noMore: false,
      records: [],
      loadError: false
    })

    await this.loadList(true)
  },

  async loadMore() {
    if (this.data.loading || this.data.loadingMore || this.data.noMore) return

    this.setData({
      loadingMore: true,
      pageNo: this.data.pageNo + 1
    })

    await this.loadList(false)
  },

  async loadList(reset) {
    const seq = this.data.requestSeq + 1
    this.setData({
      requestSeq: seq,
      loading: reset,
      loadError: false
    })

    try {
      const params = {
        pageNo: this.data.pageNo,
        pageSize: this.data.pageSize
      }
      Object.keys(this.data.filters).forEach((key) => {
        if (this.data.filters[key] !== '') {
          params[key] = this.data.filters[key]
        }
      })

      const pageResult = await runnerOrderService.getOrderHallPage(params)

      if (seq !== this.data.requestSeq) return

      const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
      const total = Number((pageResult && pageResult.total) || 0)
      const formattedRecords = records.map((item) => this.formatOrderItem(item))
      const baseList = reset ? [] : this.data.records
      const idMap = {}
      baseList.forEach((item) => {
        idMap[item.orderId] = true
      })
      const appendList = formattedRecords.filter((item) => {
        if (idMap[item.orderId]) return false
        idMap[item.orderId] = true
        return true
      })
      const nextRecords = baseList.concat(appendList)

      this.setData({
        loaded: true,
        loadError: false,
        total,
        records: nextRecords,
        noMore: nextRecords.length >= total
      })
    } catch (error) {
      console.error('加载接单大厅失败：', error)
      if (seq !== this.data.requestSeq) return

      this.setData({
        loaded: true,
        loadError: true,
        noMore: true
      })
    } finally {
      if (seq === this.data.requestSeq) {
        this.setData({
          loading: false,
          refreshing: false,
          loadingMore: false
        })
      }
    }
  },

  formatOrderItem(item) {
    return {
      ...item,
      orderStatusTextDisplay: getOrderStatusText(item),
      statusClass: getOrderStatusClass(item),
      runnerIncomeAmountText: this.formatMoney(item.runnerIncomeAmount),
      orderAmountText: this.formatMoney(item.orderAmount),
      expectDeliveryTimeText: this.formatDateTime(item.expectDeliveryTime),
      createTimeText: this.formatDateTime(item.createTime),
      canAccept: canRunnerAccept(item)
    }
  },

  formatMoney(value) {
    if (value === undefined || value === null || value === '') return '¥0.00'
    const numberValue = Number(value)
    return Number.isFinite(numberValue) ? `¥${numberValue.toFixed(2)}` : '¥0.00'
  },

  formatDateTime(value) {
    if (!value) return '-'
    return String(value).replace(/-/g, '/').slice(0, 16)
  },

  onCategoryChange(event) {
    const index = Number(event.detail.value)
    const category = index > 0 ? this.data.categoryList[index - 1] : null
    this.setData({
      categoryIndex: index,
      'filters.categoryId': category ? category.categoryId : ''
    })
    this.refreshList()
  },

  onPickupLocationChange(event) {
    const index = Number(event.detail.value)
    const location = index > 0 ? this.data.locationList[index - 1] : null
    this.setData({
      pickupLocationIndex: index,
      'filters.pickupLocationId': location ? location.locationId : ''
    })
    this.refreshList()
  },

  onDeliveryLocationChange(event) {
    const index = Number(event.detail.value)
    const location = index > 0 ? this.data.locationList[index - 1] : null
    this.setData({
      deliveryLocationIndex: index,
      'filters.deliveryLocationId': location ? location.locationId : ''
    })
    this.refreshList()
  },

  clearFilters() {
    this.setData({
      categoryIndex: 0,
      pickupLocationIndex: 0,
      deliveryLocationIndex: 0,
      filters: {
        categoryId: '',
        pickupLocationId: '',
        deliveryLocationId: '',
        beginTime: '',
        endTime: ''
      }
    })
    this.refreshList()
  },

  onBeginDateChange(event) {
    this.setData({
      'filters.beginTime': `${event.detail.value} 00:00:00`
    })
    this.refreshList()
  },

  onEndDateChange(event) {
    this.setData({
      'filters.endTime': `${event.detail.value} 23:59:59`
    })
    this.refreshList()
  },

  ensureAcceptRequestId(orderId) {
    if (
      !this.data.acceptRequestId ||
      String(this.data.acceptRequestOrderId) !== String(orderId)
    ) {
      const requestId = createRequestId()
      this.setData({
        acceptRequestId: requestId,
        acceptRequestOrderId: orderId
      })
      return requestId
    }

    return this.data.acceptRequestId
  },

  clearAcceptRequestId() {
    this.setData({
      acceptRequestId: '',
      acceptRequestOrderId: null
    })
  },

  handleAccept(event) {
    const orderId = event.currentTarget.dataset.id
    const order = this.data.records.find((item) => String(item.orderId) === String(orderId))

    if (!order || !order.canAccept || this.data.acceptingOrderId) return

    this.ensureAcceptRequestId(orderId)

    wx.showModal({
      title: '确认接单',
      content: '接单后将展示联系人和详细地址，请确认可以按时完成配送。',
      confirmText: '确认接单',
      success: async (result) => {
        if (!result.confirm) {
          this.clearAcceptRequestId()
          return
        }

        await this.submitAccept(orderId)
      }
    })
  },

  async submitAccept(orderId) {
    if (this.data.acceptingOrderId) return

    const requestId = this.ensureAcceptRequestId(orderId)
    this.setData({
      acceptingOrderId: orderId
    })

    try {
      await runnerOrderService.acceptOrder(orderId, {
        requestId
      })

      this.setData({
        records: this.data.records.filter((item) => String(item.orderId) !== String(orderId)),
        total: Math.max(this.data.total - 1, 0)
      })
      this.clearAcceptRequestId()

      wx.showModal({
        title: '接单成功',
        content: '是否前往我的接单查看详情？',
        confirmText: '去查看',
        cancelText: '留在大厅',
        success: (result) => {
          if (result.confirm) {
            wx.navigateTo({
              url: '/pages/runner-orders/runner-orders'
            })
          }
        }
      })
    } catch (error) {
      console.error('接单失败：', error)
      this.refreshList()
    } finally {
      this.setData({
        acceptingOrderId: null
      })
    }
  },

  goRunnerOrders() {
    wx.navigateTo({
      url: '/pages/runner-orders/runner-orders'
    })
  },

  handleRetry() {
    this.refreshList()
  }
})
