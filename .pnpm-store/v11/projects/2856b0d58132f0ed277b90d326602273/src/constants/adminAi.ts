export const AI_PROFILE_OPTIONS = [
  { label: 'AI客服', value: 'customer_service' },
  { label: 'RAG知识库问答', value: 'rag_qa' },
  { label: '投诉AI分析', value: 'complaint_analysis' },
  { label: '自然语言下单', value: 'order_draft' },
  { label: '运营数据AI助手', value: 'ops_assistant' }
]

export const AI_PROVIDER_OPTIONS = [
  { label: 'OPENAI', value: 'OPENAI' },
  { label: 'DEEPSEEK', value: 'DEEPSEEK' },
  { label: 'QWEN', value: 'QWEN' },
  { label: 'DOUBAO', value: 'DOUBAO' },
  { label: 'LOCAL', value: 'LOCAL' }
]

export const AI_ENABLED_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '启用', value: 1 }
]

export const AI_TOOL_RISK_LEVEL_OPTIONS = [
  { label: '低风险', value: 1 },
  { label: '中风险', value: 2 },
  { label: '高风险', value: 3 },
  { label: '严重风险', value: 4 }
]

export const AI_TOOL_CALL_STATUS_OPTIONS = [
  { label: '处理中', value: 0 },
  { label: '成功', value: 1 },
  { label: '失败', value: 2 },
  { label: '超时', value: 3 },
  { label: '拒绝', value: 4 }
]

export const AI_SCENE_OPTIONS = [
  { label: 'CUSTOMER_SERVICE', value: 'CUSTOMER_SERVICE' },
  { label: 'RAG_QA', value: 'RAG_QA' },
  { label: 'COMPLAINT_ANALYSIS', value: 'COMPLAINT_ANALYSIS' },
  { label: 'ORDER_DRAFT', value: 'ORDER_DRAFT' },
  { label: 'OPS_ASSISTANT', value: 'OPS_ASSISTANT' }
]

export const getOptionLabel = <T extends string | number>(
  options: Array<{ label: string; value: T }>,
  value?: T | null,
  fallback = '-'
) => {
  return options.find((item) => item.value === value)?.label || fallback
}

export const getEnabledTagType = (enabled?: number | null) => {
  if (enabled === 1) return 'success'
  if (enabled === 0) return 'info'
  return ''
}

export const getRiskLevelTagType = (riskLevel?: number | null) => {
  if (riskLevel === 1) return 'success'
  if (riskLevel === 2) return 'warning'
  if (riskLevel === 3) return 'danger'
  if (riskLevel === 4) return 'danger'
  return ''
}

export const getCallStatusTagType = (status?: number | null) => {
  if (status === 0) return 'warning'
  if (status === 1) return 'success'
  if (status === 2) return 'danger'
  if (status === 3) return 'danger'
  if (status === 4) return 'info'
  return ''
}

export const formatJsonText = (value?: string | null) => {
  if (!value) return ''
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch {
    return value
  }
}

export const isValidJsonText = (value?: string | null) => {
  if (!value) return false
  try {
    JSON.parse(value)
    return true
  } catch {
    return false
  }
}
