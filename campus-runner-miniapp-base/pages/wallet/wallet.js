const auth = require('../../utils/auth')
const walletService = require('../../services/wallet')
const { formatMoney, formatDateTime } = require('../../utils/format')
const {
  getWalletStatusText,
  getWalletStatusClass
} = require('../../constants/wallet')

Page({
  data: {
    loading: false,
    loaded: false,
    loadError: false,
    wallet: null
  },

  onShow() {
    if (!auth.requireLogin()) return

    this.loadWallet()
  },

  onPullDownRefresh() {
    this.loadWallet().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadWallet() {
    if (this.data.loading) return

    this.setData({
      loading: true,
      loadError: false
    })

    try {
      const wallet = await walletService.getMyWallet()

      this.setData({
        loaded: true,
        wallet: this.formatWallet(wallet),
        loadError: false
      })
    } catch (error) {
      console.error('加载钱包失败：', error)
      this.setData({
        loaded: true,
        loadError: true,
        wallet: null
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  formatWallet(wallet) {
    if (!wallet) return null

    return {
      ...wallet,
      availableBalanceText: formatMoney(wallet.availableBalance),
      frozenBalanceText: formatMoney(wallet.frozenBalance),
      totalIncomeText: formatMoney(wallet.totalIncome),
      totalWithdrawText: formatMoney(wallet.totalWithdraw),
      statusText: getWalletStatusText(wallet),
      statusClass: getWalletStatusClass(wallet),
      updateTimeText: formatDateTime(wallet.updateTime)
    }
  },

  goFlows() {
    wx.navigateTo({
      url: '/pages/wallet-flows/wallet-flows'
    })
  },

  goWithdraws() {
    wx.navigateTo({
      url: '/pages/withdraw-list/withdraw-list'
    })
  },

  goWithdrawApply() {
    wx.navigateTo({
      url: '/pages/withdraw-apply/withdraw-apply'
    })
  },

  goMessages() {
    wx.navigateTo({
      url: '/pages/message-center/message-center'
    })
  },

  handleRetry() {
    this.loadWallet()
  }
})
