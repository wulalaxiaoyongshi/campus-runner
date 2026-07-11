export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminIdempotentPageQueryParams = {
  pageNo: number
  pageSize: number
  bizType?: number
  bizId?: number
  bizNo?: string
  idempotentKey?: string
  processStatus?: number
  onlyTimeoutProcessing?: boolean
  beginTime?: string
  endTime?: string
}

export type AdminIdempotentPageVO = {
  recordId: number
  idempotentKey?: string
  bizType?: number
  bizTypeText?: string
  bizId?: number
  bizNo?: string
  processStatus?: number
  processStatusText?: string
  timeoutProcessing?: boolean
  expireTime?: string
  createTime?: string
  updateTime?: string
}
