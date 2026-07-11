import type { TagProps } from 'element-plus'

export const ETA_ENABLED_STATUS = {
  DISABLED: 0,
  ENABLED: 1
} as const

export const ETA_MODEL_MODE = {
  RULE: 'RULE',
  ML_MODEL: 'ML_MODEL',
  HYBRID: 'HYBRID'
} as const

export const ETA_BACKTEST_STATUS = {
  PENDING: 0,
  RUNNING: 1,
  SUCCESS: 2,
  FAILED: 3
} as const

export const ETA_ENABLED_OPTIONS = [
  { label: '禁用', value: ETA_ENABLED_STATUS.DISABLED },
  { label: '启用', value: ETA_ENABLED_STATUS.ENABLED }
]

export const ETA_MODEL_MODE_OPTIONS = [
  { label: '规则版', value: ETA_MODEL_MODE.RULE },
  { label: '机器学习模型', value: ETA_MODEL_MODE.ML_MODEL },
  { label: '混合模式', value: ETA_MODEL_MODE.HYBRID }
]

export const ETA_BACKTEST_STATUS_OPTIONS = [
  { label: '待执行', value: ETA_BACKTEST_STATUS.PENDING },
  { label: '执行中', value: ETA_BACKTEST_STATUS.RUNNING },
  { label: '成功', value: ETA_BACKTEST_STATUS.SUCCESS },
  { label: '失败', value: ETA_BACKTEST_STATUS.FAILED }
]

type OptionItem = {
  label: string
  value: number | string
}

export const getOptionLabel = (options: OptionItem[], value?: number | string | null) => {
  if (value === undefined || value === null || value === '') {
    return '-'
  }

  return options.find((item) => item.value === value)?.label || String(value)
}

export const getEtaEnabledText = (value?: number | null, text?: string | null) => {
  return text || getOptionLabel(ETA_ENABLED_OPTIONS, value)
}

export const getEtaModelModeText = (value?: string | null, text?: string | null) => {
  return text || getOptionLabel(ETA_MODEL_MODE_OPTIONS, value || '')
}

export const getEtaBacktestStatusText = (value?: number | null, text?: string | null) => {
  return text || getOptionLabel(ETA_BACKTEST_STATUS_OPTIONS, value)
}

export const getEtaEnabledTagType = (value?: number | null): TagProps['type'] => {
  return value === ETA_ENABLED_STATUS.ENABLED ? 'success' : 'info'
}

export const getEtaBacktestStatusTagType = (value?: number | null): TagProps['type'] => {
  const map: Record<number, TagProps['type']> = {
    [ETA_BACKTEST_STATUS.PENDING]: 'info',
    [ETA_BACKTEST_STATUS.RUNNING]: 'warning',
    [ETA_BACKTEST_STATUS.SUCCESS]: 'success',
    [ETA_BACKTEST_STATUS.FAILED]: 'danger'
  }

  return value === undefined || value === null ? 'info' : map[value] || 'info'
}
