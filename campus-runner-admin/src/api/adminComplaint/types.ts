export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminComplaintPageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  complaintNo?: string
  orderNo?: string
  userId?: number
  runnerId?: number
  complaintType?: number
  complaintStatus?: number
  beginTime?: string
  endTime?: string
}

export type ComplaintEvidenceVO = {
  evidenceId: number
  fileId: number
  evidenceType?: number
  evidenceTypeText?: string
  uploaderId?: number
  uploaderType?: number
  evidenceRemark?: string
  previewUrl?: string
  createTime?: string
}

export type AdminComplaintPageVO = {
  complaintId: number
  schoolId?: number
  campusId?: number
  complaintNo: string
  orderId: number
  orderNo: string
  userId: number
  runnerId?: number
  complaintType?: number
  complaintTypeText?: string
  complaintContent?: string
  complaintStatus?: number
  complaintStatusText?: string
  refundAmount?: number | string
  penaltyAmount?: number | string
  handleUser?: number
  handleTime?: string
  createTime?: string
}

export type AdminComplaintDetailVO = AdminComplaintPageVO & {
  handleResult?: string
  updateTime?: string
  orderStatus?: number
  orderStatusText?: string
  payStatus?: number
  payStatusText?: string
  fundStatus?: number
  fundStatusText?: string
  orderAmount?: number | string
  runnerIncomeAmount?: number | string
  platformCommissionAmount?: number | string
  evidences?: ComplaintEvidenceVO[]
}

export type AdminComplaintHandleAction = 'REFUND' | 'SETTLE' | 'REJECT' | 'CLOSE'

export type AdminComplaintHandleRequest = {
  requestId: string
  handleAction: AdminComplaintHandleAction
  refundAmount?: number | string
  handleResult: string
}

export type AdminComplaintHandleVO = {
  complaintId: number
  complaintNo: string
  orderId: number
  orderNo: string
  complaintStatus?: number
  complaintStatusText?: string
  orderStatus?: number
  orderStatusText?: string
  payStatus?: number
  payStatusText?: string
  fundStatus?: number
  fundStatusText?: string
  refunded?: boolean
  refundId?: number
  refundNo?: string
  refundAmount?: number | string
  walletFlowId?: number
  platformIncomeId?: number
  handleUser?: number
  handleTime?: string
  handleResult?: string
  handleAction?: string
}

export type AiRequestIdBody = {
  requestId: string
}

export type AiComplaintTimelineItemVO = {
  eventType?: string
  title?: string
  content?: string
  operator?: Record<string, unknown>
  occurredAt?: string
}

export type AiComplaintAnalysisVO = {
  analysisId: number
  orderId?: number
  complaintId?: number
  summary?: string
  suggestedComplaintType?: number
  keyIssues?: string[]
  timeline?: AiComplaintTimelineItemVO[]
  missingEvidence?: string[]
  riskSignals?: string[]
  recommendedActions?: string[]
  suggestedText?: string
  confidence?: number
  disclaimer?: string
  createTime?: string
}

export type AiComplaintAnalysisFeedbackRequest = {
  feedbackType: 'ACCURATE' | 'PARTIALLY_ACCURATE' | 'INACCURATE' | 'UNSAFE'
  comment?: string
}
