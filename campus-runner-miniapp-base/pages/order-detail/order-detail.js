/**
 * 订单详情页面。
 */

const auth = require('../../utils/auth')
const orderService = require('../../services/order')
const { createRequestId } = require('../../utils/request-id')
const {
  CANCEL_REASON_OPTIONS,
  canCancel,
  canConfirm,
  canMockPay,
  getFundStatusText,
  getOrderStatusText,
  getPayStatusText
} = require('../../constants/order')

Page({
  data: {
    orderId: null,
    loading: false,
    loaded: false,
    order: null,
    statusLogs: [],

    paying: false,
    canceling: false,
    confirming: false,
    mockPayRequestId: '',
    cancelOrderRequestId: '',
    confirmOrderRequestId: '',

    canMockPay: false,
    canCancel: false,
    canConfirm: false,
    showContactPlatform: false,

    cancelDialogVisible: false,
    cancelReasonOptions: CANCEL_REASON_OPTIONS,
    cancelReasonPickerRange: CANCEL_REASON_OPTIONS.map((item) => item.label),
    cancelReasonPickerIndex: 0,
    cancelForm: {
      cancelReasonType: 0,
      cancelReason: ''
    },

    confirmRemark: ''
  },

  onLoad(options) {
    if (!auth.requireLogin()) {
      return
    }

    const orderId = options.orderId ? Number(options.orderId) : null

    if (!orderId) {
      wx.showToast({
        title: '订单ID为空',
        icon: 'none'
      })
      setTimeout(() => {
        wx.navigateBack()
      }, 800)
      return
    }

    this.setData({
      orderId
    })

    this.loadOrderDetail()
  },

  onShow() {
    if (this.data.orderId) {
      this.loadOrderDetail()
    }
  },

  onPullDownRefresh() {
    this.loadOrderDetail().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadOrderDetail() {
    if (!this.data.orderId || this.data.loading) {
      return
    }

    this.setData({
      loading: true
    })

    try {
      const results = await Promise.all([
        orderService.getOrderDetail(this.data.orderId),
        orderService.getOrderStatusLogs(this.data.orderId).catch(() => null)
      ])
      const detail = results[0]
      const statusLogs = Array.isArray(results[1]) ? results[1] : detail && detail.statusLogs
      const logs = Array.isArray(statusLogs) ? statusLogs : []
      const formattedOrder = this.formatOrder(detail)

      this.setData({
        loaded: true,
        order: formattedOrder,
        statusLogs: logs.map((item) => this.formatStatusLog(item)),
        canMockPay: canMockPay(detail),
        canCancel: canCancel(detail),
        canConfirm: canConfirm(detail),
        showContactPlatform:
          !canMockPay(detail) &&
          !canCancel(detail) &&
          !canConfirm(detail) &&
          detail.orderStatus < 6
      })
    } catch (error) {
      console.error('加载订单详情失败：', error)

      wx.showToast({
        title: '订单详情加载失败',
        icon: 'none'
      })

      this.setData({
        loaded: true,
        order: null,
        statusLogs: [],
        canMockPay: false,
        canCancel: false,
        canConfirm: false,
        showContactPlatform: false
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  async loadStatusLogs() {
    if (!this.data.orderId) return

    try {
      const logs = await orderService.getOrderStatusLogs(this.data.orderId)
      this.setData({
        statusLogs: (Array.isArray(logs) ? logs : []).map((item) => this.formatStatusLog(item))
      })
    } catch (error) {
      console.error('刷新状态日志失败：', error)
    }
  },

  formatOrder(order) {
    if (!order) return null

    return {
      ...order,
      orderStatusTextDisplay: getOrderStatusText(order),
      payStatusTextDisplay: getPayStatusText(order),
      fundStatusTextDisplay: getFundStatusText(order),
      orderAmountText: this.formatMoney(order.orderAmount),
      platformCommissionAmountText: this.formatMoney(order.platformCommissionAmount),
      runnerIncomeAmountText: this.formatMoney(order.runnerIncomeAmount),
      expectDeliveryTimeText: this.formatDateTime(order.expectDeliveryTime),
      createTimeText: this.formatDateTime(order.createTime),
      updateTimeText: this.formatDateTime(order.updateTime),
      payTimeText: this.formatDateTime(order.payTime),
      acceptTimeText: this.formatDateTime(order.acceptTime),
      pickupTimeText: this.formatDateTime(order.pickupTime),
      deliveryStartTimeText: this.formatDateTime(order.deliveryStartTime),
      deliveredTimeText: this.formatDateTime(order.deliveredTime),
      completeTimeText: this.formatDateTime(order.completeTime),
      cancelTimeText: this.formatDateTime(order.cancelTime)
    }
  },

  formatStatusLog(log) {
    return {
      ...log,
      createTimeText: this.formatDateTime(log.createTime),
      statusText: `${log.fromStatusText || '初始'} -> ${log.toStatusText || '-'}`
    }
  },

  formatMoney(value) {
    if (value === undefined || value === null || value === '') return '-'
    const numberValue = Number(value)
    return Number.isFinite(numberValue) ? `¥${numberValue.toFixed(2)}` : '-'
  },

  formatDateTime(value) {
    if (!value) return '-'
    return String(value).replace(/-/g, '/').slice(0, 16)
  },

  ensureMockPayRequestId() {
    if (!this.data.mockPayRequestId) {
      this.setData({
        mockPayRequestId: createRequestId()
      })
    }
  },

  ensureCancelOrderRequestId() {
    if (!this.data.cancelOrderRequestId) {
      this.setData({
        cancelOrderRequestId: createRequestId()
      })
    }
  },

  ensureConfirmOrderRequestId() {
    if (!this.data.confirmOrderRequestId) {
      this.setData({
        confirmOrderRequestId: createRequestId()
      })
    }
  },

  handleMockPay() {
    if (!this.data.canMockPay || this.data.paying) return

    wx.showModal({
      title: '模拟支付',
      content: '当前为开发环境模拟支付，不会发起真实微信扣款。确认模拟支付该订单吗？',
      confirmText: '模拟支付',
      success: async (modalResult) => {
        if (!modalResult.confirm) {
          this.setData({
            mockPayRequestId: ''
          })
          return
        }

        await this.submitMockPay()
      }
    })
  },

  async submitMockPay() {
    this.ensureMockPayRequestId()

    this.setData({
      paying: true
    })

    try {
      await orderService.mockPay(this.data.orderId, {
        requestId: this.data.mockPayRequestId
      })

      wx.showToast({
        title: '模拟支付成功',
        icon: 'success'
      })

      this.setData({
        mockPayRequestId: ''
      })

      await this.loadOrderDetail()
    } catch (error) {
      console.error('模拟支付失败：', error)
    } finally {
      this.setData({
        paying: false
      })
    }
  },

  openCancelDialog() {
    if (!this.data.canCancel || this.data.canceling) return

    this.setData({
      cancelDialogVisible: true,
      cancelOrderRequestId: createRequestId(),
      'cancelForm.cancelReasonType': 0,
      'cancelForm.cancelReason': '',
      cancelReasonPickerIndex: 0
    })
  },

  closeCancelDialog() {
    if (this.data.canceling) return

    this.setData({
      cancelDialogVisible: false,
      cancelOrderRequestId: '',
      'cancelForm.cancelReason': ''
    })
  },

  onCancelReasonTypeChange(event) {
    const index = Number(event.detail.value)
    const option = this.data.cancelReasonOptions[index]

    if (!option) return

    this.setData({
      cancelReasonPickerIndex: index,
      'cancelForm.cancelReasonType': option.value,
      cancelOrderRequestId: ''
    })
  },

  onCancelReasonInput(event) {
    this.setData({
      'cancelForm.cancelReason': event.detail.value,
      cancelOrderRequestId: ''
    })
  },

  async submitCancelOrder() {
    if (this.data.canceling) return

    const cancelReason = (this.data.cancelForm.cancelReason || '').trim()
    if (!cancelReason) {
      wx.showToast({
        title: '请输入取消原因',
        icon: 'none'
      })
      return
    }

    if (cancelReason.length > 500) {
      wx.showToast({
        title: '取消原因不能超过500位',
        icon: 'none'
      })
      return
    }

    this.ensureCancelOrderRequestId()

    this.setData({
      canceling: true
    })

    try {
      await orderService.cancelOrder(this.data.orderId, {
        requestId: this.data.cancelOrderRequestId,
        cancelReasonType: this.data.cancelForm.cancelReasonType,
        cancelReason
      })

      wx.showToast({
        title: '取消成功',
        icon: 'success'
      })

      this.setData({
        cancelDialogVisible: false,
        cancelOrderRequestId: ''
      })

      await this.loadOrderDetail()
    } catch (error) {
      console.error('取消订单失败：', error)
    } finally {
      this.setData({
        canceling: false
      })
    }
  },

  handleConfirmOrder() {
    if (!this.data.canConfirm || this.data.confirming) return

    this.ensureConfirmOrderRequestId()

    wx.showModal({
      title: '确认完成',
      content: '确认已收到服务并完成订单吗？确认后将以服务端结算结果为准。',
      confirmText: '确认完成',
      success: async (modalResult) => {
        if (!modalResult.confirm) {
          this.setData({
            confirmOrderRequestId: ''
          })
          return
        }

        await this.submitConfirmOrder()
      }
    })
  },

  async submitConfirmOrder() {
    this.ensureConfirmOrderRequestId()

    this.setData({
      confirming: true
    })

    try {
      await orderService.confirmOrder(this.data.orderId, {
        requestId: this.data.confirmOrderRequestId,
        confirmRemark: this.data.confirmRemark || null
      })

      wx.showToast({
        title: '已确认完成',
        icon: 'success'
      })

      this.setData({
        confirmOrderRequestId: '',
        confirmRemark: ''
      })

      await this.loadOrderDetail()
    } catch (error) {
      console.error('确认完成失败：', error)
    } finally {
      this.setData({
        confirming: false
      })
    }
  },

  onConfirmRemarkInput(event) {
    this.setData({
      confirmRemark: event.detail.value,
      confirmOrderRequestId: ''
    })
  },

  goOrderList() {
    wx.navigateTo({
      url: '/pages/order-list/order-list'
    })
  },

  goCreateOrder() {
    wx.navigateTo({
      url: '/pages/order-create/order-create'
    })
  }
})
