import type { TagProps } from 'element-plus'

export const ORDER_TIMEOUT_TASK_STATUS = {
  WAITING: 0,
  PROCESSING: 1,
  SUCCESS: 2,
  FAILED: 3,
  DEAD_LETTER: 4,
  CANCELLED: 5,
  SKIPPED: 6
} as const

export const ORDER_TIMEOUT_ACTION = {
  AUTO_CLOSE_ORDER: 1,
  ALERT_ONLY: 2,
  RECORD_ONLY: 3
} as const

export const ORDER_TIMEOUT_RULE_STATUS = {
  DISABLED: 0,
  ENABLED: 1
} as const

export const OUTBOX_EVENT_STATUS = {
  WAITING: 0,
  PUBLISHED: 1,
  FAILED: 2,
  DEAD_LETTER: 3,
  CANCELLED: 4
} as const

export const ORDER_TIMEOUT_TASK_STATUS_OPTIONS = [
  { label: '待处理', value: ORDER_TIMEOUT_TASK_STATUS.WAITING },
  { label: '处理中', value: ORDER_TIMEOUT_TASK_STATUS.PROCESSING },
  { label: '成功', value: ORDER_TIMEOUT_TASK_STATUS.SUCCESS },
  { label: '失败', value: ORDER_TIMEOUT_TASK_STATUS.FAILED },
  { label: '死信', value: ORDER_TIMEOUT_TASK_STATUS.DEAD_LETTER },
  { label: '已取消', value: ORDER_TIMEOUT_TASK_STATUS.CANCELLED },
  { label: '已跳过', value: ORDER_TIMEOUT_TASK_STATUS.SKIPPED }
]

export const ORDER_TIMEOUT_ACTION_OPTIONS = [
  { label: '自动关闭订单', value: ORDER_TIMEOUT_ACTION.AUTO_CLOSE_ORDER },
  { label: '仅生成告警', value: ORDER_TIMEOUT_ACTION.ALERT_ONLY },
  { label: '仅记录任务', value: ORDER_TIMEOUT_ACTION.RECORD_ONLY }
]

export const ORDER_TIMEOUT_RULE_STATUS_OPTIONS = [
  { label: '禁用', value: ORDER_TIMEOUT_RULE_STATUS.DISABLED },
  { label: '启用', value: ORDER_TIMEOUT_RULE_STATUS.ENABLED }
]

export const OUTBOX_EVENT_STATUS_OPTIONS = [
  { label: '待发布', value: OUTBOX_EVENT_STATUS.WAITING },
  { label: '已发布', value: OUTBOX_EVENT_STATUS.PUBLISHED },
  { label: '发布失败', value: OUTBOX_EVENT_STATUS.FAILED },
  { label: '死信', value: OUTBOX_EVENT_STATUS.DEAD_LETTER },
  { label: '已取消', value: OUTBOX_EVENT_STATUS.CANCELLED }
]

type OptionItem = {
  label: string
  value: number | string | boolean
}

export const getOptionLabel = (options: OptionItem[], value?: number | string | boolean | null) => {
  if (value === undefined || value === null || value === '') {
    return '-'
  }

  return options.find((item) => item.value === value)?.label || String(value)
}

export const formatNullableText = (value?: string | number | null) => {
  if (value === undefined || value === null || value === '') {
    return '-'
  }

  return String(value)
}

export const getTimeoutActionText = (action?: number | null, actionText?: string | null) => {
  return actionText || getOptionLabel(ORDER_TIMEOUT_ACTION_OPTIONS, action)
}

export const getRuleStatusText = (status?: number | null, statusText?: string | null) => {
  return statusText || getOptionLabel(ORDER_TIMEOUT_RULE_STATUS_OPTIONS, status)
}

export const getTaskStatusText = (status?: number | null, statusText?: string | null) => {
  return statusText || getOptionLabel(ORDER_TIMEOUT_TASK_STATUS_OPTIONS, status)
}

export const getOutboxStatusText = (status?: number | null, statusText?: string | null) => {
  return statusText || getOptionLabel(OUTBOX_EVENT_STATUS_OPTIONS, status)
}

export const getRuleStatusTagType = (status?: number | null): TagProps['type'] => {
  if (status === ORDER_TIMEOUT_RULE_STATUS.ENABLED) {
    return 'success'
  }

  return 'info'
}

export const getTaskStatusTagType = (status?: number | null): TagProps['type'] => {
  const map: Record<number, TagProps['type']> = {
    [ORDER_TIMEOUT_TASK_STATUS.WAITING]: 'primary',
    [ORDER_TIMEOUT_TASK_STATUS.PROCESSING]: 'warning',
    [ORDER_TIMEOUT_TASK_STATUS.SUCCESS]: 'success',
    [ORDER_TIMEOUT_TASK_STATUS.FAILED]: 'danger',
    [ORDER_TIMEOUT_TASK_STATUS.DEAD_LETTER]: 'danger',
    [ORDER_TIMEOUT_TASK_STATUS.CANCELLED]: 'info',
    [ORDER_TIMEOUT_TASK_STATUS.SKIPPED]: 'success'
  }

  return status === undefined || status === null ? 'info' : map[status] || 'info'
}

export const getOutboxStatusTagType = (status?: number | null): TagProps['type'] => {
  const map: Record<number, TagProps['type']> = {
    [OUTBOX_EVENT_STATUS.WAITING]: 'primary',
    [OUTBOX_EVENT_STATUS.PUBLISHED]: 'success',
    [OUTBOX_EVENT_STATUS.FAILED]: 'danger',
    [OUTBOX_EVENT_STATUS.DEAD_LETTER]: 'danger',
    [OUTBOX_EVENT_STATUS.CANCELLED]: 'info'
  }

  return status === undefined || status === null ? 'info' : map[status] || 'info'
}

export const canRetryTimeoutTask = (status?: number | null) => {
  return (
    status === ORDER_TIMEOUT_TASK_STATUS.FAILED || status === ORDER_TIMEOUT_TASK_STATUS.DEAD_LETTER
  )
}

export const canCancelTimeoutTask = (status?: number | null) => {
  return status === ORDER_TIMEOUT_TASK_STATUS.WAITING || status === ORDER_TIMEOUT_TASK_STATUS.FAILED
}
