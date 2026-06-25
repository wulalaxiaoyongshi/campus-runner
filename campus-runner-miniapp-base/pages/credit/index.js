const auth = require('../../utils/auth')
const reviewCreditService = require('../../services/review-credit')
const { formatDateTime } = require('../../utils/format')
const { formatCreditRecord, formatScore } = require('../../constants/review-credit')

Page({
  data: {
    loading: false,
    loaded: false,
    loadError: false,
    profile: null
  },

  onLoad() {
    if (!auth.requireLogin()) return
    this.loadProfile()
  },

  onPullDownRefresh() {
    this.loadProfile().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadProfile() {
    if (this.data.loading) return

    this.setData({
      loading: true,
      loadError: false
    })

    try {
      const profile = await reviewCreditService.getMyCreditProfile()
      this.setData({
        loaded: true,
        profile: this.formatProfile(profile)
      })
    } catch (error) {
      console.error('加载信用档案失败：', error)
      this.setData({
        loaded: true,
        loadError: true,
        profile: null
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  formatProfile(profile) {
    if (!profile) return null

    const levelRules = Array.isArray(profile.levelRules) ? profile.levelRules : []
    const recentRecords = Array.isArray(profile.recentRecords) ? profile.recentRecords : []
    const maxScore = levelRules.reduce((max, item) => {
      const score = Number(item.maxScore)
      return Number.isFinite(score) && score > max ? score : max
    }, 100)
    const creditScore = Number(profile.creditScore || 0)
    const scorePercent = Math.max(6, Math.min(100, Math.round((creditScore / maxScore) * 100)))

    return {
      ...profile,
      creditScoreText: formatScore(profile.creditScore),
      scorePercent,
      accountStatusTextDisplay: profile.accountStatusText || '-',
      updateTimeText: formatDateTime(profile.updateTime),
      recentRecords: recentRecords.map((item) => formatCreditRecord(item)),
      levelRules: levelRules.map((item) => ({
        ...item,
        scoreRangeText: `${formatScore(item.minScore)}-${formatScore(item.maxScore)}`
      }))
    }
  },

  goRecords() {
    wx.navigateTo({
      url: '/pages/credit/records'
    })
  },

  handleRetry() {
    this.loadProfile()
  }
})
