export const KNOWLEDGE_SOURCE_TYPE_OPTIONS = [
  { label: '手动录入', value: 'MANUAL' },
  { label: '文件导入', value: 'FILE' },
  { label: 'OCR结果导入', value: 'OCR' }
]

export const KNOWLEDGE_CONTENT_TYPE_OPTIONS = [
  { label: '纯文本', value: 'PLAIN_TEXT' },
  { label: 'Markdown', value: 'MARKDOWN' },
  { label: 'TXT文件', value: 'TXT' },
  { label: 'PDF文件', value: 'PDF' },
  { label: 'Word文件', value: 'WORD' },
  { label: 'OCR文本', value: 'OCR_TEXT' }
]

export const KNOWLEDGE_DOCUMENT_STATUS_OPTIONS = [
  { label: '草稿', value: 0 },
  { label: '索引中', value: 1 },
  { label: '已发布', value: 2 },
  { label: '已下线', value: 3 },
  { label: '索引失败', value: 4 }
]

export const KNOWLEDGE_VECTOR_STATUS_OPTIONS = [
  { label: '待索引', value: 0 },
  { label: '已索引', value: 1 },
  { label: '索引失败', value: 2 }
]

export const KNOWLEDGE_JOB_STATUS_OPTIONS = [
  { label: '待处理', value: 0 },
  { label: '处理中', value: 1 },
  { label: '成功', value: 2 },
  { label: '失败', value: 3 },
  { label: '已取消', value: 4 }
]

export const KNOWLEDGE_SCENE_OPTIONS = [
  { label: 'CUSTOMER_SERVICE', value: 'CUSTOMER_SERVICE' },
  { label: 'RAG_QA', value: 'RAG_QA' },
  { label: 'COMPLAINT_ANALYSIS', value: 'COMPLAINT_ANALYSIS' }
]

export const getOptionLabel = <T extends string | number>(
  options: Array<{ label: string; value: T }>,
  value?: T | null,
  fallback = '-'
) => options.find((item) => item.value === value)?.label || fallback

export const getDocumentStatusTagType = (status?: number | null) => {
  if (status === 0) return 'info'
  if (status === 1) return 'warning'
  if (status === 2) return 'success'
  if (status === 3) return 'info'
  if (status === 4) return 'danger'
  return ''
}

export const getVectorStatusTagType = (status?: number | null) => {
  if (status === 0) return 'warning'
  if (status === 1) return 'success'
  if (status === 2) return 'danger'
  return ''
}

export const getIndexJobStatusTagType = (statusName?: string | null) => {
  if (!statusName) return 'info'
  if (statusName.includes('成功')) return 'success'
  if (statusName.includes('失败')) return 'danger'
  if (statusName.includes('处理') || statusName.includes('待')) return 'warning'
  return 'info'
}

export const formatJsonText = (value?: string | null) => {
  if (!value) return ''
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch {
    return value
  }
}

export const isEmptyOrValidJson = (value?: string | null) => {
  if (!value) return true
  try {
    JSON.parse(value)
    return true
  } catch {
    return false
  }
}
