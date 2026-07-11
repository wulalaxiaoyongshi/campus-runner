export type PageResult<T> = {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

export type RiskBlacklistPageQueryParams = {
  pageNo: number
  pageSize: number
  subjectType?: number
  subjectValue?: string
  userId?: number
  runnerId?: number
  deviceFingerprint?: string
  phone?: string
  blacklistLevel?: number
  blacklistStatus?: number
  beginTime?: string
  endTime?: string
}

export type RiskBlacklistCreateRequest = {
  requestId: string
  subjectType: number
  subjectId?: number
  subjectValue: string
  userId?: number
  runnerId?: number
  deviceFingerprint?: string
  phone?: string
  blacklistLevel: number
  reasonType?: string
  reasonText: string
  expireTime?: string
}

export type RiskBlacklistRemoveRequest = {
  requestId: string
  removeReason: string
  version: number
}

export type RiskBlacklistVO = {
  id: number
  schoolId?: number
  campusId?: number
  blacklistNo?: string
  subjectType?: number
  subjectTypeName?: string
  subjectId?: number
  subjectValue?: string
  userId?: number
  runnerId?: number
  deviceFingerprint?: string
  phone?: string
  blacklistLevel?: number
  blacklistLevelName?: string
  blacklistStatus?: number
  blacklistStatusName?: string
  reasonType?: string
  reasonText?: string
  sourceType?: number
  sourceTypeName?: string
  sourceCaseId?: number
  sourceEventId?: number
  effectiveTime?: string
  expireTime?: string
  removeUser?: number
  removeTime?: string
  removeReason?: string
  activeKey?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type RiskCasePageQueryParams = {
  pageNo: number
  pageSize: number
  caseNo?: string
  sourceEventNo?: string
  subjectType?: number
  userId?: number
  runnerId?: number
  orderId?: number
  orderNo?: string
  deviceFingerprint?: string
  riskLevel?: number
  casePriority?: number
  caseStatus?: number
  assignedAdminId?: number
  beginTime?: string
  endTime?: string
}

export type RiskCaseAssignRequest = {
  requestId: string
  assignedAdminId: number
  assignReason?: string
  version: number
}

export type RiskCaseHandleRequest = {
  requestId: string
  handleAction: string
  handleResult: string
  addBlacklistFlag?: boolean
  blacklistLevel?: number
  blacklistExpireTime?: string
  version: number
}

export type RiskCaseVO = {
  id: number
  schoolId?: number
  campusId?: number
  caseNo?: string
  sourceEventId?: number
  sourceEventNo?: string
  subjectType?: number
  subjectTypeName?: string
  userId?: number
  runnerId?: number
  orderId?: number
  orderNo?: string
  deviceFingerprint?: string
  caseTitle?: string
  caseDesc?: string
  riskLevel?: number
  riskLevelName?: string
  riskScore?: number
  casePriority?: number
  casePriorityName?: string
  caseStatus?: number
  caseStatusName?: string
  assignedAdminId?: number
  assignedTime?: string
  handleAdminId?: number
  handleTime?: string
  handleAction?: string
  handleActionName?: string
  handleResult?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type RiskEventPageQueryParams = {
  pageNo: number
  pageSize: number
  eventNo?: string
  eventType?: string
  subjectType?: number
  userId?: number
  runnerId?: number
  orderId?: number
  orderNo?: string
  deviceFingerprint?: string
  riskLevel?: number
  eventStatus?: number
  ruleCode?: string
  beginTime?: string
  endTime?: string
}

export type RiskEventVO = {
  id: number
  schoolId?: number
  campusId?: number
  eventNo?: string
  eventType?: string
  eventTypeName?: string
  eventName?: string
  subjectType?: number
  subjectTypeName?: string
  userId?: number
  runnerId?: number
  orderId?: number
  orderNo?: string
  paymentId?: number
  refundId?: number
  complaintId?: number
  deviceFingerprint?: string
  clientIp?: string
  riskLevel?: number
  riskLevelName?: string
  riskScore?: number
  ruleId?: number
  ruleCode?: string
  ruleName?: string
  eventStatus?: number
  eventStatusName?: string
  caseId?: number
  eventContent?: string
  evidenceJson?: string
  occurTime?: string
  processTime?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type RiskRulePageQueryParams = {
  pageNo: number
  pageSize: number
  ruleCode?: string
  ruleName?: string
  ruleCategory?: string
  triggerEventType?: string
  ruleStatus?: number
  riskLevel?: number
}

export type RiskRuleCreateRequest = {
  requestId: string
  ruleCode: string
  ruleName: string
  ruleCategory: string
  triggerEventType: string
  riskLevel: number
  riskScore: number
  ruleStatus: number
  conditionJson: string
  actionJson: string
  autoCreateCase: number
  casePriority: number
  remark?: string
}

export type RiskRuleUpdateRequest = Omit<RiskRuleCreateRequest, 'ruleCode'> & {
  version: number
}

export type RiskRuleDeleteRequest = {
  requestId: string
  deleteReason?: string
  version: number
}

export type RiskRuleVO = {
  id: number
  schoolId?: number
  campusId?: number
  ruleCode?: string
  ruleName?: string
  ruleCategory?: string
  ruleCategoryName?: string
  triggerEventType?: string
  triggerEventTypeName?: string
  riskLevel?: number
  riskLevelName?: string
  riskScore?: number
  ruleStatus?: number
  ruleStatusName?: string
  conditionJson?: string
  actionJson?: string
  autoCreateCase?: number
  autoCreateCaseName?: string
  casePriority?: number
  casePriorityName?: string
  remark?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type RiskCaseLogVO = {
  id: number
  caseId?: number
  caseNo?: string
  actionType?: string
  actionTypeName?: string
  fromStatus?: number
  fromStatusName?: string
  toStatus?: number
  toStatusName?: string
  operatorType?: number
  operatorTypeName?: string
  operatorId?: number
  actionDesc?: string
  actionDetail?: string
  createTime?: string
}

export type RiskAppealVO = {
  id: number
  schoolId?: number
  campusId?: number
  appealNo?: string
  requestId?: string
  userId?: number
  riskCaseId?: number
  riskCaseNo?: string
  riskEventId?: number
  riskEventNo?: string
  appealType?: string
  appealReason?: string
  evidenceFileIds?: string
  appealStatus?: number
  appealStatusName?: string
  handleAdminId?: number
  handleTime?: string
  handleResult?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type RiskCaseDetailVO = {
  riskCase?: RiskCaseVO
  sourceEvent?: RiskEventVO
  logs?: RiskCaseLogVO[]
  appeals?: RiskAppealVO[]
}

export type RiskOperationVO = {
  bizId?: number
  bizNo?: string
  bizType?: string
  status?: number
  statusName?: string
  operatorId?: number
  operationTime?: string
  operationDesc?: string
}

export type RiskStatisticsQueryParams = {
  beginTime?: string
  endTime?: string
  userId?: number
  runnerId?: number
  deviceFingerprint?: string
}

export type RiskStatItem = {
  key?: string
  name?: string
  count?: number
}

export type RiskStatisticsVO = {
  beginTime?: string
  endTime?: string
  eventCount?: number
  pendingEventCount?: number
  highRiskEventCount?: number
  caseCount?: number
  pendingCaseCount?: number
  activeBlacklistCount?: number
  pendingAppealCount?: number
  deviceContextCount?: number
  riskLevelStats?: RiskStatItem[]
  eventTypeStats?: RiskStatItem[]
  caseStatusStats?: RiskStatItem[]
}
