/**
 * 创建订单页面。
 */

const auth = require('../../utils/auth')
const categoryService = require('../../services/category')
const locationService = require('../../services/location')
const addressService = require('../../services/address')
const orderService = require('../../services/order')
const pricingService = require('../../services/pricing')
const etaService = require('../../services/eta')
const storage = require('../../utils/storage')
const riskDevice = require('../../utils/riskDevice')
const { createRequestId } = require('../../utils/request-id')
const { formatMoney, formatDateTime } = require('../../utils/format')

Page({
  data: {
    loading: false,
    submitting: false,
    createOrderRequestId: '',

    quoteLoading: false,
    quoteRefreshing: false,
    quoteInfo: null,
    quoteDirty: true,
    quoteRequestId: '',
    refreshQuoteRequestId: '',

    etaLoading: false,
    etaInfo: null,
    etaDirty: true,
    etaEstimateRequestId: '',
    etaErrorText: '',

    categoryList: [],
    categoryPickerRange: [],
    categoryPickerIndex: -1,

    locationList: [],
    locationPickerRange: [],
    pickupLocationPickerIndex: -1,
    deliveryLocationPickerIndex: -1,

    addressList: [],
    addressPickerRange: [],
    addressPickerIndex: -1,

    form: {
      categoryId: null,
      categoryName: '',
      pickupLocationId: null,
      pickupLocationName: '',
      pickupAddressDetail: '',
      pickupCode: '',
      deliveryLocationId: null,
      deliveryLocationName: '',
      deliveryAddressDetail: '',
      contactName: '',
      contactPhone: '',
      itemDescription: '',
      orderRemark: '',
      orderAmount: '',
      weightKg: '1.00',
      expectDeliveryTime: ''
    }
  },

  onLoad(options) {
    if (!auth.requireLogin()) {
      return
    }

    riskDevice.reportRiskDeviceContext('order_create_page')
    this.initUserContact()
    this.loadFormOptions(options || {})
  },

  initUserContact() {
    const userInfo = storage.getUserInfo() || {}

    this.setData({
      'form.contactName': userInfo.realName || userInfo.nickname || '',
      'form.contactPhone': userInfo.phone || ''
    })
  },

  async loadFormOptions(options) {
    this.setData({
      loading: true
    })

    try {
      const results = await Promise.all([
        categoryService.getEnabledCategories(),
        locationService.getLocationList(),
        addressService.getAddressList().catch(() => [])
      ])

      const categoryList = Array.isArray(results[0]) ? results[0] : []
      const locationList = this.flattenLocationList(Array.isArray(results[1]) ? results[1] : [])
      const addressList = Array.isArray(results[2]) ? results[2] : []
      const selectedCategoryId = options.categoryId ? Number(options.categoryId) : null
      const categoryPickerIndex = selectedCategoryId
        ? categoryList.findIndex((item) => item.categoryId === selectedCategoryId)
        : -1

      this.setData({
        categoryList,
        categoryPickerRange: categoryList.map((item) => this.formatCategoryName(item)),
        locationList,
        locationPickerRange: locationList.map((item) => item.displayName),
        addressList,
        addressPickerRange: addressList.map((item) => {
          return `${item.contactName} ${item.contactPhone} ${item.locationName || ''}`
        }),
        categoryPickerIndex
      })

      if (categoryPickerIndex >= 0) {
        const category = categoryList[categoryPickerIndex]
        this.setData({
          'form.categoryId': category.categoryId,
          'form.categoryName': category.categoryName
        })
        this.markQuoteDirty()
      }

      const defaultAddressIndex = addressList.findIndex((item) => item.defaultFlag === 1)
      if (defaultAddressIndex >= 0) {
        this.applyAddress(addressList[defaultAddressIndex], defaultAddressIndex)
        this.markQuoteDirty()
      }
    } catch (error) {
      console.error('加载下单选项失败：', error)

      wx.showToast({
        title: '下单选项加载失败',
        icon: 'none'
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  formatCategoryName(category) {
    const minFee = formatMoney(category.minFee)
    const maxFee = formatMoney(category.maxFee)
    return `${category.categoryName} ${minFee}-${maxFee}`
  },

  flattenLocationList(list) {
    const typeNameMap = {
      1: '快递站',
      2: '宿舍楼',
      3: '教学楼',
      4: '食堂',
      5: '公共区域'
    }

    return list
      .map((item) => {
        const typeName = typeNameMap[item.locationType] || '其他'

        return {
          ...item,
          displayName: `${typeName} - ${item.locationName}`
        }
      })
      .sort((a, b) => {
        const typeA = a.locationType || 0
        const typeB = b.locationType || 0

        if (typeA !== typeB) {
          return typeA - typeB
        }

        return (a.sortNo || 0) - (b.sortNo || 0)
      })
  },

  clearCreateRequestId() {
    if (this.data.createOrderRequestId) {
      this.setData({
        createOrderRequestId: ''
      })
    }
  },

  markQuoteDirty() {
    this.setData({
      quoteInfo: null,
      quoteDirty: true,
      quoteRequestId: '',
      refreshQuoteRequestId: '',
      etaInfo: null,
      etaDirty: true,
      etaEstimateRequestId: '',
      etaErrorText: '',
      'form.orderAmount': ''
    })
    this.clearCreateRequestId()
  },

  markEtaDirty() {
    this.setData({
      etaInfo: null,
      etaDirty: true,
      etaEstimateRequestId: '',
      etaErrorText: ''
    })
  },

  ensureCreateRequestId() {
    if (!this.data.createOrderRequestId) {
      this.setData({
        createOrderRequestId: createRequestId()
      })
    }
  },

  onCategoryChange(event) {
    const index = Number(event.detail.value)
    const category = this.data.categoryList[index]

    if (!category) return

    this.setData({
      categoryPickerIndex: index,
      'form.categoryId': category.categoryId,
      'form.categoryName': category.categoryName
    })

    this.markQuoteDirty()
  },

  onPickupLocationChange(event) {
    const index = Number(event.detail.value)
    const location = this.data.locationList[index]

    if (!location) return

    this.setData({
      pickupLocationPickerIndex: index,
      'form.pickupLocationId': location.locationId,
      'form.pickupLocationName': location.locationName
    })

    this.markQuoteDirty()
  },

  onDeliveryLocationChange(event) {
    const index = Number(event.detail.value)
    const location = this.data.locationList[index]

    if (!location) return

    this.setData({
      deliveryLocationPickerIndex: index,
      'form.deliveryLocationId': location.locationId,
      'form.deliveryLocationName': location.locationName
    })

    this.markQuoteDirty()
  },

  onAddressChange(event) {
    const index = Number(event.detail.value)
    const address = this.data.addressList[index]

    if (!address) return

    this.applyAddress(address, index)
    this.markQuoteDirty()
  },

  applyAddress(address, index) {
    const locationIndex = this.data.locationList.findIndex((item) => {
      return item.locationId === address.locationId
    })

    this.setData({
      addressPickerIndex: index,
      deliveryLocationPickerIndex: locationIndex,
      'form.deliveryLocationId': address.locationId,
      'form.deliveryLocationName': address.locationName || '',
      'form.deliveryAddressDetail': address.addressDetail || '',
      'form.contactName': address.contactName || this.data.form.contactName,
      'form.contactPhone': address.contactPhone || this.data.form.contactPhone
    })
  },

  onInput(event) {
    const field = event.currentTarget.dataset.field

    if (!field) return

    this.setData({
      [`form.${field}`]: event.detail.value
    })

    if (field === 'weightKg') {
      this.markQuoteDirty()
      return
    }

    if (field === 'pickupAddressDetail' || field === 'deliveryAddressDetail') {
      this.markEtaDirty()
    }

    this.clearCreateRequestId()
  },

  onExpectTimeChange(event) {
    const now = new Date()
    const year = now.getFullYear()
    const month = String(now.getMonth() + 1).padStart(2, '0')
    const day = String(now.getDate()).padStart(2, '0')

    this.setData({
      'form.expectDeliveryTime': `${year}-${month}-${day} ${event.detail.value}:00`
    })

    this.markQuoteDirty()
  },

  validateQuoteParams(form) {
    if (!form.categoryId) return '请选择订单分类'
    if (!form.deliveryLocationId) return '请选择送达地点'
    if (!form.expectDeliveryTime) return '请选择期望送达时间'

    const weight = Number(form.weightKg)
    if (!Number.isFinite(weight) || weight < 0) {
      return '请输入正确的重量'
    }

    if (form.expectDeliveryTime) {
      const expectTime = new Date(form.expectDeliveryTime.replace(/-/g, '/')).getTime()
      if (expectTime < Date.now()) {
        return '期望送达时间不能早于当前时间'
      }
    }

    return ''
  },

  buildQuotePayload() {
    const form = this.data.form

    return {
      requestId: this.data.quoteRequestId,
      categoryId: form.categoryId,
      pickupLocationId: form.pickupLocationId || null,
      deliveryLocationId: form.deliveryLocationId,
      weightKg: Number(form.weightKg || 0).toFixed(2),
      expectDeliveryTime: form.expectDeliveryTime || null
    }
  },

  validateEtaParams(form) {
    if (!form.categoryId) return '请选择订单分类'
    if (!form.pickupLocationId) return '请选择取件地点'
    if (!form.deliveryLocationId) return '请选择送达地点'
    if (!form.expectDeliveryTime) return '请选择期望送达时间'

    const weight = Number(form.weightKg)
    if (!Number.isFinite(weight) || weight < 0) {
      return '请输入正确的重量'
    }

    if (form.expectDeliveryTime) {
      const expectTime = new Date(form.expectDeliveryTime.replace(/-/g, '/')).getTime()
      if (expectTime < Date.now()) {
        return '期望送达时间不能早于当前时间'
      }
    }

    return ''
  },

  buildEtaPayload(requestId) {
    const form = this.data.form

    return {
      requestId,
      categoryId: form.categoryId,
      pickupLocationId: form.pickupLocationId,
      deliveryLocationId: form.deliveryLocationId,
      pickupAddressDetail: form.pickupAddressDetail.trim() || null,
      deliveryAddressDetail: form.deliveryAddressDetail.trim() || null,
      weightKg: Number(form.weightKg || 0).toFixed(2),
      expectDeliveryTime: form.expectDeliveryTime || null
    }
  },

  formatDistance(distanceMeters) {
    const distance = Number(distanceMeters || 0)
    if (!distance) return '-'
    if (distance < 1000) return `${distance}m`
    return `${(distance / 1000).toFixed(2)}km`
  },

  formatQuote(quote) {
    if (!quote) return null

    const components = Array.isArray(quote.components) ? quote.components : []

    return {
      ...quote,
      totalAmountText: formatMoney(quote.totalAmount, '-'),
      baseAmountText: formatMoney(quote.baseAmount, '-'),
      weightKgText: quote.weightKg === undefined || quote.weightKg === null ? '-' : `${quote.weightKg}kg`,
      distanceText: this.formatDistance(quote.distanceMeters),
      expiresAtText: formatDateTime(quote.expiresAt),
      createTimeText: formatDateTime(quote.createTime),
      invalid: quote.expired || quote.status === 2 || quote.status === 3 || quote.status === 4,
      components: components.map((item) => ({
        ...item,
        amountText: formatMoney(item.amount, '-')
      }))
    }
  },

  formatEta(eta) {
    if (!eta) return null

    const minText = eta.minMinutes === undefined || eta.minMinutes === null ? '-' : `${eta.minMinutes}分钟`
    const maxText = eta.maxMinutes === undefined || eta.maxMinutes === null ? '-' : `${eta.maxMinutes}分钟`

    return {
      ...eta,
      distanceText: this.formatDistance(eta.distanceMeters),
      pickupMinutesText:
        eta.pickupMinutes === undefined || eta.pickupMinutes === null ? '-' : `${eta.pickupMinutes}分钟`,
      deliveryMinutesText:
        eta.deliveryMinutes === undefined || eta.deliveryMinutes === null ? '-' : `${eta.deliveryMinutes}分钟`,
      estimatedMinutesText:
        eta.estimatedMinutes === undefined || eta.estimatedMinutes === null ? '-' : `${eta.estimatedMinutes}分钟`,
      confidenceText: eta.confidenceLevel || '-',
      rangeText: minText === '-' && maxText === '-' ? '-' : `${minText} - ${maxText}`,
      predictedPickupAtText: formatDateTime(eta.predictedPickupAt),
      predictedDeliveryAtText: formatDateTime(eta.predictedDeliveryAt),
      createTimeText: formatDateTime(eta.createTime)
    }
  },

  applyQuote(quote) {
    const formattedQuote = this.formatQuote(quote)

    this.setData({
      quoteInfo: formattedQuote,
      quoteDirty: false,
      quoteRequestId: '',
      refreshQuoteRequestId: '',
      'form.orderAmount':
        formattedQuote && formattedQuote.totalAmount !== undefined
          ? String(formattedQuote.totalAmount)
          : ''
    })
    this.clearCreateRequestId()
  },

  async handleCreateQuote() {
    if (this.data.quoteLoading || this.data.submitting) return

    const validMessage = this.validateQuoteParams(this.data.form)
    if (validMessage) {
      wx.showToast({
        title: validMessage,
        icon: 'none'
      })
      return
    }

    if (!this.data.quoteRequestId) {
      this.setData({
        quoteRequestId: createRequestId()
      })
    }

    this.setData({
      quoteLoading: true
    })

    try {
      const quote = await pricingService.createPriceQuote(this.buildQuotePayload())
      this.applyQuote(quote)
      wx.showToast({
        title: '价格计算完成',
        icon: 'success'
      })
    } catch (error) {
      console.error('创建报价失败：', error)
    } finally {
      this.setData({
        quoteLoading: false
      })
    }
  },

  async handleRefreshQuote() {
    const quoteId = this.data.quoteInfo && this.data.quoteInfo.id
    if (!quoteId || this.data.quoteRefreshing || this.data.submitting) return

    if (!this.data.refreshQuoteRequestId) {
      this.setData({
        refreshQuoteRequestId: createRequestId()
      })
    }

    this.setData({
      quoteRefreshing: true
    })

    try {
      const quote = await pricingService.refreshPriceQuote(quoteId, {
        requestId: this.data.refreshQuoteRequestId
      })
      this.applyQuote(quote)
      wx.showToast({
        title: '报价已刷新',
        icon: 'success'
      })
    } catch (error) {
      console.error('刷新报价失败：', error)
    } finally {
      this.setData({
        quoteRefreshing: false
      })
    }
  },

  async handleEstimateEta() {
    if (this.data.etaLoading || this.data.submitting) return

    const validMessage = this.validateEtaParams(this.data.form)
    if (validMessage) {
      wx.showToast({
        title: validMessage,
        icon: 'none'
      })
      return
    }

    const requestId = createRequestId()

    this.setData({
      etaLoading: true,
      etaErrorText: '',
      etaEstimateRequestId: requestId
    })

    try {
      const eta = await etaService.estimateEta(this.buildEtaPayload(requestId))
      this.setData({
        etaInfo: this.formatEta(eta),
        etaDirty: false,
        etaErrorText: '',
        etaEstimateRequestId: ''
      })
      wx.showToast({
        title: 'ETA估算完成',
        icon: 'success'
      })
    } catch (error) {
      console.error('ETA估算失败：', error)
      this.setData({
        etaErrorText: 'ETA 估算失败，可继续下单',
        etaEstimateRequestId: ''
      })
    } finally {
      this.setData({
        etaLoading: false
      })
    }
  },

  async handleSubmit() {
    if (this.data.submitting) {
      return
    }

    const validMessage = this.validateForm(this.data.form)
    if (validMessage) {
      wx.showToast({
        title: validMessage,
        icon: 'none'
      })
      return
    }

    const quoteMessage = this.validateQuoteForSubmit()
    if (quoteMessage) {
      wx.showToast({
        title: quoteMessage,
        icon: 'none'
      })
      return
    }

    riskDevice.reportRiskDeviceContext('before_create_order')
    this.ensureCreateRequestId()

    const form = this.data.form
    const quoteInfo = this.data.quoteInfo
    const payload = {
      requestId: this.data.createOrderRequestId,
      priceQuoteId: quoteInfo.id,
      categoryId: form.categoryId,
      pickupLocationId: form.pickupLocationId || null,
      pickupAddressDetail: form.pickupAddressDetail.trim() || null,
      pickupCode: form.pickupCode.trim() || null,
      deliveryLocationId: form.deliveryLocationId,
      deliveryAddressDetail: form.deliveryAddressDetail.trim(),
      contactName: form.contactName.trim(),
      contactPhone: form.contactPhone.trim(),
      itemDescription: form.itemDescription.trim(),
      orderRemark: form.orderRemark.trim() || null,
      weightKg: Number(form.weightKg || 0).toFixed(2),
      orderAmount: Number(quoteInfo.totalAmount),
      expectDeliveryTime: form.expectDeliveryTime || null
    }

    this.setData({
      submitting: true
    })

    try {
      const result = await orderService.createOrder(payload)

      wx.showToast({
        title: '下单成功',
        icon: 'success'
      })

      this.setData({
        createOrderRequestId: ''
      })

      setTimeout(() => {
        wx.redirectTo({
          url: `/pages/order-detail/order-detail?orderId=${result.orderId}`
        })
      }, 600)
    } catch (error) {
      console.error('创建订单失败：', error)
    } finally {
      this.setData({
        submitting: false
      })
    }
  },

  validateForm(form) {
    if (!form.categoryId) return '请选择订单分类'
    if (!form.deliveryLocationId) return '请选择送达地点'
    if (!form.deliveryAddressDetail || !form.deliveryAddressDetail.trim()) {
      return '请输入送达详细地址'
    }
    if (form.deliveryAddressDetail.trim().length > 255) {
      return '送达地址不能超过255字'
    }
    if (!form.contactName || !form.contactName.trim()) return '请输入联系人'
    if (form.contactName.trim().length > 32) return '联系人不能超过32字'
    if (!/^1[3-9]\d{9}$/.test((form.contactPhone || '').trim())) {
      return '手机号格式不正确'
    }
    if (!form.itemDescription || !form.itemDescription.trim()) return '请输入物品描述'

    const weight = Number(form.weightKg)
    if (!Number.isFinite(weight) || weight < 0) return '请输入正确的重量'
    if (form.pickupAddressDetail && form.pickupAddressDetail.length > 255) {
      return '取件地址不能超过255字'
    }
    if (form.pickupCode && form.pickupCode.length > 255) {
      return '取件码不能超过255字'
    }
    if (form.itemDescription && form.itemDescription.length > 255) {
      return '物品描述不能超过255字'
    }
    if (form.orderRemark && form.orderRemark.length > 500) {
      return '订单备注不能超过500字'
    }
    if (form.expectDeliveryTime) {
      const expectTime = new Date(form.expectDeliveryTime.replace(/-/g, '/')).getTime()
      if (expectTime < Date.now()) {
        return '期望送达时间不能早于当前时间'
      }
    }

    return ''
  },

  validateQuoteForSubmit() {
    const quoteInfo = this.data.quoteInfo

    if (this.data.quoteDirty || !quoteInfo || !quoteInfo.id) {
      return '请先计算价格'
    }

    if (quoteInfo.expired || quoteInfo.status === 2) {
      return '报价已过期，请刷新报价'
    }

    if (quoteInfo.status !== 1) {
      return '当前报价不可用于下单，请重新计算价格'
    }

    return ''
  }
})
