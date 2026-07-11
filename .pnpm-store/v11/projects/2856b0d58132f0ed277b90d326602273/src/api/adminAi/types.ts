export type PageResult<T> = {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

export type AiModelConfigVO = {
  id?: number
  schoolId?: number
  campusId?: number
  profileCode: string
  profileName: string
  provider: string
  providerName?: string
  chatModel: string
  embeddingModel?: string
  temperature: number | string
  maxTokens: number
  timeoutSeconds: number
  dailyQuota: number
  monthlyQuota: number
  enabled: number
  enabledName?: string
  secretRef: string
  remark?: string
  version: number
  createTime?: string
  updateTime?: string
}

export type AiModelConfigUpdateRequest = {
  requestId: string
  profileName: string
  provider: string
  chatModel: string
  embeddingModel?: string
  temperature: number | string
  maxTokens: number
  timeoutSeconds: number
  dailyQuota: number
  monthlyQuota: number
  enabled: number
  secretRef: string
  remark?: string
  version: number
}

export type AiToolDefinitionVO = {
  id?: number
  schoolId?: number
  campusId?: number
  toolName: string
  toolDesc: string
  inputSchemaJson: string
  riskLevel: number
  riskLevelName?: string
  enabled: number
  enabledName?: string
  timeoutSeconds: number
  rateLimitPerMinute: number
  remark?: string
  version: number
  createTime?: string
  updateTime?: string
}

export type AiToolUpdateRequest = {
  requestId: string
  toolDesc: string
  inputSchemaJson: string
  riskLevel: number
  enabled: number
  timeoutSeconds: number
  rateLimitPerMinute: number
  remark?: string
  version: number
}

export type AiToolCallLogPageQueryParams = {
  pageNo: number
  pageSize: number
  toolCallId?: string
  sessionId?: number
  messageId?: number
  userId?: number
  adminId?: number
  scene?: string
  toolName?: string
  callStatus?: number
  traceId?: string
  beginTime?: string
  endTime?: string
}

export type AiToolCallLogVO = {
  id?: number
  schoolId?: number
  campusId?: number
  toolCallId: string
  sessionId?: number
  messageId?: number
  userId?: number
  adminId?: number
  scene?: string
  sceneName?: string
  toolName?: string
  inputJsonMasked?: string
  resultJsonMasked?: string
  callStatus?: number
  callStatusName?: string
  durationMs?: number
  errorCode?: string
  errorMessage?: string
  traceId?: string
  createTime?: string
  updateTime?: string
}
