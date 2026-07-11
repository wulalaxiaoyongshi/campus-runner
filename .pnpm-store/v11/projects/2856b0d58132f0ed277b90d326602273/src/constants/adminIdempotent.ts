export const IDEMPOTENT_BIZ_TYPE_OPTIONS = [
  { label: '创建订单', value: 1 },
  { label: '支付', value: 2 },
  { label: '取消订单', value: 3 },
  { label: '确认完成', value: 4 },
  { label: '提现申请', value: 5 },
  { label: '提现审核', value: 6 },
  { label: '投诉处理', value: 7 },
  { label: '管理员强制处理', value: 8 },
  { label: '跑腿员订单操作', value: 9 },
  { label: '发起投诉', value: 10 },
  { label: '处理取消申请', value: 11 }
]

export const IDEMPOTENT_PROCESS_STATUS_OPTIONS = [
  { label: '处理中', value: 0 },
  { label: '处理成功', value: 1 },
  { label: '处理失败', value: 2 }
]

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const formatNullableText = (value?: string | number | null) => {
  if (value === undefined || value === null || value === '') return '-'
  return String(value)
}

export const getIdempotentStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === 1) return 'success'
  if (status === 0) return 'warning'
  if (status === 2) return 'danger'
  return 'info'
}
