/**
 * 跑腿员申请与跑腿员管理常量。
 */

export const RUNNER_APPLICATION_AUDIT_STATUS_OPTIONS = [
  { label: '待审核', value: 0 },
  { label: '审核通过', value: 1 },
  { label: '审核拒绝', value: 2 },
  { label: '已撤销', value: 3 }
]

export const RUNNER_STATUS_OPTIONS = [
  { label: '未申请', value: 0 },
  { label: '审核中', value: 1 },
  { label: '已认证', value: 2 },
  { label: '已拒绝', value: 3 },
  { label: '已冻结', value: 4 }
]

export const RUNNER_MANAGE_STATUS_OPTIONS = [
  { label: '已认证', value: 2 },
  { label: '已冻结', value: 4 }
]

export const USER_STATUS_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '正常', value: 1 }
]

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const getAuditStatusTagType = (status?: number | null) => {
  if (status === 0) return 'warning'
  if (status === 1) return 'success'
  if (status === 2) return 'danger'
  if (status === 3) return 'info'
  return 'info'
}

export const getRunnerStatusTagType = (status?: number | null) => {
  if (status === 2) return 'success'
  if (status === 1) return 'warning'
  if (status === 3) return 'danger'
  if (status === 4) return 'danger'
  return 'info'
}

export const getUserStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  return 'info'
}
