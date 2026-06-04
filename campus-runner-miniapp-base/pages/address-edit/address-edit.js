/**
 * 地址新增 / 编辑页面。
 *
 * 功能：
 * 1. 新增地址。
 * 2. 修改地址。
 * 3. 加载校园地点列表。
 * 4. 使用 picker 选择校园地点。
 */

const auth = require('../../utils/auth')
const addressService = require('../../services/address')
const locationService = require('../../services/location')

const EDIT_ADDRESS_CACHE_KEY = 'CAMPUS_RUNNER_EDIT_ADDRESS'

Page({
  data: {
    mode: 'create',
    addressId: null,
    submitting: false,

    form: {
      contactName: '',
      contactPhone: '',
      locationId: null,
      locationName: '',
      addressDetail: '',
      defaultFlag: 0
    },

    locationLoading: false,
    locationList: [],
    locationPickerRange: [],
    locationPickerIndex: -1
  },

  onLoad(options) {
    if (!auth.requireLogin()) {
      return
    }

    const mode = options.mode === 'edit' ? 'edit' : 'create'
    const addressId = options.addressId ? Number(options.addressId) : null

    this.setData({
      mode,
      addressId
    })

    if (mode === 'edit') {
      this.initEditForm()
      wx.setNavigationBarTitle({
        title: '编辑地址'
      })
    } else {
      wx.setNavigationBarTitle({
        title: '新增地址'
      })
    }

    this.loadLocations()
  },

  /**
   * 初始化编辑表单。
   */
  initEditForm() {
    const address = wx.getStorageSync(EDIT_ADDRESS_CACHE_KEY)

    if (!address || !address.addressId) {
      wx.showToast({
        title: '编辑数据不存在',
        icon: 'none'
      })

      setTimeout(() => {
        wx.navigateBack()
      }, 800)

      return
    }

    this.setData({
      form: {
        contactName: address.contactName || '',
        contactPhone: address.contactPhone || '',
        locationId: address.locationId || null,
        locationName: address.locationName || '',
        addressDetail: address.addressDetail || '',
        defaultFlag: address.defaultFlag || 0
      }
    })
  },

  /**
   * 加载校园地点。
   */
  async loadLocations() {
    this.setData({
      locationLoading: true
    })

    try {
      const list = await locationService.getLocationList()
      const safeList = Array.isArray(list) ? list : []

      const flatList = this.flattenLocationList(safeList)

      const pickerIndex = flatList.findIndex((item) => {
        return item.locationId === this.data.form.locationId
      })

      this.setData({
        locationList: flatList,
        locationPickerRange: flatList.map((item) => item.displayName),
        locationPickerIndex: pickerIndex
      })
    } catch (error) {
      console.error('加载地点列表失败：', error)

      wx.showToast({
        title: '地点加载失败',
        icon: 'none'
      })
    } finally {
      this.setData({
        locationLoading: false
      })
    }
  },

  /**
   * 把地点列表转换为 picker 可用的一维数组。
   *
   * 后端可能返回平铺结构，也可能返回带 parentId 的结构。
   * 这里统一按类型和 sortNo 排序。
   */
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

        const sortA = a.sortNo || 0
        const sortB = b.sortNo || 0

        if (sortA !== sortB) {
          return sortA - sortB
        }

        return (a.locationId || 0) - (b.locationId || 0)
      })
  },

  /**
   * 输入联系人姓名。
   */
  onContactNameInput(event) {
    this.setData({
      'form.contactName': event.detail.value
    })
  },

  /**
   * 输入联系人手机号。
   */
  onContactPhoneInput(event) {
    this.setData({
      'form.contactPhone': event.detail.value
    })
  },

  /**
   * 选择校园地点。
   */
  onLocationChange(event) {
    const index = Number(event.detail.value)
    const location = this.data.locationList[index]

    if (!location) {
      return
    }

    this.setData({
      locationPickerIndex: index,
      'form.locationId': location.locationId,
      'form.locationName': location.locationName
    })
  },

  /**
   * 输入详细地址。
   */
  onAddressDetailInput(event) {
    this.setData({
      'form.addressDetail': event.detail.value
    })
  },

  /**
   * 是否默认地址切换。
   */
  onDefaultChange(event) {
    this.setData({
      'form.defaultFlag': event.detail.value ? 1 : 0
    })
  },

  /**
   * 提交表单。
   */
  async handleSubmit() {
    if (this.data.submitting) {
      return
    }

    const form = this.data.form

    const validMessage = this.validateForm(form)

    if (validMessage) {
      wx.showToast({
        title: validMessage,
        icon: 'none'
      })
      return
    }

    const payload = {
      contactName: form.contactName.trim(),
      contactPhone: form.contactPhone.trim(),
      locationId: form.locationId,
      addressDetail: form.addressDetail.trim(),
      defaultFlag: form.defaultFlag
    }

    this.setData({
      submitting: true
    })

    try {
      if (this.data.mode === 'edit') {
        await addressService.updateAddress(this.data.addressId, payload)
      } else {
        await addressService.createAddress(payload)
      }

      wx.showToast({
        title: this.data.mode === 'edit' ? '修改成功' : '新增成功',
        icon: 'success'
      })

      wx.removeStorageSync(EDIT_ADDRESS_CACHE_KEY)

      setTimeout(() => {
        wx.navigateBack()
      }, 600)
    } catch (error) {
      console.error('保存地址失败：', error)
    } finally {
      this.setData({
        submitting: false
      })
    }
  },

  /**
   * 表单校验。
   */
  validateForm(form) {
    if (!form.contactName || !form.contactName.trim()) {
      return '请输入联系人姓名'
    }

    if (form.contactName.trim().length > 32) {
      return '联系人姓名不能超过32位'
    }

    if (!form.contactPhone || !form.contactPhone.trim()) {
      return '请输入联系人手机号'
    }

    if (!/^1[3-9]\d{9}$/.test(form.contactPhone.trim())) {
      return '手机号格式不正确'
    }

    if (!form.locationId) {
      return '请选择校园地点'
    }

    if (!form.addressDetail || !form.addressDetail.trim()) {
      return '请输入详细地址'
    }

    if (form.addressDetail.trim().length > 255) {
      return '详细地址不能超过255位'
    }

    return ''
  }
})