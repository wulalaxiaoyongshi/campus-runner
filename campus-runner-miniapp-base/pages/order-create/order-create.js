/**
 * 创建订单页面。
 */

const auth = require('../../utils/auth')
const categoryService = require('../../services/category')
const locationService = require('../../services/location')
const addressService = require('../../services/address')
const orderService = require('../../services/order')
const storage = require('../../utils/storage')
const { createRequestId } = require('../../utils/request-id')

Page({
  data: {
    loading: false,
    submitting: false,
    createOrderRequestId: '',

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
      expectDeliveryTime: ''
    }
  },

  onLoad(options) {
    if (!auth.requireLogin()) {
      return
    }

    this.initUserContact()
    this.loadFormOptions(options)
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
          'form.categoryName': category.categoryName,
          'form.orderAmount': category.minFee ? String(category.minFee) : ''
        })
      }

      const defaultAddressIndex = addressList.findIndex((item) => item.defaultFlag === 1)
      if (defaultAddressIndex >= 0) {
        this.applyAddress(addressList[defaultAddressIndex], defaultAddressIndex)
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
    const minFee = Number(category.minFee || 0).toFixed(2)
    const maxFee = Number(category.maxFee || 0).toFixed(2)
    return `${category.categoryName} ¥${minFee}-${maxFee}`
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
      'form.categoryName': category.categoryName,
      'form.orderAmount': category.minFee ? String(category.minFee) : this.data.form.orderAmount
    })

    this.clearCreateRequestId()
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

    this.clearCreateRequestId()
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

    this.clearCreateRequestId()
  },

  onAddressChange(event) {
    const index = Number(event.detail.value)
    const address = this.data.addressList[index]

    if (!address) return

    this.applyAddress(address, index)
    this.clearCreateRequestId()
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

    this.clearCreateRequestId()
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

    this.ensureCreateRequestId()

    const form = this.data.form
    const payload = {
      requestId: this.data.createOrderRequestId,
      categoryId: form.categoryId,
      pickupLocationId: form.pickupLocationId || null,
      pickupAddressDetail: form.pickupAddressDetail.trim() || null,
      pickupCode: form.pickupCode.trim() || null,
      deliveryLocationId: form.deliveryLocationId,
      deliveryAddressDetail: form.deliveryAddressDetail.trim(),
      contactName: form.contactName.trim(),
      contactPhone: form.contactPhone.trim(),
      itemDescription: form.itemDescription.trim() || null,
      orderRemark: form.orderRemark.trim() || null,
      orderAmount: Number(form.orderAmount),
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
      return '送达地址不能超过255位'
    }
    if (!form.contactName || !form.contactName.trim()) return '请输入联系人'
    if (form.contactName.trim().length > 32) return '联系人不能超过32位'
    if (!/^1[3-9]\d{9}$/.test((form.contactPhone || '').trim())) {
      return '手机号格式不正确'
    }
    const amount = Number(form.orderAmount)
    if (!Number.isFinite(amount) || amount <= 0) return '请输入大于0的订单金额'
    if (form.pickupAddressDetail && form.pickupAddressDetail.length > 255) {
      return '取件地址不能超过255位'
    }
    if (form.pickupCode && form.pickupCode.length > 255) {
      return '取件码不能超过255位'
    }
    if (form.itemDescription && form.itemDescription.length > 255) {
      return '物品描述不能超过255位'
    }
    if (form.orderRemark && form.orderRemark.length > 500) {
      return '订单备注不能超过500位'
    }
    if (form.expectDeliveryTime) {
      const expectTime = new Date(form.expectDeliveryTime.replace(/-/g, '/')).getTime()
      if (expectTime < Date.now()) {
        return '期望送达时间不能早于当前时间'
      }
    }

    return ''
  }
})
