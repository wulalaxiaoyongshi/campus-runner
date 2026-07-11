const auth = require('../../utils/auth')
const runnerOrderService = require('../../services/runner-order')
const dispatchService = require('../../services/dispatch')
const categoryService = require('../../services/category')
const locationService = require('../../services/location')
const riskDevice = require('../../utils/riskDevice')
const { createRequestId } = require('../../utils/request-id')
const { formatMoney, formatDateTime } = require('../../utils/format')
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

    recommendLoading: false,
    recommendError: false,
    recommendLimit: 10,
    recommendTotal: 0,
    recommendFromCache: false,
    recommendations: [],
    clickingRecommendationId: null,
    feedbackingRecommendationId: null,
    acceptingRecommendationId: null,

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
    this.loadRecommendations(false)
    this.refreshList()
  },

  onShow() {
    if (this.data.loaded) {
      this.loadRecommendations(false)
      this.refreshList()
    }
  },

  onPullDownRefresh() {
    Promise.all([this.loadRecommendations(true), this.refreshList()]).finally(() => {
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

  async loadRecommendations(refresh) {
    if (this.data.recommendLoading) return

    this.setData({
      recommendLoading: true,
      recommendError: false
    })

    try {
      const result = await dispatchService.getRunnerRecommendations({
        limit: this.data.recommendLimit,
        refresh: !!refresh
      })
      const records = Array.isArray(result && result.records) ? result.records : []
      const recommendations = records.map((item) => this.formatRecommendationItem(item))

      this.setData({
        recommendTotal: Number((result && result.total) || recommendations.length || 0),
        recommendFromCache: !!(result && result.fromCache),
        recommendations
      })

      this.reportRecommendationViews(recommendations)
    } catch (error) {
      console.error('加载智能推荐失败：', error)
      this.setData({
        recommendError: true
      })
    } finally {
      this.setData({
        recommendLoading: false
      })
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
      runnerIncomeAmountText: formatMoney(item.runnerIncomeAmount),
      orderAmountText: formatMoney(item.orderAmount),
      expectDeliveryTimeText: formatDateTime(item.expectDeliveryTime),
      createTimeText: formatDateTime(item.createTime),
      canAccept: canRunnerAccept(item)
    }
  },

  formatRecommendationItem(item) {
    return {
      ...item,
      runnerIncomeAmountText: formatMoney(item.runnerIncomeAmount),
      orderAmountText: formatMoney(item.orderAmount),
      expectDeliveryTimeText: formatDateTime(item.expectDeliveryTime),
      expireTimeText: formatDateTime(item.expireTime),
      createTimeText: formatDateTime(item.createTime),
      distanceText: this.formatDistance(item.distanceMeters),
      recommendScoreText: this.formatScore(item.recommendScore)
    }
  },

  formatDistance(distanceMeters) {
    const distance = Number(distanceMeters || 0)
    if (!Number.isFinite(distance) || distance <= 0) return '-'
    if (distance < 1000) return `${distance.toFixed(0)}米`
    return `${(distance / 1000).toFixed(2)}km`
  },

  formatScore(score) {
    if (score === undefined || score === null || score === '') return '-'
    const scoreValue = Number(score)
    return Number.isFinite(scoreValue) ? scoreValue.toFixed(2) : String(score)
  },

  buildRecommendationRequestId(prefix) {
    return `${prefix}-${createRequestId()}`
  },

  reportRecommendationViews(recommendations) {
    if (!this.viewedRecommendationMap) {
      this.viewedRecommendationMap = {}
    }

    recommendations.forEach((item) => {
      const recommendationId = item.recommendationId
      if (!recommendationId || this.viewedRecommendationMap[recommendationId]) return

      this.viewedRecommendationMap[recommendationId] = true
      dispatchService
        .feedbackRecommendation(recommendationId, {
          requestId: this.buildRecommendationRequestId('recommend-view'),
          feedbackType: 'VIEW',
          feedbackRemark: '跑腿员浏览推荐订单'
        })
        .catch((error) => {
          // VIEW 曝光反馈失败不影响接单大厅使用，静默记录即可。
          console.warn('推荐曝光反馈失败：', error)
        })
    })
  },

  async submitRecommendationFeedback(recommendationId, feedbackType, feedbackRemark, silent) {
    if (!recommendationId) return null

    try {
      return await dispatchService.feedbackRecommendation(recommendationId, {
        requestId: this.buildRecommendationRequestId(`recommend-${feedbackType.toLowerCase()}`),
        feedbackType,
        feedbackRemark
      })
    } catch (error) {
      if (!silent) {
        throw error
      }
      console.warn(`推荐${feedbackType}反馈失败：`, error)
      return null
    }
  },

  removeRecommendation(recommendationId) {
    this.setData({
      recommendations: this.data.recommendations.filter((item) => {
        return String(item.recommendationId) !== String(recommendationId)
      }),
      recommendTotal: Math.max(this.data.recommendTotal - 1, 0)
    })
  },

  handleRefreshRecommendations() {
    this.loadRecommendations(true)
  },

  async handleRecommendationTap(event) {
    const recommendationId = event.currentTarget.dataset.recommendationId
    const recommendation = this.data.recommendations.find((item) => {
      return String(item.recommendationId) === String(recommendationId)
    })

    if (!recommendation || this.data.clickingRecommendationId) return

    this.setData({
      clickingRecommendationId: recommendationId
    })

    try {
      await this.submitRecommendationFeedback(
        recommendationId,
        'CLICK',
        '跑腿员点击了推荐订单',
        true
      )
      wx.showToast({
        title: '可点击去接单',
        icon: 'none'
      })
    } finally {
      this.setData({
        clickingRecommendationId: null
      })
    }
  },

  handleIgnoreRecommendation(event) {
    const recommendationId = event.currentTarget.dataset.recommendationId
    if (!recommendationId || this.data.feedbackingRecommendationId) return

    wx.showModal({
      title: '减少类似推荐',
      content: '确认对这类订单不感兴趣吗？',
      confirmText: '不感兴趣',
      success: async (result) => {
        if (!result.confirm) return

        this.setData({
          feedbackingRecommendationId: recommendationId
        })

        try {
          await this.submitRecommendationFeedback(
            recommendationId,
            'DISLIKE',
            '跑腿员点击不感兴趣',
            false
          )
          this.removeRecommendation(recommendationId)
          wx.showToast({
            title: '已减少类似推荐',
            icon: 'success'
          })
        } catch (error) {
          console.error('推荐不感兴趣反馈失败：', error)
        } finally {
          this.setData({
            feedbackingRecommendationId: null
          })
        }
      }
    })
  },

  handleAcceptRecommendation(event) {
    const recommendationId = event.currentTarget.dataset.recommendationId
    const recommendation = this.data.recommendations.find((item) => {
      return String(item.recommendationId) === String(recommendationId)
    })

    if (!recommendation || this.data.acceptingRecommendationId || this.data.acceptingOrderId) return

    riskDevice.reportRiskDeviceContext('before_accept_order')

    wx.showModal({
      title: '确认接推荐订单',
      content: 'ACCEPT 仅记录推荐意向，确认后仍会调用正式接单接口。',
      confirmText: '去接单',
      success: async (result) => {
        if (!result.confirm) return

        await this.submitRecommendationAccept(recommendation)
      }
    })
  },

  async submitRecommendationAccept(recommendation) {
    const orderId = recommendation.orderId
    const recommendationId = recommendation.recommendationId
    if (!orderId || !recommendationId) return

    this.setData({
      acceptingRecommendationId: recommendationId,
      acceptingOrderId: orderId
    })

    try {
      // ACCEPT 是推荐行为反馈，不代表正式接单；正式接单仍调用 acceptOrder。
      await this.submitRecommendationFeedback(
        recommendationId,
        'ACCEPT',
        '跑腿员点击推荐订单去接单',
        true
      )

      const requestId = this.ensureAcceptRequestId(orderId)
      await runnerOrderService.acceptOrder(orderId, {
        requestId
      })

      this.removeRecommendation(recommendationId)
      this.setData({
        records: this.data.records.filter((item) => String(item.orderId) !== String(orderId)),
        total: Math.max(this.data.total - 1, 0)
      })
      this.clearAcceptRequestId()

      wx.showToast({
        title: '接单成功',
        icon: 'success'
      })

      await Promise.all([this.loadRecommendations(true), this.refreshList()])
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
      console.error('推荐订单接单失败：', error)
      await Promise.all([this.loadRecommendations(true), this.refreshList()])
    } finally {
      this.setData({
        acceptingRecommendationId: null,
        acceptingOrderId: null
      })
    }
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
      const requestId = `runner-accept-${createRequestId()}`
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
    riskDevice.reportRiskDeviceContext('before_accept_order')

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
      this.loadRecommendations(true)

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
      this.loadRecommendations(true)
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
    this.loadRecommendations(true)
    this.refreshList()
  }
})
