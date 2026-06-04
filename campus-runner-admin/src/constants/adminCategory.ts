/**
 * 后台分类管理常量。
 */

export const CATEGORY_STATUS_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '启用', value: 1 }
]

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const getCategoryStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  return 'info'
}

export const formatMoney = (value?: number | null) => {
  if (value === undefined || value === null) return '-'
  return `¥${Number(value).toFixed(2)}`
}
