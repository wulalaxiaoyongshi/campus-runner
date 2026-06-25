export type PageResult<T> = {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

export type CreditRuleVO = {
  id: number
  schoolId?: number
  campusId?: number
  ruleCode?: string
  ruleName?: string
  scene?: string
  sceneText?: string
  subjectRole?: number
  subjectRoleText?: string
  minRating?: number
  maxRating?: number
  changeScore?: number
  dailyLimit?: number
  ruleStatus?: number
  ruleStatusText?: string
  remark?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type CreditRuleUpdateRequest = {
  requestId: string
  ruleName?: string
  subjectRole: number
  minRating?: number
  maxRating?: number
  changeScore: number
  dailyLimit?: number
  ruleStatus: number
  remark?: string
}

export type CreditRecordPageQueryParams = {
  pageNo: number
  pageSize: number
  userId?: number
  subjectRole?: number
  ruleCode?: string
  changeType?: number
  bizType?: string
  bizId?: number
  bizNo?: string
  beginTime?: string
  endTime?: string
}

export type CreditRecordVO = {
  id: number
  recordNo?: string
  userId?: number
  userName?: string
  subjectRole?: number
  subjectRoleText?: string
  ruleCode?: string
  changeType?: number
  changeTypeText?: string
  changeScore?: number
  beforeScore?: number
  afterScore?: number
  bizType?: string
  bizId?: number
  bizNo?: string
  reason?: string
  operatorType?: number
  operatorTypeText?: string
  operatorId?: number
  operatorName?: string
  createTime?: string
}

export type CreditAdjustmentRequest = {
  requestId: string
  userId: number
  subjectRole: number
  changeScore: number
  reason: string
}

export type CreditAdjustmentResultVO = {
  userId?: number
  beforeScore?: number
  changeScore?: number
  afterScore?: number
  beforeLevelCode?: string
  afterLevelCode?: string
  recordNo?: string
  operationTime?: string
  message?: string
}

export type ReviewPageQueryParams = {
  pageNo: number
  pageSize: number
  reviewNo?: string
  orderNo?: string
  orderId?: number
  reviewerId?: number
  reviewerRole?: number
  revieweeId?: number
  revieweeRole?: number
  rating?: number
  visibility?: number
  reviewStatus?: number
  anonymousFlag?: number
  beginTime?: string
  endTime?: string
}

export type ReviewPageVO = {
  id: number
  reviewNo?: string
  orderId?: number
  orderNo?: string
  reviewerId?: number
  reviewerRole?: number
  reviewerRoleText?: string
  reviewerName?: string
  revieweeId?: number
  revieweeRole?: number
  revieweeRoleText?: string
  revieweeName?: string
  rating?: number
  content?: string
  tags?: string[]
  anonymousFlag?: number
  visibility?: number
  visibilityText?: string
  reviewStatus?: number
  reviewStatusText?: string
  creditImpact?: number
  createTime?: string
}

export type ReviewEvidenceVO = {
  id: number
  reviewId?: number
  fileId?: number
  uploaderId?: number
  evidenceType?: number
  evidenceTypeText?: string
  sortNo?: number
  fileUrl?: string
  fileName?: string
  createTime?: string
}

export type ReviewVO = ReviewPageVO & {
  schoolId?: number
  campusId?: number
  anonymous?: boolean
  editableUntil?: string
  appealDeadline?: string
  version?: number
  updateTime?: string
  evidences?: ReviewEvidenceVO[]
}

export type ReviewVisibilityUpdateRequest = {
  requestId: string
  visibility: number
  reason?: string
}

export type ReviewOperationResultVO = {
  reviewId?: number
  reviewNo?: string
  visibility?: number
  visibilityText?: string
  reviewStatus?: number
  reviewStatusText?: string
  version?: number
  operationTime?: string
  message?: string
}

export type ReviewAppealPageQueryParams = {
  pageNo: number
  pageSize: number
  appealNo?: string
  reviewId?: number
  orderNo?: string
  appellantId?: number
  appellantRole?: number
  reasonType?: number
  appealStatus?: number
  decision?: number
  handlerAdminId?: number
  beginTime?: string
  endTime?: string
}

export type ReviewAppealVO = {
  id: number
  schoolId?: number
  campusId?: number
  appealNo?: string
  reviewId?: number
  orderId?: number
  orderNo?: string
  appellantId?: number
  appellantRole?: number
  appellantRoleText?: string
  appellantName?: string
  reasonType?: number
  reasonTypeText?: string
  reason?: string
  appealStatus?: number
  appealStatusText?: string
  decision?: number
  decisionText?: string
  handleResult?: string
  creditCorrection?: number
  handlerAdminId?: number
  handlerAdminName?: string
  handleTime?: string
  version?: number
  createTime?: string
  updateTime?: string
  review?: ReviewVO
}

export type ReviewAppealHandleRequest = {
  requestId: string
  appealStatus: number
  decision: number
  creditCorrection?: number
  handleResult: string
}
