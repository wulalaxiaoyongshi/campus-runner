export const PAYMENT_CHANNEL_OPTIONS = [
  { label: '模拟支付', value: 1 },
  { label: '微信支付', value: 2 }
]

export const PAYMENT_STATUS_OPTIONS = [
  { label: '待支付', value: 0 },
  { label: '支付成功', value: 1 },
  { label: '支付失败', value: 2 },
  { label: '支付关闭', value: 3 }
]

export const REFUND_CHANNEL_OPTIONS = [
  { label: '模拟退款', value: 1 },
  { label: '微信退款', value: 2 }
]

export const REFUND_STATUS_OPTIONS = [
  { label: '处理中', value: 0 },
  { label: '退款成功', value: 1 },
  { label: '退款失败', value: 2 }
]

export const ORDER_FUND_STATUS_OPTIONS = [
  { label: '未冻结', value: 0 },
  { label: '已冻结', value: 1 },
  { label: '已结算', value: 2 },
  { label: '已退款', value: 3 },
  { label: '已关闭', value: 4 }
]

export const PLATFORM_INCOME_STATUS_OPTIONS = [
  { label: '已入账', value: 1 },
  { label: '已冲正', value: 2 }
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

export const getPaymentStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === 1) return 'success'
  if (status === 0) return 'warning'
  if (status === 2) return 'danger'
  return 'info'
}

export const getRefundStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === 1) return 'success'
  if (status === 0) return 'warning'
  if (status === 2) return 'danger'
  return 'info'
}

export const getOrderFundStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === 2) return 'success'
  if (status === 1) return 'warning'
  return 'info'
}

export const getPlatformIncomeStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === 1) return 'success'
  return 'info'
}
