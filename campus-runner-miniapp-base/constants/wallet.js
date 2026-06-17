const WALLET_ACCOUNT_STATUS = {
  DISABLED: 0,
  NORMAL: 1,
  FROZEN: 2
}

const WALLET_FLOW_TYPE_OPTIONS = [
  { label: '全部', value: '' },
  { label: '订单收入', value: 1 },
  { label: '提现冻结', value: 2 },
  { label: '提现成功', value: 3 },
  { label: '提现退回', value: 4 },
  { label: '退款', value: 5 },
  { label: '人工调整', value: 6 },
  { label: '平台处罚', value: 7 }
]

const WALLET_FLOW_TYPE_MAP = {
  1: '订单收入',
  2: '提现冻结',
  3: '提现成功',
  4: '提现退回',
  5: '退款',
  6: '人工调整',
  7: '平台处罚'
}

const WALLET_FLOW_DIRECTION = {
  INCOME: 1,
  EXPENSE: 2,
  FREEZE: 3,
  UNFREEZE: 4
}

const WALLET_FLOW_DIRECTION_MAP = {
  1: '收入',
  2: '支出',
  3: '冻结',
  4: '解冻'
}

const WALLET_FLOW_STATUS_MAP = {
  0: '失败',
  1: '成功'
}

function getWalletStatusText(wallet) {
  if (!wallet) return '-'
  if (wallet.accountStatusText) return wallet.accountStatusText
  if (wallet.accountStatus === WALLET_ACCOUNT_STATUS.DISABLED) return '禁用'
  if (wallet.accountStatus === WALLET_ACCOUNT_STATUS.NORMAL) return '正常'
  if (wallet.accountStatus === WALLET_ACCOUNT_STATUS.FROZEN) return '冻结'
  return '-'
}

function getWalletStatusClass(wallet) {
  if (!wallet) return 'status-muted'
  if (wallet.accountStatus === WALLET_ACCOUNT_STATUS.NORMAL) return 'status-success'
  if (wallet.accountStatus === WALLET_ACCOUNT_STATUS.FROZEN) return 'status-warning'
  return 'status-muted'
}

function getFlowTypeText(flow) {
  if (!flow) return '-'
  return flow.flowTypeText || WALLET_FLOW_TYPE_MAP[flow.flowType] || '-'
}

function getFlowDirectionText(flow) {
  if (!flow) return '-'
  return flow.directionText || WALLET_FLOW_DIRECTION_MAP[flow.direction] || '-'
}

function getFlowStatusText(flow) {
  if (!flow) return '-'
  return flow.flowStatusText || WALLET_FLOW_STATUS_MAP[flow.flowStatus] || '-'
}

function getFlowDirectionClass(flow) {
  const direction = flow && flow.direction
  if (direction === WALLET_FLOW_DIRECTION.INCOME) return 'direction-income'
  if (direction === WALLET_FLOW_DIRECTION.EXPENSE) return 'direction-expense'
  if (direction === WALLET_FLOW_DIRECTION.FREEZE) return 'direction-freeze'
  if (direction === WALLET_FLOW_DIRECTION.UNFREEZE) return 'direction-unfreeze'
  return 'direction-muted'
}

function getFlowAmountPrefix(flow) {
  const direction = flow && flow.direction
  if (direction === WALLET_FLOW_DIRECTION.INCOME || direction === WALLET_FLOW_DIRECTION.UNFREEZE) {
    return '+'
  }
  if (direction === WALLET_FLOW_DIRECTION.EXPENSE || direction === WALLET_FLOW_DIRECTION.FREEZE) {
    return '-'
  }
  return ''
}

module.exports = {
  WALLET_ACCOUNT_STATUS,
  WALLET_FLOW_TYPE_OPTIONS,
  WALLET_FLOW_DIRECTION,
  getWalletStatusText,
  getWalletStatusClass,
  getFlowTypeText,
  getFlowDirectionText,
  getFlowStatusText,
  getFlowDirectionClass,
  getFlowAmountPrefix
}
