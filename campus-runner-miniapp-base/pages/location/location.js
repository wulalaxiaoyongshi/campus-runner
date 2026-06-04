/**
 * 校园地点字典页面。
 *
 * 功能：
 * 1. 查询启用地点字典。
 * 2. 按地点类型分组。
 * 3. 支持父子地点层级展示。
 * 4. 支持下拉刷新。
 */

const locationService = require('../../services/location')

const LOCATION_TYPE_MAP = {
  1: '快递站',
  2: '宿舍楼',
  3: '教学楼',
  4: '食堂',
  5: '公共区域'
}

Page({
  data: {
    loading: false,
    loaded: false,
    locationList: [],
    groupedList: []
  },

  onLoad() {
    this.loadLocations()
  },

  onPullDownRefresh() {
    this.loadLocations().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  /**
   * 加载地点字典。
   */
  async loadLocations() {
    this.setData({
      loading: true
    })

    try {
      const list = await locationService.getLocationList()
      const safeList = Array.isArray(list) ? list : []

      this.setData({
        loaded: true,
        locationList: safeList,
        groupedList: this.buildGroupedList(safeList)
      })
    } catch (error) {
      console.error('加载校园地点字典失败：', error)

      wx.showToast({
        title: '地点加载失败',
        icon: 'none'
      })

      this.setData({
        loaded: true,
        locationList: [],
        groupedList: []
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  /**
   * 按地点类型分组，并把父子结构转换成可展示的扁平层级。
   *
   * 后端返回结构示例：
   * {
   *   locationId,
   *   locationCode,
   *   locationName,
   *   locationType,
   *   parentId,
   *   addressDetail,
   *   openTime,
   *   closeTime,
   *   sortNo
   * }
   */
  buildGroupedList(list) {
    const nodeMap = {}
    const childrenMap = {}
    const rootList = []

    list.forEach((item) => {
      const node = {
        ...item,
        typeName: LOCATION_TYPE_MAP[item.locationType] || '其他',
        parentId: item.parentId || 0,
        children: []
      }

      nodeMap[item.locationId] = node
    })

    list.forEach((item) => {
      const node = nodeMap[item.locationId]
      const parentId = node.parentId || 0

      if (parentId !== 0 && nodeMap[parentId]) {
        if (!childrenMap[parentId]) {
          childrenMap[parentId] = []
        }

        childrenMap[parentId].push(node)
      } else {
        rootList.push(node)
      }
    })

    Object.keys(childrenMap).forEach((parentId) => {
      childrenMap[parentId].sort(this.compareLocation)
      nodeMap[parentId].children = childrenMap[parentId]
    })

    rootList.sort(this.compareLocation)

    const groupMap = {}

    rootList.forEach((root) => {
      const type = root.locationType || 0

      if (!groupMap[type]) {
        groupMap[type] = {
          type,
          typeName: LOCATION_TYPE_MAP[type] || '其他',
          rows: []
        }
      }

      this.flattenLocationTree(root, 0, groupMap[type].rows)
    })

    return Object.keys(groupMap)
      .sort((a, b) => Number(a) - Number(b))
      .map((type) => groupMap[type])
  },

  /**
   * 地点排序。
   */
  compareLocation(a, b) {
    const sortA = a.sortNo || 0
    const sortB = b.sortNo || 0

    if (sortA !== sortB) {
      return sortA - sortB
    }

    return (a.locationId || 0) - (b.locationId || 0)
  },

  /**
   * 将树结构压平成页面展示行。
   */
  flattenLocationTree(node, level, rows) {
    rows.push({
      ...node,
      level,
      indentStyle: `padding-left: ${level * 32}rpx;`
    })

    const children = Array.isArray(node.children) ? node.children : []

    children.forEach((child) => {
      this.flattenLocationTree(child, level + 1, rows)
    })
  },

  /**
   * 重新加载。
   */
  handleRetry() {
    this.loadLocations()
  }
})