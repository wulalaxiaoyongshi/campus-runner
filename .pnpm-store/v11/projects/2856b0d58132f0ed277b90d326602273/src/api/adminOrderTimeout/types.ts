export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type OrderTimeoutRuleVO = {
  id: number
  schoolId?: number
  campusId?: number
  ruleCode?: string
  ruleName?: string
  triggerOrderStatus?: number
  triggerOrderStatusText?: string
  triggerPayStatus?: number
  triggerPayStatusText?: string
  triggerFundStatus?: number
  triggerFundStatusText?: string
  timeoutMinutes?: number
  timeoutAction?: number
  timeoutActionText?: string
  ruleStatus?: number
  ruleStatusText?: string
  mqTopic?: string
  mqTag?: string
  maxRetryCount?: number
  remark?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type OrderTimeoutRuleUpdateRequest = {
  requestId: string
  timeoutMinutes: number
  timeoutAction: number
  ruleStatus: number
  maxRetryCount: number
  mqTopic?: string
  mqTag?: string
  remark?: string
}

export type OrderTimeoutTaskPageQueryParams = {
  pageNo: number
  pageSize: number
  taskNo?: string
  ruleCode?: string
  orderNo?: string
  userId?: number
  taskStatus?: number
  timeoutAction?: number
  onlyUnfinished?: boolean
  beginTime?: string
  endTime?: string
}

export type OrderTimeoutTaskPageVO = {
  taskId: number
  taskNo?: string
  ruleCode?: string
  orderId?: number
  orderNo?: string
  userId?: number
  runnerId?: number
  timeoutMinutes?: number
  timeoutTime?: string
  timeoutAction?: number
  timeoutActionText?: string
  taskStatus?: number
  taskStatusText?: string
  processTime?: string
  processResult?: string
  failReason?: string
  retryCount?: number
  maxRetryCount?: number
  nextRetryTime?: string
  rocketmqTopic?: string
  rocketmqTag?: string
  rocketmqMessageId?: string
  createTime?: string
  updateTime?: string
}

export type OutboxEventVO = {
  eventId?: number
  eventNo?: string
  eventKey?: string
  eventType?: string
  aggregateType?: string
  aggregateId?: number
  aggregateNo?: string
  mqTopic?: string
  mqTag?: string
  mqKeys?: string
  eventStatus?: number
  eventStatusText?: string
  scheduledTime?: string
  publishedTime?: string
  retryCount?: number
  maxRetryCount?: number
  nextRetryTime?: string
  rocketmqMessageId?: string
  failReason?: string
}

export type OrderTimeoutTaskDetailVO = OrderTimeoutTaskPageVO & {
  schoolId?: number
  campusId?: number
  originOrderStatus?: number
  originOrderStatusText?: string
  originPayStatus?: number
  originPayStatusText?: string
  originFundStatus?: number
  originFundStatusText?: string
  outboxEventId?: number
  cancelUser?: number
  cancelTime?: string
  cancelReason?: string
  version?: number
  outboxEvent?: OutboxEventVO
}

export type TimeoutCompensationScanRequest = {
  requestId: string
  beginTime?: string
  endTime?: string
  limit?: number
  remark?: string
}

export type TimeoutCompensationScanResultVO = {
  beginTime?: string
  endTime?: string
  scannedCount?: number
  republishedCount?: number
  skippedCount?: number
  failedCount?: number
  taskIds?: number[]
  message?: string
}

export type TimeoutTaskRetryRequest = {
  requestId: string
  remark?: string
}

export type TimeoutTaskCancelRequest = {
  requestId: string
  cancelReason: string
}

export type OrderTimeoutOperationResultVO = {
  taskId: number
  taskNo?: string
  orderId?: number
  orderNo?: string
  taskStatus?: number
  taskStatusText?: string
  version?: number
  operationTime?: string
  message?: string
}
