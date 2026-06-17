const auth = require('../../utils/auth')
const walletService = require('../../services/wallet')
const withdrawService = require('../../services/withdraw')
const { createRequestId } = require('../../utils/request-id')
const { formatMoney } = require('../../utils/format')
const {
  WITHDRAW_ACCOUNT_TYPE_OPTIONS,
  getWithdrawAccountTypeText
} = require('../../constants/withdraw')

const PARAM_ERROR_CODE = 10001
const REQUEST_BODY_ERROR_CODE = 10002

Page({
  data: {
    loadingWallet: false,
    submitting: false,
    wallet: null,
    availableBalanceText: '¥0.00',
    amountHint: '当前环境单笔提现提示：¥10.00 - ¥100.00，最终以服务端校验为准',

    accountTypeOptions: WITHDRAW_ACCOUNT_TYPE_OPTIONS,
    accountTypeRange: WITHDRAW_ACCOUNT_TYPE_OPTIONS.map((item) => item.label),
    accountTypeIndex: 0,
    form: {
      withdrawAmount: '',
      withdrawAccountType: WITHDRAW_ACCOUNT_TYPE_OPTIONS[0].value,
      accountName: '',
      accountNo: ''
    },
    withdrawRequestId: ''
  },

  onLoad() {
    if (!auth.requireLogin()) return

    this.loadWallet()
  },

  async loadWallet() {
    this.setData({
      loadingWallet: true
    })

    try {
      const wallet = await walletService.getMyWallet()
      this.setData({
        wallet,
        availableBalanceText: formatMoney(wallet && wallet.availableBalance)
      })
    } catch (error) {
      console.error('加载钱包余额失败：', error)
    } finally {
      this.setData({
        loadingWallet: false
      })
    }
  },

  normalizeAmount(value) {
    const text = String(value || '').trim()
    if (!text) return ''

    const normalized = text.replace(/[^\d.]/g, '')
    const parts = normalized.split('.')
    const integer = parts[0] || ''
    const decimal = parts.length > 1 ? parts.slice(1).join('').slice(0, 2) : ''

    return parts.length > 1 ? `${integer}.${decimal}` : integer
  },

  ensureWithdrawRequestId() {
    if (!this.data.withdrawRequestId) {
      this.setData({
        withdrawRequestId: createRequestId()
      })
    }

    return this.data.withdrawRequestId
  },

  onAmountInput(event) {
    this.setData({
      'form.withdrawAmount': this.normalizeAmount(event.detail.value),
      withdrawRequestId: ''
    })
  },

  onAccountTypeChange(event) {
    const index = Number(event.detail.value)
    const option = this.data.accountTypeOptions[index]
    if (!option) return

    this.setData({
      accountTypeIndex: index,
      'form.withdrawAccountType': option.value,
      withdrawRequestId: ''
    })
  },

  onAccountNameInput(event) {
    this.setData({
      'form.accountName': event.detail.value,
      withdrawRequestId: ''
    })
  },

  onAccountNoInput(event) {
    this.setData({
      'form.accountNo': event.detail.value,
      withdrawRequestId: ''
    })
  },

  validateForm() {
    const form = this.data.form
    const amount = Number(form.withdrawAmount)
    const availableBalance = Number((this.data.wallet && this.data.wallet.availableBalance) || 0)

    if (!form.withdrawAmount || !Number.isFinite(amount) || amount <= 0) {
      wx.showToast({
        title: '请输入有效提现金额',
        icon: 'none'
      })
      return false
    }

    if (amount > availableBalance) {
      wx.showToast({
        title: '提现金额不能超过可用余额',
        icon: 'none'
      })
      return false
    }

    if (!form.withdrawAccountType) {
      wx.showToast({
        title: '请选择收款账户类型',
        icon: 'none'
      })
      return false
    }

    if (form.withdrawAccountType !== 1) {
      if (!String(form.accountName || '').trim()) {
        wx.showToast({
          title: '请输入收款人姓名',
          icon: 'none'
        })
        return false
      }

      if (!String(form.accountNo || '').trim()) {
        wx.showToast({
          title: '请输入收款账号',
          icon: 'none'
        })
        return false
      }
    }

    if (String(form.accountName || '').length > 64) {
      wx.showToast({
        title: '收款人姓名不能超过64位',
        icon: 'none'
      })
      return false
    }

    if (String(form.accountNo || '').length > 128) {
      wx.showToast({
        title: '收款账号不能超过128位',
        icon: 'none'
      })
      return false
    }

    return true
  },

  buildPayload() {
    const form = this.data.form

    return {
      requestId: this.data.withdrawRequestId,
      withdrawAmount: Number(form.withdrawAmount).toFixed(2),
      withdrawAccountType: form.withdrawAccountType,
      accountName: String(form.accountName || '').trim() || null,
      accountNo: String(form.accountNo || '').trim() || null
    }
  },

  handleSubmit() {
    if (this.data.submitting) return
    if (!this.validateForm()) return

    this.ensureWithdrawRequestId()

    const form = this.data.form
    const accountTypeText = getWithdrawAccountTypeText(form.withdrawAccountType)

    wx.showModal({
      title: '确认提现',
      content: `确认申请提现 ${formatMoney(form.withdrawAmount)} 到${accountTypeText}？提交后将冻结对应可用余额，审核结果以平台处理为准。`,
      confirmText: '提交申请',
      success: async (result) => {
        if (!result.confirm) {
          this.setData({
            withdrawRequestId: ''
          })
          return
        }

        await this.submitWithdraw()
      }
    })
  },

  async submitWithdraw() {
    if (this.data.submitting) return

    this.ensureWithdrawRequestId()

    this.setData({
      submitting: true
    })

    try {
      await withdrawService.applyWithdraw(this.buildPayload())

      this.setData({
        withdrawRequestId: ''
      })

      wx.showModal({
        title: '提现申请已提交',
        content: '提现申请已进入平台审核，资金到账状态以服务端记录为准。',
        showCancel: false,
        success: () => {
          wx.redirectTo({
            url: '/pages/withdraw-list/withdraw-list'
          })
        }
      })

    } catch (error) {
      console.error('提交提现申请失败：', error)

      if (error && (error.code === PARAM_ERROR_CODE || error.code === REQUEST_BODY_ERROR_CODE)) {
        this.setData({
          withdrawRequestId: ''
        })
      }
    } finally {
      this.setData({
        submitting: false
      })
      this.loadWallet()
    }
  }
})
