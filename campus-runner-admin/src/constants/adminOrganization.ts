/**
 * 学校校区管理常量。
 */

export const ORG_STATUS_OPTIONS = [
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

export const getOrgStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  return 'info'
}
