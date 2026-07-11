export const WITHDRAW_STATUS_OPTIONS = [
  { label: '待审核', value: 0 },
  { label: '处理中', value: 1 },
  { label: '提现成功', value: 2 },
  { label: '审核拒绝', value: 3 },
  { label: '已取消', value: 4 },
  { label: '打款失败', value: 5 }
]

export const WITHDRAW_ACCOUNT_TYPE_OPTIONS = [
  { label: '线下人工', value: 1 },
  { label: '微信零钱', value: 2 },
  { label: '支付宝', value: 3 },
  { label: '银行卡', value: 4 }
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

export const getWithdrawStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === 2) return 'success'
  if (status === 0 || status === 1) return 'warning'
  if (status === 3 || status === 5) return 'danger'
  return 'info'
}

export const canAuditWithdraw = (status?: number | null) => status === 0
