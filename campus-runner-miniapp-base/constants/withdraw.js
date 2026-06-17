const WITHDRAW_STATUS = {
  PENDING: 0,
  PROCESSING: 1,
  SUCCESS: 2,
  REJECTED: 3,
  CANCELED: 4,
  TRANSFER_FAILED: 5
}

const WITHDRAW_STATUS_TABS = [
  { label: '全部', value: '' },
  { label: '待审核', value: WITHDRAW_STATUS.PENDING },
  { label: '处理中', value: WITHDRAW_STATUS.PROCESSING },
  { label: '成功', value: WITHDRAW_STATUS.SUCCESS },
  { label: '已拒绝', value: WITHDRAW_STATUS.REJECTED },
  { label: '失败', value: WITHDRAW_STATUS.TRANSFER_FAILED }
]

const WITHDRAW_STATUS_MAP = {
  0: '待审核',
  1: '处理中',
  2: '提现成功',
  3: '审核拒绝',
  4: '已取消',
  5: '打款失败'
}

const WITHDRAW_ACCOUNT_TYPE_OPTIONS = [
  { label: '线下人工', value: 1 },
  { label: '微信零钱', value: 2 },
  { label: '支付宝', value: 3 },
  { label: '银行卡', value: 4 }
]

const WITHDRAW_ACCOUNT_TYPE_MAP = {
  1: '线下人工',
  2: '微信零钱',
  3: '支付宝',
  4: '银行卡'
}

function getWithdrawStatusText(item) {
  if (!item) return '-'
  return item.withdrawStatusText || WITHDRAW_STATUS_MAP[item.withdrawStatus] || '-'
}

function getWithdrawStatusClass(item) {
  const status = item && item.withdrawStatus
  if (status === WITHDRAW_STATUS.SUCCESS) return 'status-success'
  if (status === WITHDRAW_STATUS.REJECTED || status === WITHDRAW_STATUS.TRANSFER_FAILED) {
    return 'status-danger'
  }
  if (status === WITHDRAW_STATUS.PENDING || status === WITHDRAW_STATUS.PROCESSING) {
    return 'status-warning'
  }
  return 'status-muted'
}

function getWithdrawAccountTypeText(value) {
  return WITHDRAW_ACCOUNT_TYPE_MAP[value] || '-'
}

module.exports = {
  WITHDRAW_STATUS,
  WITHDRAW_STATUS_TABS,
  WITHDRAW_ACCOUNT_TYPE_OPTIONS,
  getWithdrawStatusText,
  getWithdrawStatusClass,
  getWithdrawAccountTypeText
}
