/**
 * Admin RBAC 模块常量。
 */

export const ADMIN_STATUS_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '正常', value: 1 }
]

export const ROLE_STATUS_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '启用', value: 1 }
]

export const PERMISSION_TYPE_OPTIONS = [
  { label: '菜单', value: 1 },
  { label: '按钮', value: 2 },
  { label: '接口', value: 3 }
]

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const getStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  return 'info'
}

export const getPermissionTypeTagType = (type?: number | null) => {
  if (type === 1) return 'primary'
  if (type === 2) return 'warning'
  if (type === 3) return 'info'
  return 'info'
}
