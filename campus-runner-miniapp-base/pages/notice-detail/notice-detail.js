/**
 * 公告详情页面。
 *
 * 功能：
 * 1. 根据 noticeId 查询公告详情。
 * 2. 展示公告标题、类型、发布时间和正文。
 */

const noticeService = require('../../services/notice')

const NOTICE_TYPE_MAP = {
  1: '普通公告',
  2: '系统通知',
  3: '规则说明',
  4: '活动公告'
}

Page({
  data: {
    noticeId: null,
    loading: false,
    loaded: false,
    notice: null
  },

  onLoad(options) {
    const noticeId = options.noticeId

    if (!noticeId) {
      wx.showToast({
        title: '公告ID为空',
        icon: 'none'
      })

      this.setData({
        loaded: true
      })

      return
    }

    this.setData({
      noticeId
    })

    this.loadNoticeDetail()
  },

  /**
   * 加载公告详情。
   */
  async loadNoticeDetail() {
    if (!this.data.noticeId) {
      return
    }

    this.setData({
      loading: true
    })

    try {
      const notice = await noticeService.getNoticeDetail(this.data.noticeId)

      this.setData({
        loaded: true,
        notice: this.formatNoticeDetail(notice)
      })
    } catch (error) {
      console.error('加载公告详情失败：', error)

      wx.showToast({
        title: '公告加载失败',
        icon: 'none'
      })

      this.setData({
        loaded: true,
        notice: null
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  /**
   * 格式化公告详情。
   */
  formatNoticeDetail(notice) {
    if (!notice) {
      return null
    }

    return {
      ...notice,
      typeName: NOTICE_TYPE_MAP[notice.noticeType] || '公告',
      publishTimeText: this.formatDateTime(notice.publishTime),
      contentText: notice.noticeContent || ''
    }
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
   * 重新加载。
   */
  handleRetry() {
    this.loadNoticeDetail()
  },

  /**
   * 返回上一页。
   */
  handleBack() {
    wx.navigateBack({
      delta: 1,
      fail() {
        wx.switchTab({
          url: '/pages/index/index'
        })
      }
    })
  }
})