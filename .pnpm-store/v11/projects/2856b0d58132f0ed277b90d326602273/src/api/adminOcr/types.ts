export type PageResult<T> = {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

export type OcrJobPageQueryParams = {
  pageNo: number
  pageSize: number
  jobNo?: string
  ocrType?: string
  jobStatus?: string
  businessType?: string
  businessId?: number
  submitUserId?: number
  fileId?: number
  beginTime?: string
  endTime?: string
}

export type OcrFieldVO = {
  fieldId?: number
  fieldName?: string
  fieldLabel?: string
  rawValue?: string
  maskedValue?: string
  correctedValue?: string
  confidence?: number | string
  fieldStatus?: string
  fieldStatusText?: string
  verified?: number
  sortNo?: number
}

export type OcrJobVO = {
  jobId: number
  jobNo?: string
  requestId?: string
  ocrType?: string
  ocrTypeText?: string
  businessType?: string
  businessTypeText?: string
  businessId?: number
  fileId?: number
  filePreviewUrl?: string
  duplicateFileDetected?: number
  submitUserId?: number
  submitUserType?: number
  jobStatus?: string
  jobStatusText?: string
  qualityScore?: number | string
  qualityIssuesJson?: string
  riskLabelsJson?: string
  provider?: string
  retryCount?: number
  maxRetryCount?: number
  nextRetryTime?: string
  errorCode?: string
  errorMessage?: string
  startTime?: string
  finishTime?: string
  reviewAdminId?: number
  reviewTime?: string
  reviewRemark?: string
  version?: number
  createTime?: string
  updateTime?: string
  fields?: OcrFieldVO[]
}

export type OcrCorrectedField = {
  fieldName: string
  correctedValue: string
}

export type OcrManualReviewRequest = {
  requestId: string
  decision: 'APPROVE' | 'REJECT'
  correctedFields: OcrCorrectedField[]
  remark: string
}

export type OcrReprocessRequest = {
  requestId: string
  reason: string
}

export type OcrStatisticsVO = {
  totalCount?: number
  todayCount?: number
  successCount?: number
  failedCount?: number
  manualReviewCount?: number
  rejectedCount?: number
  processingCount?: number
  successRate?: number | string
  avgQualityScore?: number | string
}
