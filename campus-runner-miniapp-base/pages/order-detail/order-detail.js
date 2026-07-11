/**
 * 订单详情页面。
 */

const auth = require('../../utils/auth')
const orderService = require('../../services/order')
const runnerOrderService = require('../../services/runner-order')
const reviewCreditService = require('../../services/review-credit')
const realtimeService = require('../../services/realtime')
const etaService = require('../../services/eta')
const realtimeSocket = require('../../utils/realtimeSocket')
const storage = require('../../utils/storage')
const riskDevice = require('../../utils/riskDevice')
const { createRequestId } = require('../../utils/request-id')
const { formatMoney, formatDateTime } = require('../../utils/format')
const {
  CANCEL_REASON_OPTIONS,
  ORDER_STATUS,
  canCancel,
  canComplain,
  canConfirm,
  canMockPay,
  canRunnerDelivered,
  canRunnerPickup,
  canRunnerRequestCancel,
  canRunnerStartDelivery,
  getFundStatusText,
  getOrderStatusClass,
  getOrderStatusText,
  getPayStatusText
} = require('../../constants/order')

const RUNNER_DETAIL_CACHE_KEY = 'runner_order_detail_cache'
const PROOF_BIZ_TYPE = {
  pickup: 3,
  delivered: 4
}

Page({
  data: {
    orderId: null,
    isRunnerMode: false,
    loading: false,
    loaded: false,
    order: null,
    statusLogs: [],
    etaLoading: false,
    latestEta: null,
    etaHistory: [],
    etaHistoryVisible: false,
    etaOrderFinished: false,
    etaErrorText: '',

    paying: false,
    canceling: false,
    confirming: false,
    mockPayRequestId: '',
    cancelOrderRequestId: '',
    confirmOrderRequestId: '',

    canMockPay: false,
    canCancel: false,
    canConfirm: false,
    canComplain: false,
    reviewStatusLoading: false,
    reviewStatus: null,
    canReviewOrder: false,
    reviewedOrder: false,
    showReviewEntry: false,
    reviewStatusHint: '',
    showContactPlatform: false,

    cancelDialogVisible: false,
    cancelReasonOptions: CANCEL_REASON_OPTIONS,
    cancelReasonPickerRange: CANCEL_REASON_OPTIONS.map((item) => item.label),
    cancelReasonPickerIndex: 0,
    cancelForm: {
      cancelReasonType: 0,
      cancelReason: ''
    },

    confirmRemark: '',
    canRunnerPickup: false,
    canRunnerStartDelivery: false,
    canRunnerDelivered: false,
    canRunnerRequestCancel: false,
    runnerActionText: '',
    runnerActionType: '',
    runnerStatusClass: '',

    pickupSubmitting: false,
    startDeliverySubmitting: false,
    deliveredSubmitting: false,
    runnerCancelSubmitting: false,
    pickupRequestId: '',
    startDeliveryRequestId: '',
    deliveredRequestId: '',
    cancelRequestId: '',

    proofDialogVisible: false,
    proofAction: '',
    proofBizType: 3,
    proofFiles: [],
    proofFileIds: [],
    proofRemark: '',

    runnerCancelDialogVisible: false,
    runnerCancelReasonPickerIndex: 0,
    runnerCancelForm: {
      cancelReasonType: 0,
      cancelReason: ''
    },

    conversationOpening: false,
    locationReporting: false,
    locationPermissionDenied: false,
    locationClientSeq: 0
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
      orderId,
      isRunnerMode: options.role === 'runner'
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

  onHide() {
    this.stopRunnerLocationReporting()
  },

  onUnload() {
    this.stopRunnerLocationReporting()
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
        this.data.isRunnerMode ? this.loadRunnerOrderFromCache() : orderService.getOrderDetail(this.data.orderId),
        orderService.getOrderStatusLogs(this.data.orderId).catch(() => null),
        etaService.getOrderLatestEta(this.data.orderId).catch(() => null),
        etaService.getOrderEtaHistory(this.data.orderId, { limit: 20 }).catch(() => null)
      ])
      const detail = results[0]
      const statusLogs = Array.isArray(results[1]) ? results[1] : detail && detail.statusLogs
      const latestEta = results[2]
      const etaHistoryResult = results[3]
      const logs = Array.isArray(statusLogs) ? statusLogs : []
      const formattedOrder = this.formatOrder(detail)
      const etaOrderFinished = Number(detail && detail.orderStatus) >= 6

      this.setData({
        loaded: true,
        order: formattedOrder,
        statusLogs: logs.map((item) => this.formatStatusLog(item)),
        latestEta: this.formatEta(latestEta),
        etaHistory: (Array.isArray(etaHistoryResult && etaHistoryResult.records)
          ? etaHistoryResult.records
          : []
        ).map((item, index) => this.formatEta(item, index)),
        etaOrderFinished,
        etaErrorText: '',
        canMockPay: !this.data.isRunnerMode && canMockPay(detail),
        canCancel: !this.data.isRunnerMode && canCancel(detail),
        canConfirm: !this.data.isRunnerMode && canConfirm(detail),
        canComplain: !this.data.isRunnerMode && canComplain(detail),
        showContactPlatform:
          !this.data.isRunnerMode &&
          !canMockPay(detail) &&
          !canCancel(detail) &&
          !canConfirm(detail) &&
          !canComplain(detail) &&
          detail.orderStatus < 6,
        canRunnerPickup: this.data.isRunnerMode && canRunnerPickup(detail),
        canRunnerStartDelivery: this.data.isRunnerMode && canRunnerStartDelivery(detail),
        canRunnerDelivered: this.data.isRunnerMode && canRunnerDelivered(detail),
        canRunnerRequestCancel: this.data.isRunnerMode && canRunnerRequestCancel(detail),
        runnerStatusClass: getOrderStatusClass(detail),
        runnerActionType: this.getRunnerAction(detail).type,
        runnerActionText: this.getRunnerAction(detail).text
      })

      this.syncRunnerLocationReporting(formattedOrder)
      await this.loadReviewStatus()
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
        latestEta: null,
        etaHistory: [],
        etaHistoryVisible: false,
        etaOrderFinished: false,
        etaErrorText: '',
        canMockPay: false,
        canCancel: false,
        canConfirm: false,
        canComplain: false,
        reviewStatus: null,
        canReviewOrder: false,
        reviewedOrder: false,
        showReviewEntry: false,
        reviewStatusHint: '',
        showContactPlatform: false,
        canRunnerPickup: false,
        canRunnerStartDelivery: false,
        canRunnerDelivered: false,
        canRunnerRequestCancel: false,
        runnerActionType: '',
        runnerActionText: ''
      })
      this.stopRunnerLocationReporting()
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  async loadRunnerOrderFromCache() {
    const cache = wx.getStorageSync(RUNNER_DETAIL_CACHE_KEY)

    if (cache && String(cache.orderId) === String(this.data.orderId)) {
      return cache
    }

    const pageResult = await runnerOrderService.getMyRunnerOrderPage({
      pageNo: 1,
      pageSize: 100
    })
    const records = Array.isArray(pageResult && pageResult.records) ? pageResult.records : []
    const detail = records.find((item) => String(item.orderId) === String(this.data.orderId))

    if (!detail) {
      throw new Error('未找到跑腿员订单')
    }

    wx.setStorageSync(RUNNER_DETAIL_CACHE_KEY, detail)
    return detail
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

  async loadEtaInfo() {
    if (!this.data.orderId) return

    this.setData({
      etaLoading: true,
      etaErrorText: ''
    })

    try {
      const results = await Promise.all([
        etaService.getOrderLatestEta(this.data.orderId).catch(() => null),
        etaService.getOrderEtaHistory(this.data.orderId, { limit: 20 }).catch(() => null)
      ])
      const historyResult = results[1]
      this.setData({
        latestEta: this.formatEta(results[0]),
        etaHistory: (Array.isArray(historyResult && historyResult.records)
          ? historyResult.records
          : []
        ).map((item, index) => this.formatEta(item, index)),
        etaErrorText: ''
      })
    } catch (error) {
      console.error('刷新ETA失败：', error)
      this.setData({
        etaErrorText: 'ETA 信息刷新失败，请稍后重试'
      })
    } finally {
      this.setData({
        etaLoading: false
      })
    }
  },

  async openEtaHistory() {
    if (this.data.etaLoading) return

    this.setData({
      etaHistoryVisible: true
    })
    await this.loadEtaInfo()
  },

  closeEtaHistory() {
    this.setData({
      etaHistoryVisible: false
    })
  },

  async loadReviewStatus() {
    if (this.data.isRunnerMode || !this.data.orderId) {
      this.setData({
        reviewStatus: null,
        canReviewOrder: false,
        reviewedOrder: false,
        showReviewEntry: false,
        reviewStatusHint: ''
      })
      return
    }

    this.setData({
      reviewStatusLoading: true
    })

    try {
      const status = await reviewCreditService.getOrderReviewStatus(this.data.orderId)
      const orderStatus = Number((status && status.orderStatus) || (this.data.order && this.data.order.orderStatus))
      const completedLike = orderStatus >= 6
      const reviewed = !!(status && status.reviewed)
      const canReviewOrder = !!(status && status.canReview)
      const reviewStatusHint = reviewed
        ? '该订单已评价'
        : ((status && status.cannotReviewReason) || '')

      this.setData({
        reviewStatus: status,
        canReviewOrder,
        reviewedOrder: reviewed,
        showReviewEntry: !!(status && completedLike && (canReviewOrder || reviewed || reviewStatusHint)),
        reviewStatusHint
      })
    } catch (error) {
      console.error('加载评价状态失败：', error)
      this.setData({
        reviewStatus: null,
        canReviewOrder: false,
        reviewedOrder: false,
        showReviewEntry: false,
        reviewStatusHint: ''
      })
    } finally {
      this.setData({
        reviewStatusLoading: false
      })
    }
  },

  formatOrder(order) {
    if (!order) return null

    return {
      ...order,
      orderStatusTextDisplay: getOrderStatusText(order),
      payStatusTextDisplay: getPayStatusText(order),
      fundStatusTextDisplay: getFundStatusText(order),
      orderAmountText: formatMoney(order.orderAmount, '-'),
      platformCommissionAmountText: formatMoney(order.platformCommissionAmount, '-'),
      runnerIncomeAmountText: formatMoney(order.runnerIncomeAmount, '-'),
      expectDeliveryTimeText: formatDateTime(order.expectDeliveryTime),
      createTimeText: formatDateTime(order.createTime),
      updateTimeText: formatDateTime(order.updateTime),
      payTimeText: formatDateTime(order.payTime),
      acceptTimeText: formatDateTime(order.acceptTime),
      pickupTimeText: formatDateTime(order.pickupTime),
      deliveryStartTimeText: formatDateTime(order.deliveryStartTime),
      deliveredTimeText: formatDateTime(order.deliveredTime),
      completeTimeText: formatDateTime(order.completeTime),
      cancelTimeText: formatDateTime(order.cancelTime)
    }
  },

  getRunnerAction(order) {
    if (canRunnerPickup(order)) return { type: 'pickup', text: '标记取件' }
    if (canRunnerStartDelivery(order)) return { type: 'startDelivery', text: '开始配送' }
    if (canRunnerDelivered(order)) return { type: 'delivered', text: '标记送达' }
    if (order && order.orderStatus === 5) return { type: '', text: '等待用户确认' }
    if (order && order.orderStatus === 9) return { type: '', text: '平台处理中' }
    return { type: '', text: '' }
  },

  formatStatusLog(log) {
    return {
      ...log,
      createTimeText: formatDateTime(log.createTime),
      statusText: `${log.fromStatusText || '初始'} -> ${log.toStatusText || '-'}`
    }
  },

  formatEta(eta, index = 0) {
    if (!eta) return null

    return {
      ...eta,
      idKey:
        eta.predictionId ||
        eta.recordId ||
        eta.id ||
        `${eta.triggerType || 'ETA'}-${eta.createTime || index}`,
      distanceText: this.formatDistance(eta.distanceMeters),
      pickupMinutesText:
        eta.pickupMinutes === undefined || eta.pickupMinutes === null ? '-' : `${eta.pickupMinutes}分钟`,
      deliveryMinutesText:
        eta.deliveryMinutes === undefined || eta.deliveryMinutes === null ? '-' : `${eta.deliveryMinutes}分钟`,
      estimatedMinutesText:
        eta.estimatedMinutes === undefined || eta.estimatedMinutes === null ? '-' : `${eta.estimatedMinutes}分钟`,
      rangeText:
        eta.minMinutes === undefined ||
        eta.minMinutes === null ||
        eta.maxMinutes === undefined ||
        eta.maxMinutes === null
          ? '-'
          : `${eta.minMinutes}-${eta.maxMinutes}分钟`,
      predictedPickupAtText: formatDateTime(eta.predictedPickupAt),
      predictedDeliveryAtText: formatDateTime(eta.predictedDeliveryAt),
      actualDeliveryAtText: formatDateTime(eta.actualDeliveryAt),
      createTimeText: formatDateTime(eta.createTime),
      updateTimeText: formatDateTime(eta.updateTime || eta.createTime),
      absoluteErrorMinutesText:
        eta.absoluteErrorMinutes === undefined || eta.absoluteErrorMinutes === null
          ? ''
          : `${eta.absoluteErrorMinutes}分钟`,
      confidenceText: eta.confidenceLevel || '-'
    }
  },

  formatDistance(distanceMeters) {
    const distance = Number(distanceMeters || 0)
    if (!distance) return '-'
    if (distance < 1000) return `${distance}m`
    return `${(distance / 1000).toFixed(2)}km`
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
    riskDevice.reportRiskDeviceContext('before_pay')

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

  goComplaintPage() {
    if (!this.data.canComplain || !this.data.orderId) {
      wx.showToast({
        title: '当前订单暂不能投诉',
        icon: 'none'
      })
      this.loadOrderDetail()
      return
    }

    wx.navigateTo({
      url: `/pages/order-complaint/order-complaint?orderId=${this.data.orderId}`
    })
  },

  goReviewCreate() {
    if (!this.data.canReviewOrder || !this.data.orderId) {
      wx.showToast({
        title: this.data.reviewStatusHint || '当前订单暂不能评价',
        icon: 'none'
      })
      this.loadReviewStatus()
      return
    }

    wx.navigateTo({
      url: `/pages/review/create?orderId=${this.data.orderId}`
    })
  },

  goRunnerReviews() {
    const runnerId = this.data.order && this.data.order.runnerId
    if (!runnerId) {
      wx.showToast({
        title: '暂无跑腿员信息',
        icon: 'none'
      })
      return
    }

    wx.navigateTo({
      url: `/pages/runner-reviews/runner-reviews?runnerId=${runnerId}`
    })
  },

  goAfterSalesProgress() {
    if (!this.data.orderId) return

    wx.navigateTo({
      url: `/pages/after-sales/index?orderId=${this.data.orderId}`
    })
  },

  async goConversation() {
    if (!this.data.orderId || this.data.conversationOpening) return

    this.setData({
      conversationOpening: true
    })

    try {
      const detail = await realtimeService.createOrGetOrderConversation(this.data.orderId, {
        requestId: createRequestId()
      })
      const conversationId = detail && (detail.id || detail.conversationId)
      if (!conversationId) {
        wx.showToast({
          title: '会话信息不完整',
          icon: 'none'
        })
        return
      }

      wx.navigateTo({
        url: `/pages/conversation/detail?conversationId=${conversationId}`
      })
    } catch (error) {
      console.error('open conversation failed:', error)
    } finally {
      this.setData({
        conversationOpening: false
      })
    }
  },

  goRunnerLocation() {
    if (!this.data.orderId) return

    wx.navigateTo({
      url: `/pages/location/track?orderId=${this.data.orderId}&mode=latest`
    })
  },

  goLocationTrack() {
    if (!this.data.orderId) return

    wx.navigateTo({
      url: `/pages/location/track?orderId=${this.data.orderId}`
    })
  },

  canReportRunnerLocation(order) {
    if (!this.data.isRunnerMode || !order) return false

    const userInfo = storage.getUserInfo() || {}
    const currentUserId = userInfo.userId || userInfo.id
    const reportableStatuses = [
      ORDER_STATUS.ACCEPTED,
      ORDER_STATUS.PICKED_UP,
      ORDER_STATUS.DELIVERING,
      ORDER_STATUS.WAIT_CONFIRM
    ]

    return (
      currentUserId &&
      order.runnerId &&
      String(currentUserId) === String(order.runnerId) &&
      reportableStatuses.indexOf(order.orderStatus) >= 0
    )
  },

  syncRunnerLocationReporting(order) {
    if (this.canReportRunnerLocation(order)) {
      this.startRunnerLocationReporting()
      return
    }

    this.stopRunnerLocationReporting()
  },

  startRunnerLocationReporting() {
    if (this.locationReportTimer) return

    this.setData({
      locationReporting: true,
      locationPermissionDenied: false
    })

    realtimeSocket.connect().catch((error) => {
      console.warn('location websocket connect failed:', error)
    })
    this.reportCurrentLocation()
    this.locationReportTimer = setInterval(() => {
      this.reportCurrentLocation()
    }, 10000)
  },

  stopRunnerLocationReporting() {
    if (this.locationReportTimer) {
      clearInterval(this.locationReportTimer)
      this.locationReportTimer = null
    }

    if (this.data.locationReporting) {
      this.setData({
        locationReporting: false
      })
    }
  },

  getCurrentLocation() {
    return new Promise((resolve, reject) => {
      wx.getLocation({
        type: 'gcj02',
        success: resolve,
        fail: reject
      })
    })
  },

  async reportCurrentLocation() {
    if (!this.canReportRunnerLocation(this.data.order)) {
      this.stopRunnerLocationReporting()
      return
    }

    try {
      const location = await this.getCurrentLocation()
      const clientSeq = this.data.locationClientSeq + 1
      const reportTime = new Date().toISOString().slice(0, 19)
      const payload = {
        requestId: createRequestId(),
        orderId: this.data.orderId,
        clientSeq,
        longitude: location.longitude,
        latitude: location.latitude,
        accuracy: location.accuracy,
        speed: location.speed,
        direction: location.direction,
        altitude: location.altitude,
        reportTime,
        rawJson: JSON.stringify({
          provider: 'wx.getLocation',
          type: 'gcj02'
        })
      }

      this.setData({
        locationClientSeq: clientSeq
      })

      if (realtimeSocket.isConnected()) {
        const sent = realtimeSocket.sendEvent('RUNNER.LOCATION.UPDATE', payload)
        if (sent) return
      }

      await realtimeService.reportRunnerLocation({
        ...payload,
        sourceType: 'REST'
      })
    } catch (error) {
      if (error && error.code === 63013) return
      if (!this.data.locationPermissionDenied) {
        this.setData({
          locationPermissionDenied: true
        })
        wx.showToast({
          title: '定位未开启，无法上报位置',
          icon: 'none'
        })
      }
    }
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

  handleRunnerPrimaryAction() {
    const action = this.data.runnerActionType

    if (action === 'pickup') {
      this.openProofDialog('pickup')
      return
    }

    if (action === 'startDelivery') {
      this.handleRunnerStartDelivery()
      return
    }

    if (action === 'delivered') {
      this.openProofDialog('delivered')
    }
  },

  openProofDialog(action) {
    if (this.data.pickupSubmitting || this.data.deliveredSubmitting) return

    const isPickup = action === 'pickup'
    if ((isPickup && !this.data.canRunnerPickup) || (!isPickup && !this.data.canRunnerDelivered)) {
      return
    }

    this.setData({
      proofDialogVisible: true,
      proofAction: action,
      proofBizType: PROOF_BIZ_TYPE[action],
      proofFiles: [],
      proofFileIds: [],
      proofRemark: '',
      pickupRequestId: isPickup ? createRequestId() : this.data.pickupRequestId,
      deliveredRequestId: isPickup ? this.data.deliveredRequestId : createRequestId()
    })
  },

  closeProofDialog() {
    if (this.data.pickupSubmitting || this.data.deliveredSubmitting) return

    const action = this.data.proofAction
    this.setData({
      proofDialogVisible: false,
      proofAction: '',
      proofFiles: [],
      proofFileIds: [],
      proofRemark: '',
      pickupRequestId: action === 'pickup' ? '' : this.data.pickupRequestId,
      deliveredRequestId: action === 'delivered' ? '' : this.data.deliveredRequestId
    })
  },

  onProofFileChange(event) {
    const action = this.data.proofAction
    this.setData({
      proofFiles: event.detail.files || [],
      proofFileIds: event.detail.fileIds || [],
      pickupRequestId: action === 'pickup' ? '' : this.data.pickupRequestId,
      deliveredRequestId: action === 'delivered' ? '' : this.data.deliveredRequestId
    })
  },

  onProofRemarkInput(event) {
    const action = this.data.proofAction
    this.setData({
      proofRemark: event.detail.value,
      pickupRequestId: action === 'pickup' ? '' : this.data.pickupRequestId,
      deliveredRequestId: action === 'delivered' ? '' : this.data.deliveredRequestId
    })
  },

  submitProofAction() {
    const action = this.data.proofAction
    const proofRemark = (this.data.proofRemark || '').trim()

    if (!this.data.proofFileIds.length) {
      wx.showToast({
        title: '请先上传凭证',
        icon: 'none'
      })
      return
    }

    if (this.data.proofFileIds.length > 9) {
      wx.showToast({
        title: '凭证数量不能超过9个',
        icon: 'none'
      })
      return
    }

    const uploading = this.data.proofFiles.some((item) => item.uploading)
    if (uploading) {
      wx.showToast({
        title: '请等待凭证上传完成',
        icon: 'none'
      })
      return
    }

    if (proofRemark.length > 255) {
      wx.showToast({
        title: '凭证备注不能超过255位',
        icon: 'none'
      })
      return
    }

    wx.showModal({
      title: action === 'pickup' ? '确认取件' : '确认送达',
      content:
        action === 'pickup'
          ? '确认已取到物品并提交取件凭证吗？'
          : '标记送达后将等待用户确认，不会立即结算。',
      confirmText: action === 'pickup' ? '确认取件' : '确认送达',
      success: async (result) => {
        if (result.confirm) {
          await this.doSubmitProofAction(proofRemark)
        }
      }
    })
  },

  async doSubmitProofAction(proofRemark) {
    const action = this.data.proofAction
    const isPickup = action === 'pickup'
    const requestId = isPickup
      ? this.data.pickupRequestId || createRequestId()
      : this.data.deliveredRequestId || createRequestId()

    this.setData({
      pickupSubmitting: isPickup,
      deliveredSubmitting: !isPickup,
      pickupRequestId: isPickup ? requestId : this.data.pickupRequestId,
      deliveredRequestId: isPickup ? this.data.deliveredRequestId : requestId
    })

    try {
      const payload = {
        requestId,
        proofFileIds: this.data.proofFileIds,
        proofRemark: proofRemark || null
      }
      const actionResult = isPickup
        ? await runnerOrderService.pickupOrder(this.data.orderId, payload)
        : await runnerOrderService.deliveredOrder(this.data.orderId, payload)

      wx.showToast({
        title: isPickup ? '已标记取件' : '已标记送达',
        icon: 'success'
      })

      this.applyRunnerActionResult(actionResult)
      this.setData({
        proofDialogVisible: false,
        proofAction: '',
        proofFiles: [],
        proofFileIds: [],
        proofRemark: '',
        pickupRequestId: isPickup ? '' : this.data.pickupRequestId,
        deliveredRequestId: isPickup ? this.data.deliveredRequestId : ''
      })

      await this.refreshRunnerDetailAfterAction()
    } catch (error) {
      console.error('提交跑腿凭证失败：', error)
      await this.refreshRunnerDetailAfterAction()
    } finally {
      this.setData({
        pickupSubmitting: false,
        deliveredSubmitting: false
      })
    }
  },

  handleRunnerStartDelivery() {
    if (!this.data.canRunnerStartDelivery || this.data.startDeliverySubmitting) return

    if (!this.data.startDeliveryRequestId) {
      this.setData({
        startDeliveryRequestId: createRequestId()
      })
    }

    wx.showModal({
      title: '开始配送',
      content: '确认已取到物品并开始配送吗？',
      confirmText: '开始配送',
      success: async (result) => {
        if (!result.confirm) {
          this.setData({
            startDeliveryRequestId: ''
          })
          return
        }

        await this.submitRunnerStartDelivery()
      }
    })
  },

  async submitRunnerStartDelivery() {
    const requestId = this.data.startDeliveryRequestId || createRequestId()

    this.setData({
      startDeliverySubmitting: true,
      startDeliveryRequestId: requestId
    })

    try {
      const actionResult = await runnerOrderService.startDelivery(this.data.orderId, {
        requestId
      })

      wx.showToast({
        title: '已开始配送',
        icon: 'success'
      })

      this.applyRunnerActionResult(actionResult)
      this.setData({
        startDeliveryRequestId: ''
      })

      await this.refreshRunnerDetailAfterAction()
    } catch (error) {
      console.error('开始配送失败：', error)
      await this.refreshRunnerDetailAfterAction()
    } finally {
      this.setData({
        startDeliverySubmitting: false
      })
    }
  },

  openRunnerCancelDialog() {
    if (!this.data.canRunnerRequestCancel || this.data.runnerCancelSubmitting) return

    this.setData({
      runnerCancelDialogVisible: true,
      cancelRequestId: createRequestId(),
      runnerCancelReasonPickerIndex: 0,
      'runnerCancelForm.cancelReasonType': 0,
      'runnerCancelForm.cancelReason': ''
    })
  },

  closeRunnerCancelDialog() {
    if (this.data.runnerCancelSubmitting) return

    this.setData({
      runnerCancelDialogVisible: false,
      cancelRequestId: '',
      'runnerCancelForm.cancelReason': ''
    })
  },

  onRunnerCancelReasonTypeChange(event) {
    const index = Number(event.detail.value)
    const option = this.data.cancelReasonOptions[index]
    if (!option) return

    this.setData({
      runnerCancelReasonPickerIndex: index,
      'runnerCancelForm.cancelReasonType': option.value,
      cancelRequestId: ''
    })
  },

  onRunnerCancelReasonInput(event) {
    this.setData({
      'runnerCancelForm.cancelReason': event.detail.value,
      cancelRequestId: ''
    })
  },

  submitRunnerCancelRequest() {
    const cancelReason = (this.data.runnerCancelForm.cancelReason || '').trim()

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

    wx.showModal({
      title: '申请取消',
      content: '申请取消需要平台审核，提交后订单将进入平台处理中。',
      confirmText: '提交申请',
      success: async (result) => {
        if (result.confirm) {
          await this.doSubmitRunnerCancel(cancelReason)
        }
      }
    })
  },

  async doSubmitRunnerCancel(cancelReason) {
    const requestId = this.data.cancelRequestId || createRequestId()

    this.setData({
      runnerCancelSubmitting: true,
      cancelRequestId: requestId
    })

    try {
      const result = await runnerOrderService.requestCancel(this.data.orderId, {
        requestId,
        cancelReasonType: this.data.runnerCancelForm.cancelReasonType,
        cancelReason
      })

      wx.showToast({
        title: '申请已提交',
        icon: 'success'
      })

      this.applyRunnerActionResult(result)
      this.setData({
        runnerCancelDialogVisible: false,
        cancelRequestId: ''
      })

      await this.refreshRunnerDetailAfterAction()
    } catch (error) {
      console.error('跑腿员申请取消失败：', error)
      await this.refreshRunnerDetailAfterAction()
    } finally {
      this.setData({
        runnerCancelSubmitting: false
      })
    }
  },

  applyRunnerActionResult(actionResult) {
    if (!actionResult || !this.data.order) return

    const nextOrder = this.formatOrder({
      ...this.data.order,
      orderStatus: actionResult.orderStatus,
      orderStatusText: actionResult.orderStatusText,
      payStatus: actionResult.payStatus !== undefined ? actionResult.payStatus : this.data.order.payStatus,
      payStatusText: actionResult.payStatusText || this.data.order.payStatusText,
      fundStatus: actionResult.fundStatus !== undefined ? actionResult.fundStatus : this.data.order.fundStatus,
      fundStatusText: actionResult.fundStatusText || this.data.order.fundStatusText
    })

    wx.setStorageSync(RUNNER_DETAIL_CACHE_KEY, nextOrder)

    this.setData({
      order: nextOrder,
      canRunnerPickup: canRunnerPickup(nextOrder),
      canRunnerStartDelivery: canRunnerStartDelivery(nextOrder),
      canRunnerDelivered: canRunnerDelivered(nextOrder),
      canRunnerRequestCancel: canRunnerRequestCancel(nextOrder),
      runnerStatusClass: getOrderStatusClass(nextOrder),
      runnerActionType: this.getRunnerAction(nextOrder).type,
      runnerActionText: this.getRunnerAction(nextOrder).text
    })
  },

  async refreshRunnerDetailAfterAction() {
    if (!this.data.isRunnerMode) return

    wx.removeStorageSync(RUNNER_DETAIL_CACHE_KEY)

    await Promise.all([
      this.loadOrderDetail(),
      this.loadStatusLogs()
    ])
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
