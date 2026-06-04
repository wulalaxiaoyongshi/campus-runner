/**
 * 公告中心页面。
 *
 * 功能：
 * 1. 查询已发布公告列表。
 * 2. 支持公告类型筛选。
 * 3. 支持下拉刷新。
 * 4. 支持上拉加载更多。
 * 5. 点击公告进入详情页。
 */

const noticeService = require('../../services/notice')

const NOTICE_TYPE_TABS = [
  { label: '全部', value: '' },
  { label: '普通公告', value: 1 },
  { label: '系统通知', value: 2 },
  { label: '规则说明', value: 3 },
  { label: '活动公告', value: 4 }
]

const NOTICE_TYPE_MAP = {
  1: '普通公告',
  2: '系统通知',
  3: '规则说明',
  4: '活动公告'
}

Page({
  data: {
    loading: false,
    loaded: false,

    pageNo: 1,
    pageSize: 10,
    total: 0,

    noticeType: '',
    typeTabs: NOTICE_TYPE_TABS,

    noticeList: [],
    hasMore: true
  },

  onLoad() {
    this.refreshNoticeList()
  },

  onPullDownRefresh() {
    this.refreshNoticeList().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  onReachBottom() {
    this.loadMoreNotices()
  },

  /**
   * 刷新公告列表。
   */
  async refreshNoticeList() {
    this.setData({
      pageNo: 1,
      total: 0,
      noticeList: [],
      hasMore: true
    })

    await this.loadNoticeList(true)
  },

  /**
   * 加载更多公告。
   */
  async loadMoreNotices() {
    if (this.data.loading || !this.data.hasMore) {
      return
    }

    this.setData({
      pageNo: this.data.pageNo + 1
    })

    await this.loadNoticeList(false)
  },

  /**
   * 加载公告列表。
   *
   * @param {boolean} reset 是否刷新
   */
  async loadNoticeList(reset) {
    this.setData({
      loading: true
    })

    try {
      const params = {
        pageNo: this.data.pageNo,
        pageSize: this.data.pageSize
      }

      if (this.data.noticeType !== '') {
        params.noticeType = this.data.noticeType
      }

      const pageResult = await noticeService.getNoticePage(params)

      const records = Array.isArray(pageResult && pageResult.records)
        ? pageResult.records
        : []

      const total = Number((pageResult && pageResult.total) || 0)

      const formattedRecords = records.map((item) => {
        return this.formatNoticeItem(item)
      })

      const nextList = reset
        ? formattedRecords
        : this.data.noticeList.concat(formattedRecords)

      this.setData({
        loaded: true,
        total,
        noticeList: nextList,
        hasMore: nextList.length < total
      })
    } catch (error) {
      console.error('加载公告列表失败：', error)

      wx.showToast({
        title: '公告加载失败',
        icon: 'none'
      })

      this.setData({
        loaded: true
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  /**
   * 切换公告类型。
   */
  handleTypeChange(event) {
    const value = event.currentTarget.dataset.value

    this.setData({
      noticeType: value
    })

    this.refreshNoticeList()
  },

  /**
   * 格式化公告列表项。
   */
  formatNoticeItem(item) {
    const content = item.noticeContent || ''

    return {
      ...item,
      typeName: NOTICE_TYPE_MAP[item.noticeType] || '公告',
      publishTimeText: this.formatDateTime(item.publishTime),
      contentPreview: this.getContentPreview(content),
      topText: item.topFlag === 1 ? '置顶' : ''
    }
  },

  /**
   * 生成内容预览。
   */
  getContentPreview(content) {
    if (!content) {
      return '暂无公告内容'
    }

    const text = String(content).replace(/\s+/g, ' ').trim()

    if (text.length <= 60) {
      return text
    }

    return `${text.slice(0, 60)}...`
  },

  /**
   * 格式化时间。
   */
  formatDateTime(value) {
    if (!value) {
      return ''
    }

    return String(value).replace(/-/g, '/').slice(0, 16)
  },

  /**
   * 跳转公告详情。
   */
  goNoticeDetail(event) {
    const noticeId = event.currentTarget.dataset.id

    if (!noticeId) {
      wx.showToast({
        title: '公告ID为空',
        icon: 'none'
      })
      return
    }

    wx.navigateTo({
      url: `/pages/notice-detail/notice-detail?noticeId=${noticeId}`
    })
  },

  /**
   * 重新加载。
   */
  handleRetry() {
    this.refreshNoticeList()
  }
})