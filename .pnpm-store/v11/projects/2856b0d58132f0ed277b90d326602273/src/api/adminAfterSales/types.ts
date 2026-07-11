export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AfterSalesCasePageQueryParams = {
  pageNo: number
  pageSize: number
  caseNo?: string
  caseType?: number
  sourceType?: string
  sourceId?: number
  sourceNo?: string
  orderId?: number
  orderNo?: string
  applicantId?: number
  applicantRole?: number
  respondentId?: number
  respondentRole?: number
  caseStatus?: number
  priority?: number
  assigneeAdminId?: number
  onlyMine?: boolean
  beginTime?: string
  endTime?: string
  lastEventBeginTime?: string
  lastEventEndTime?: string
}

export type AfterSalesCasePageVO = {
  id: number
  caseNo: string
  caseType?: number
  caseTypeText?: string
  sourceType?: string
  sourceTypeText?: string
  sourceId?: number
  sourceNo?: string
  orderId?: number
  orderNo?: string
  applicantId?: number
  applicantRole?: number
  applicantRoleText?: string
  applicantName?: string
  respondentId?: number
  respondentRole?: number
  respondentRoleText?: string
  respondentName?: string
  title?: string
  description?: string
  caseStatus?: number
  caseStatusText?: string
  priority?: number
  priorityText?: string
  assigneeAdminId?: number
  assigneeAdminName?: string
  slaDeadline?: string
  resolvedTime?: string
  closedTime?: string
  closeReason?: string
  lastEventType?: string
  lastEventTime?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type AfterSalesTimelineVO = {
  id: number
  caseId: number
  caseNo?: string
  eventType?: string
  eventTitle?: string
  eventContent?: string
  fromStatus?: number
  fromStatusText?: string
  toStatus?: number
  toStatusText?: string
  operatorType?: number
  operatorTypeText?: string
  operatorId?: number
  operatorNameSnapshot?: string
  visibleToUser?: number
  userVisible?: boolean
  snapshotJson?: string
  createTime?: string
}

export type AfterSalesNoteVO = {
  id: number
  caseId: number
  caseNo?: string
  adminId?: number
  adminName?: string
  noteType?: number
  noteTypeText?: string
  visibility?: number
  visibilityText?: string
  content?: string
  createTime?: string
}

export type AfterSalesCaseDetailVO = AfterSalesCasePageVO & {
  schoolId?: number
  campusId?: number
  timelines?: AfterSalesTimelineVO[]
  notes?: AfterSalesNoteVO[]
  sourceDetail?: Record<string, unknown> | unknown[] | null
}

export type AfterSalesAssignRequest = {
  requestId: string
  assigneeAdminId: number
  remark?: string
}

export type AfterSalesNoteRequest = {
  requestId: string
  noteType: number
  visibility: number
  content: string
}

export type AfterSalesCloseRequest = {
  requestId: string
  closeStatus: number
  closeReason: string
  visibleToUser?: boolean
}

export type AfterSalesOperationResultVO = {
  caseId: number
  caseNo: string
  beforeStatus?: number
  beforeStatusText?: string
  afterStatus?: number
  afterStatusText?: string
  version?: number
  operationTime?: string
  message?: string
}
