export const RISK_BLACKLIST_SUBJECT_TYPE_OPTIONS = [
  { label: '用户', value: 1 },
  { label: '跑腿员', value: 2 },
  { label: '设备', value: 3 },
  { label: '手机号', value: 4 }
]

export const RISK_SUBJECT_TYPE_OPTIONS = [
  { label: '用户', value: 1 },
  { label: '跑腿员', value: 2 },
  { label: '设备', value: 3 },
  { label: '订单', value: 4 }
]

export const RISK_LEVEL_OPTIONS = [
  { label: '低风险', value: 1 },
  { label: '中风险', value: 2 },
  { label: '高风险', value: 3 },
  { label: '严重风险', value: 4 }
]

export const RISK_BLACKLIST_LEVEL_OPTIONS = [
  { label: '提醒', value: 1 },
  { label: '限制', value: 2 },
  { label: '封禁', value: 3 }
]

export const RISK_BLACKLIST_STATUS_OPTIONS = [
  { label: '生效中', value: 1 },
  { label: '已过期', value: 2 },
  { label: '已移除', value: 3 }
]

export const RISK_RULE_STATUS_OPTIONS = [
  { label: '未启用', value: 0 },
  { label: '启用', value: 1 },
  { label: '停用', value: 2 }
]

export const RISK_CASE_PRIORITY_OPTIONS = [
  { label: '低', value: 1 },
  { label: '中', value: 2 },
  { label: '高', value: 3 },
  { label: '紧急', value: 4 }
]

export const RISK_CASE_STATUS_OPTIONS = [
  { label: '待分派', value: 0 },
  { label: '待处理', value: 1 },
  { label: '处理中', value: 2 },
  { label: '已处理', value: 3 },
  { label: '已驳回', value: 4 },
  { label: '已关闭', value: 5 }
]

export const RISK_EVENT_STATUS_OPTIONS = [
  { label: '待处理', value: 0 },
  { label: '已处理', value: 1 },
  { label: '已忽略', value: 2 },
  { label: '已生成案件', value: 3 }
]

export const RISK_HANDLE_ACTION_OPTIONS = [
  { label: '忽略', value: 'IGNORE' },
  { label: '警告', value: 'WARN' },
  { label: '限制', value: 'LIMIT' },
  { label: '加入风险名单', value: 'BLACKLIST' },
  { label: '解除限制', value: 'UNLIMIT' },
  { label: '关闭案件', value: 'CLOSE' }
]

export const RISK_RULE_CATEGORY_OPTIONS = [
  { label: '订单', value: 'ORDER' },
  { label: '支付', value: 'PAYMENT' },
  { label: '设备', value: 'DEVICE' },
  { label: '账号', value: 'ACCOUNT' },
  { label: '投诉', value: 'COMPLAINT' }
]

export const RISK_TRIGGER_EVENT_TYPE_OPTIONS = [
  { label: '设备上下文上报', value: 'DEVICE_CONTEXT_REPORTED' },
  { label: '订单创建', value: 'ORDER_CREATED' },
  { label: '订单支付', value: 'ORDER_PAID' },
  { label: '订单取消', value: 'ORDER_CANCELLED' },
  { label: '订单完成', value: 'ORDER_COMPLETED' },
  { label: '退款创建', value: 'REFUND_CREATED' },
  { label: '投诉创建', value: 'COMPLAINT_CREATED' }
]

export const RISK_AUTO_CREATE_CASE_OPTIONS = [
  { label: '否', value: 0 },
  { label: '是', value: 1 }
]

export const getOptionText = <T extends string | number>(
  options: Array<{ label: string; value: T }>,
  value?: T | null,
  fallback?: string | null
) => {
  return fallback || options.find((item) => item.value === value)?.label || '-'
}

export const getRiskLevelTagType = (riskLevel?: number | null) => {
  if (riskLevel === 4) return 'danger'
  if (riskLevel === 3) return 'warning'
  if (riskLevel === 2) return ''
  if (riskLevel === 1) return 'success'
  return 'info'
}

export const getBlacklistLevelTagType = (level?: number | null) => {
  if (level === 3) return 'danger'
  if (level === 2) return 'warning'
  if (level === 1) return 'info'
  return 'info'
}

export const getBlacklistStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 2) return 'warning'
  if (status === 3) return 'info'
  return 'info'
}

export const getCasePriorityTagType = (priority?: number | null) => {
  if (priority === 4) return 'danger'
  if (priority === 3) return 'warning'
  if (priority === 2) return ''
  if (priority === 1) return 'success'
  return 'info'
}

export const getCaseStatusTagType = (status?: number | null) => {
  if (status === 0) return 'warning'
  if (status === 1 || status === 2) return ''
  if (status === 3) return 'success'
  if (status === 4 || status === 5) return 'info'
  return 'info'
}

export const getEventStatusTagType = (status?: number | null) => {
  if (status === 0) return 'warning'
  if (status === 1 || status === 3) return 'success'
  if (status === 2) return 'info'
  return 'info'
}

export const getRuleStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 2) return 'warning'
  if (status === 0) return 'info'
  return 'info'
}

export const canHandleRiskCase = (caseStatus?: number | null) => {
  return caseStatus === 0 || caseStatus === 1 || caseStatus === 2
}

export const canDeleteRiskRule = (ruleStatus?: number | null) => {
  return ruleStatus !== 1
}
