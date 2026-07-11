export const DISPATCH_SWITCH_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '启用', value: 1 }
]

export const DISPATCH_MODEL_MODE_OPTIONS = [
  { label: '规则模型', value: 'RULE' },
  { label: '混合模型', value: 'HYBRID' },
  { label: '机器学习模型', value: 'ML_MODEL' }
]

export const DISPATCH_TYPE_OPTIONS = [
  { label: '自动派单', value: 'AUTO' },
  { label: '人工派单', value: 'MANUAL' },
  { label: '重试派单', value: 'RETRY' }
]

export const DISPATCH_TASK_STATUS_OPTIONS = [
  { label: '待执行', value: 0 },
  { label: '执行中', value: 1 },
  { label: '成功', value: 2 },
  { label: '失败', value: 3 },
  { label: '已取消', value: 4 }
]

export const DISPATCH_CANDIDATE_STATUS_OPTIONS = [
  { label: '候选', value: 0 },
  { label: '已选中', value: 1 },
  { label: '已跳过', value: 2 }
]

export const getDispatchSwitchText = (value?: number | null, valueName?: string | null) => {
  return valueName || DISPATCH_SWITCH_OPTIONS.find((item) => item.value === value)?.label || '-'
}

export const getDispatchSwitchTagType = (value?: number | null) => {
  if (value === 1) return 'success'
  if (value === 0) return 'info'
  return ''
}

export const getDispatchModelModeText = (value?: string | null, valueName?: string | null) => {
  return valueName || DISPATCH_MODEL_MODE_OPTIONS.find((item) => item.value === value)?.label || '-'
}

export const getDispatchTypeText = (value?: string | null, valueName?: string | null) => {
  return valueName || DISPATCH_TYPE_OPTIONS.find((item) => item.value === value)?.label || '-'
}

export const getDispatchTaskStatusText = (value?: number | null, valueName?: string | null) => {
  return (
    valueName || DISPATCH_TASK_STATUS_OPTIONS.find((item) => item.value === value)?.label || '-'
  )
}

export const getDispatchTaskStatusTagType = (value?: number | null) => {
  if (value === 1) return 'primary'
  if (value === 2) return 'success'
  if (value === 3) return 'danger'
  if (value === 4) return 'info'
  return ''
}

export const getDispatchCandidateStatusText = (
  value?: number | null,
  valueName?: string | null
) => {
  return (
    valueName ||
    DISPATCH_CANDIDATE_STATUS_OPTIONS.find((item) => item.value === value)?.label ||
    '-'
  )
}

export const getDispatchCandidateStatusTagType = (value?: number | null) => {
  if (value === 1) return 'success'
  if (value === 2) return 'info'
  return ''
}
