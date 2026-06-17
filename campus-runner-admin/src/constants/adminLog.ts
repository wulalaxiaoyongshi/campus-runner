export const SUCCESS_FLAG_OPTIONS = [
  { label: '失败', value: 0 },
  { label: '成功', value: 1 }
]

export const LOGIN_USER_TYPE_OPTIONS = [
  { label: '小程序用户', value: 1 },
  { label: '管理员', value: 2 }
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

export const getSuccessFlagTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  return 'info'
}
