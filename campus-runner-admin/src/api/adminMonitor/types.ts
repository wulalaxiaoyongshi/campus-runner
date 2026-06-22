export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminMonitorOverviewVO = {
  totalAlertCount?: number
  newAlertCount?: number
  acknowledgedAlertCount?: number
  resolvedAlertCount?: number
  ignoredAlertCount?: number
  unresolvedAlertCount?: number
  todayNewAlertCount?: number
  seriousAlertCount?: number
  urgentAlertCount?: number
  orderTimeoutAlertCount?: number
  paymentExceptionAlertCount?: number
  withdrawExceptionAlertCount?: number
  complaintBacklogAlertCount?: number
  idempotentExceptionAlertCount?: number
  systemExceptionAlertCount?: number
  aiExceptionAlertCount?: number
  riskExceptionAlertCount?: number
}

export type BusinessAlertPageQueryParams = {
  pageNo: number
  pageSize: number
  alertStatus?: number
  alertLevel?: number
  alertType?: number
  bizType?: string
  bizNo?: string
  keyword?: string
  onlyUnresolved?: boolean
  beginTime?: string
  endTime?: string
}

export type BusinessAlertPageVO = {
  alertId: number
  alertNo?: string
  alertKey?: string
  alertTitle?: string
  alertContent?: string
  alertType?: number
  alertTypeText?: string
  alertLevel?: number
  alertLevelText?: string
  alertStatus?: number
  alertStatusText?: string
  bizType?: string
  bizId?: number
  bizNo?: string
  sourceModule?: string
  triggerRule?: string
  firstTriggerTime?: string
  lastTriggerTime?: string
  triggerCount?: number
  acknowledgeTime?: string
  resolveTime?: string
  createTime?: string
}

export type BusinessAlertDetailVO = BusinessAlertPageVO & {
  schoolId?: number
  campusId?: number
  sourceSystem?: string
  acknowledgeUser?: number
  resolveUser?: number
  resolveRemark?: string
  extraJson?: string
  version?: number
  updateTime?: string
  handleRecords?: AlertHandleRecordVO[]
}

export type AlertHandleRecordVO = {
  id: number
  alertId?: number
  alertNo?: string
  handleType?: number
  handleTypeText?: string
  beforeStatus?: number
  beforeStatusText?: string
  afterStatus?: number
  afterStatusText?: string
  handleUser?: number
  handleUsername?: string
  handleRemark?: string
  requestId?: string
  requestIp?: string
  traceId?: string
  handleTime?: string
}

export type AlertAcknowledgeRequest = {
  requestId: string
  remark?: string
}

export type AlertResolveRequest = {
  requestId: string
  resolveRemark: string
}

export type BusinessAlertHandleResultVO = {
  alertId: number
  alertNo?: string
  alertStatus?: number
  alertStatusText?: string
  version?: number
  handleType?: number
  handleTypeText?: string
  handleTime?: string
  message?: string
}
