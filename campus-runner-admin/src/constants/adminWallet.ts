export const WALLET_ACCOUNT_STATUS_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '正常', value: 1 },
  { label: '冻结', value: 2 }
]

export const WALLET_FLOW_TYPE_OPTIONS = [
  { label: '订单收入', value: 1 },
  { label: '提现冻结', value: 2 },
  { label: '提现成功', value: 3 },
  { label: '提现拒绝退回', value: 4 },
  { label: '退款', value: 5 },
  { label: '人工调整', value: 6 },
  { label: '平台处罚', value: 7 }
]

export const WALLET_FLOW_DIRECTION_OPTIONS = [
  { label: '收入', value: 1 },
  { label: '支出', value: 2 },
  { label: '冻结', value: 3 },
  { label: '解冻', value: 4 }
]

export const WALLET_FLOW_STATUS_OPTIONS = [
  { label: '失败', value: 0 },
  { label: '成功', value: 1 }
]

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const formatMoney = (value?: number | string | null) => {
  if (value === undefined || value === null || value === '') return '-'

  const numberValue = Number(value)
  return Number.isFinite(numberValue) ? `¥${numberValue.toFixed(2)}` : '-'
}

export const formatNullableText = (value?: string | number | null) => {
  if (value === undefined || value === null || value === '') return '-'
  return String(value)
}

export const getWalletStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === 1) return 'success'
  if (status === 2) return 'warning'
  if (status === 0) return 'danger'
  return 'info'
}

export const getWalletFlowDirectionTagType = (direction?: number | null): ElementPlusInfoType => {
  if (direction === 1) return 'success'
  if (direction === 2) return 'danger'
  if (direction === 3) return 'warning'
  return 'info'
}

export const getWalletFlowStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  return 'info'
}
