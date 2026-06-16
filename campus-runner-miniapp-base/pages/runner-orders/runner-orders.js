const auth = require('../../utils/auth')
const runnerOrderService = require('../../services/runner-order')
const categoryService = require('../../services/category')
const { createRequestId } = require('../../utils/request-id')
const {
  RUNNER_ORDER_TABS,
  canRunnerPickup,
  canRunnerStartDelivery,
  canRunnerDelivered,
  canRunnerRequestCancel,
  getOrderStatusClass,
  getOrderStatusText
} = require('../../constants/order')

const DETAIL_CACHE_KEY = 'runner_order_detail_cache'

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

    statusTabs: RUNNER_ORDER_TABS,
    orderStatus: '',
    categoryList: [],
    categoryRange: ['全部分类'],
    categoryIndex: 0,
    categoryId: '',
    beginTime: '',
    endTime: '',

    startDeliveryOrderId: null,
    startDeliveryRequestId: '',
    startDeliveryRequestOrderId: null
  },

  onLoad() {
    if (!auth.requireLogin()) return

    this.loadCategories()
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

  async loadCategories() {
    try {
      const list = await categoryService.getEnabledCategories()
      const categoryList = Array.isArray(list) ? list : []
      this.setData({
        categoryList,
        categoryRange: ['全部分类'].concat(categoryList.map((item) => item.categoryName || '-'))
      })
    } catch (error) {
      console.error('加载分类筛选失败：', error)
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

      if (this.data.orderStatus !== '') {
        params.orderStatus = this.data.orderStatus
      }
      if (this.data.categoryId !== '') {
        params.categoryId = this.data.categoryId
      }
      if (this.data.beginTime !== '') {
        params.beginTime = this.data.beginTime
      }
      if (this.data.endTime !== '') {
        params.endTime = this.data.endTime
      }

      const pageResult = await runnerOrderService.getMyRunnerOrderPage(params)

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
      console.error('加载我的接单失败：', error)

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
    const action = this.getPrimaryAction(item)

    return {
      ...item,
      orderStatusTextDisplay: getOrderStatusText(item),
      statusClass: getOrderStatusClass(item),
      runnerIncomeAmountText: this.formatMoney(item.runnerIncomeAmount),
      orderAmountText: this.formatMoney(item.orderAmount),
      expectDeliveryTimeText: this.formatDateTime(item.expectDeliveryTime),
      createTimeText: this.formatDateTime(item.createTime),
      acceptTimeText: this.formatDateTime(item.acceptTime),
      pickupTimeText: this.formatDateTime(item.pickupTime),
      deliveryStartTimeText: this.formatDateTime(item.deliveryStartTime),
      deliveredTimeText: this.formatDateTime(item.deliveredTime),
      primaryActionType: action.type,
      primaryActionText: action.text,
      primaryActionDisabled: action.disabled,
      canRequestCancel: canRunnerRequestCancel(item)
    }
  },

  getPrimaryAction(order) {
    if (canRunnerPickup(order)) {
      return { type: 'detail', text: '上传取件凭证', disabled: false }
    }
    if (canRunnerStartDelivery(order)) {
      return { type: 'startDelivery', text: '开始配送', disabled: false }
    }
    if (canRunnerDelivered(order)) {
      return { type: 'detail', text: '上传送达凭证', disabled: false }
    }
    if (order && order.orderStatus === 5) {
      return { type: '', text: '等待用户确认', disabled: true }
    }
    if (order && order.orderStatus === 9) {
      return { type: '', text: '平台处理中', disabled: true }
    }
    return { type: 'detail', text: '查看详情', disabled: false }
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

  handleStatusChange(event) {
    const value = event.currentTarget.dataset.value
    if (value === this.data.orderStatus) return

    this.setData({
      orderStatus: value
    })
    this.refreshList()
  },

  onCategoryChange(event) {
    const index = Number(event.detail.value)
    const category = index > 0 ? this.data.categoryList[index - 1] : null
    this.setData({
      categoryIndex: index,
      categoryId: category ? category.categoryId : ''
    })
    this.refreshList()
  },

  clearCategory() {
    this.setData({
      categoryIndex: 0,
      categoryId: '',
      beginTime: '',
      endTime: ''
    })
    this.refreshList()
  },

  onBeginDateChange(event) {
    this.setData({
      beginTime: `${event.detail.value} 00:00:00`
    })
    this.refreshList()
  },

  onEndDateChange(event) {
    this.setData({
      endTime: `${event.detail.value} 23:59:59`
    })
    this.refreshList()
  },

  handleCardTap(event) {
    const orderId = event.currentTarget.dataset.id
    this.goDetail(orderId)
  },

  handlePrimaryAction(event) {
    const orderId = event.currentTarget.dataset.id
    const action = event.currentTarget.dataset.action

    if (action === 'startDelivery') {
      this.handleStartDelivery(orderId)
      return
    }

    this.goDetail(orderId)
  },

  noop() {},

  goDetail(orderId) {
    const order = this.data.records.find((item) => String(item.orderId) === String(orderId))

    if (order) {
      wx.setStorageSync(DETAIL_CACHE_KEY, order)
    }

    wx.navigateTo({
      url: `/pages/order-detail/order-detail?orderId=${orderId}&role=runner`
    })
  },

  ensureStartDeliveryRequestId(orderId) {
    if (
      !this.data.startDeliveryRequestId ||
      String(this.data.startDeliveryRequestOrderId) !== String(orderId)
    ) {
      const requestId = createRequestId()
      this.setData({
        startDeliveryRequestId: requestId,
        startDeliveryRequestOrderId: orderId
      })
      return requestId
    }

    return this.data.startDeliveryRequestId
  },

  clearStartDeliveryRequestId() {
    this.setData({
      startDeliveryRequestId: '',
      startDeliveryRequestOrderId: null
    })
  },

  handleStartDelivery(orderId) {
    const order = this.data.records.find((item) => String(item.orderId) === String(orderId))
    if (!canRunnerStartDelivery(order) || this.data.startDeliveryOrderId) return

    this.ensureStartDeliveryRequestId(orderId)

    wx.showModal({
      title: '开始配送',
      content: '确认已取到物品并开始配送吗？',
      confirmText: '开始配送',
      success: async (result) => {
        if (!result.confirm) {
          this.clearStartDeliveryRequestId()
          return
        }
        await this.submitStartDelivery(orderId)
      }
    })
  },

  async submitStartDelivery(orderId) {
    if (this.data.startDeliveryOrderId) return

    const requestId = this.ensureStartDeliveryRequestId(orderId)
    this.setData({
      startDeliveryOrderId: orderId
    })

    try {
      const actionResult = await runnerOrderService.startDelivery(orderId, {
        requestId
      })

      this.patchOrder(actionResult)
      this.clearStartDeliveryRequestId()

      wx.showToast({
        title: '已开始配送',
        icon: 'success'
      })
    } catch (error) {
      console.error('开始配送失败：', error)
      this.refreshList()
    } finally {
      this.setData({
        startDeliveryOrderId: null
      })
    }
  },

  patchOrder(actionResult) {
    if (!actionResult || !actionResult.orderId) return

    const records = this.data.records.map((item) => {
      if (String(item.orderId) !== String(actionResult.orderId)) {
        return item
      }

      return this.formatOrderItem({
        ...item,
        orderStatus: actionResult.orderStatus,
        orderStatusText: actionResult.orderStatusText,
        payStatus: actionResult.payStatus,
        payStatusText: actionResult.payStatusText,
        fundStatus: actionResult.fundStatus,
        fundStatusText: actionResult.fundStatusText,
        deliveryStartTime: actionResult.actionTime || item.deliveryStartTime
      })
    })

    this.setData({
      records
    })
  },

  goHall() {
    wx.navigateTo({
      url: '/pages/runner-order-hall/runner-order-hall'
    })
  },

  handleRetry() {
    this.refreshList()
  }
})
