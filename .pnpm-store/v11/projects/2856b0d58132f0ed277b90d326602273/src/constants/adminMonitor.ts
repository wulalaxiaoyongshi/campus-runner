import type { TagProps } from 'element-plus'

export const ALERT_STATUS = {
  NEW: 0,
  ACKNOWLEDGED: 1,
  RESOLVED: 2,
  IGNORED: 3
} as const

export const ALERT_LEVEL = {
  INFO: 1,
  NORMAL: 2,
  SERIOUS: 3,
  URGENT: 4
} as const

export const ALERT_STATUS_OPTIONS = [
  { label: '未确认', value: ALERT_STATUS.NEW },
  { label: '已确认', value: ALERT_STATUS.ACKNOWLEDGED },
  { label: '已解决', value: ALERT_STATUS.RESOLVED },
  { label: '已忽略', value: ALERT_STATUS.IGNORED }
]

export const ALERT_LEVEL_OPTIONS = [
  { label: '提示', value: ALERT_LEVEL.INFO },
  { label: '一般', value: ALERT_LEVEL.NORMAL },
  { label: '严重', value: ALERT_LEVEL.SERIOUS },
  { label: '紧急', value: ALERT_LEVEL.URGENT }
]

export const ALERT_TYPE_OPTIONS = [
  { label: '订单超时', value: 1 },
  { label: '支付异常', value: 2 },
  { label: '退款异常', value: 3 },
  { label: '提现异常', value: 4 },
  { label: '投诉积压', value: 5 },
  { label: '幂等异常', value: 6 },
  { label: '系统异常', value: 7 },
  { label: 'AI异常', value: 8 },
  { label: '风控异常', value: 9 }
]

export const ALERT_BIZ_TYPE_OPTIONS = [
  { label: '订单', value: 'ORDER' },
  { label: '支付', value: 'PAYMENT' },
  { label: '退款', value: 'REFUND' },
  { label: '提现', value: 'WITHDRAW' },
  { label: '投诉', value: 'COMPLAINT' },
  { label: '幂等', value: 'IDEMPOTENT' },
  { label: '系统', value: 'SYSTEM' },
  { label: 'AI', value: 'AI' },
  { label: '风控', value: 'RISK' }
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

export const getAlertStatusText = (status?: number | null, statusText?: string | null) => {
  return statusText || getOptionLabel(ALERT_STATUS_OPTIONS, status)
}

export const getAlertLevelText = (level?: number | null, levelText?: string | null) => {
  return levelText || getOptionLabel(ALERT_LEVEL_OPTIONS, level)
}

export const getAlertTypeText = (type?: number | null, typeText?: string | null) => {
  return typeText || getOptionLabel(ALERT_TYPE_OPTIONS, type)
}

export const getAlertStatusTagType = (status?: number | null): TagProps['type'] => {
  const map: Record<number, TagProps['type']> = {
    [ALERT_STATUS.NEW]: 'danger',
    [ALERT_STATUS.ACKNOWLEDGED]: 'warning',
    [ALERT_STATUS.RESOLVED]: 'success',
    [ALERT_STATUS.IGNORED]: 'info'
  }

  return status === undefined || status === null ? 'info' : map[status] || 'info'
}

export const getAlertLevelTagType = (level?: number | null): TagProps['type'] => {
  const map: Record<number, TagProps['type']> = {
    [ALERT_LEVEL.INFO]: 'info',
    [ALERT_LEVEL.NORMAL]: 'primary',
    [ALERT_LEVEL.SERIOUS]: 'warning',
    [ALERT_LEVEL.URGENT]: 'danger'
  }

  return level === undefined || level === null ? 'info' : map[level] || 'info'
}

export const canAcknowledgeAlert = (status?: number | null) => {
  return status === ALERT_STATUS.NEW
}

export const canResolveAlert = (status?: number | null) => {
  return status === ALERT_STATUS.NEW || status === ALERT_STATUS.ACKNOWLEDGED
}
