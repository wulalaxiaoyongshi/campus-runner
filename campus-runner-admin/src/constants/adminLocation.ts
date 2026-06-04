/**
 * 后台地点管理常量。
 */

export const LOCATION_TYPE_OPTIONS = [
  { label: '快递站', value: 1 },
  { label: '宿舍楼', value: 2 },
  { label: '教学楼', value: 3 },
  { label: '食堂', value: 4 },
  { label: '公共区域', value: 5 }
]

export const LOCATION_STATUS_OPTIONS = [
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

export const getLocationStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  return 'info'
}

export const getLocationTypeTagType = (type?: number | null) => {
  if (type === 1) return 'primary'
  if (type === 2) return 'success'
  if (type === 3) return 'warning'
  if (type === 4) return 'danger'
  if (type === 5) return 'info'
  return 'info'
}

export const formatTimeRange = (openTime?: string, closeTime?: string) => {
  if (!openTime && !closeTime) {
    return '-'
  }

  return `${openTime || '-'} ~ ${closeTime || '-'}`
}
