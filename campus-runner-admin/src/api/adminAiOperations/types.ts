export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type OpsAiSessionCreateRequest = {
  title?: string
  defaultSchoolId?: number
  defaultCampusId?: number
}

export type OpsAiSessionVO = {
  sessionId: number
  title?: string
  adminId?: number
  adminName?: string
  defaultSchoolId?: number
  defaultCampusId?: number
  lastQuestion?: string
  lastQueryId?: number
  lastQueryTime?: string
  createTime?: string
  updateTime?: string
}

export type OpsAiSessionPageQueryParams = {
  pageNo: number
  pageSize: number
}

export type OpsMetricCatalogVO = {
  metricCode?: string
  metricName?: string
  description?: string
  unit?: string
  dimensions?: string[]
  supportedDimensions?: string[]
  supportedFilters?: string[]
  dataFreshness?: string
  requiredPermission?: string
}

export type OpsAiQueryRequest = {
  requestId: string
  question: string
  filters?: Record<string, unknown>
  preferredChartType?: 'AUTO' | 'TABLE' | 'LINE' | 'BAR' | 'PIE' | 'NONE'
}

export type OpsAiDataSeriesVO = {
  name?: string
  dimensions?: Record<string, unknown>
  values?: Array<{ x?: string | number; y?: number }>
}

export type OpsAiQueryResultVO = {
  queryId: number
  sessionId?: number
  question?: string
  status?: string
  statusName?: string
  answer?: string
  chartSpec?: Record<string, unknown>
  dataSeries?: OpsAiDataSeriesVO[]
  series?: OpsAiDataSeriesVO[]
  dataAsOf?: string
  filtersApplied?: Record<string, unknown>
  metricsUsed?: string[]
  confidence?: number
  limitations?: string[]
  toolCalls?: Array<Record<string, unknown>>
  createTime?: string
}

export type OpsAiQueryHistoryPageQueryParams = {
  pageNo: number
  pageSize: number
  sessionId?: number
  status?: string
}

export type OpsAiQueryHistoryVO = {
  queryId: number
  sessionId?: number
  question?: string
  status?: string
  statusName?: string
  createTime?: string
}

export type OpsAiQueryFeedbackRequest = {
  feedbackType: 'HELPFUL' | 'NOT_HELPFUL' | 'INCORRECT_DATA' | 'WRONG_INTERPRETATION'
  comment?: string
}

export type OpsAiExportRequest = {
  requestId: string
  format: 'CSV' | 'XLSX' | 'PDF'
  includeChart?: boolean
}
