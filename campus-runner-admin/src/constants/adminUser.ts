/**
 * 后台用户管理模块常量。
 */

/**
 * 用户状态：
 * 0 禁用
 * 1 正常
 */
export const USER_STATUS_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '正常', value: 1 }
]

/**
 * 跑腿员状态：
 * 0 未申请
 * 1 审核中
 * 2 已认证
 * 3 已拒绝
 * 4 已冻结
 */
export const RUNNER_STATUS_OPTIONS = [
  { label: '未申请', value: 0 },
  { label: '审核中', value: 1 },
  { label: '已认证', value: 2 },
  { label: '已拒绝', value: 3 },
  { label: '已冻结', value: 4 }
]

/**
 * 性别：
 * 0 未知
 * 1 男
 * 2 女
 */
export const GENDER_OPTIONS = [
  { label: '未知', value: 0 },
  { label: '男', value: 1 },
  { label: '女', value: 2 }
]

/**
 * 跑腿员申请审核状态：
 * 0 待审核
 * 1 审核通过
 * 2 审核拒绝
 * 3 已撤销
 */
export const AUDIT_STATUS_OPTIONS = [
  { label: '待审核', value: 0 },
  { label: '审核通过', value: 1 },
  { label: '审核拒绝', value: 2 },
  { label: '已撤销', value: 3 }
]

/**
 * 钱包状态：
 * 0 禁用
 * 1 正常
 * 2 冻结
 */
export const WALLET_STATUS_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '正常', value: 1 },
  { label: '冻结', value: 2 }
]

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const getUserStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  return 'info'
}

export const getRunnerStatusTagType = (status?: number | null) => {
  if (status === 2) return 'success'
  if (status === 1) return 'warning'
  if (status === 3) return 'danger'
  if (status === 4) return 'danger'
  return 'info'
}

export const getAuditStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 0) return 'warning'
  if (status === 2) return 'danger'
  if (status === 3) return 'info'
  return 'info'
}

export const getWalletStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  if (status === 2) return 'warning'
  return 'info'
}
