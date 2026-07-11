export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminCancelRequestPageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  cancelNo?: string
  orderNo?: string
  requesterType?: number
  requesterId?: number
  cancelReasonType?: number
  cancelStatus?: number
  beginTime?: string
  endTime?: string
}

export type AdminCancelRequestPageVO = {
  cancelRequestId: number
  schoolId?: number
  campusId?: number
  cancelNo: string
  orderId: number
  orderNo: string
  requesterType?: number
  requesterTypeText?: string
  requesterId?: number
  cancelReasonType?: number
  cancelReasonTypeText?: string
  cancelReason?: string
  cancelStatus?: number
  cancelStatusText?: string
  handleUser?: number
  handleTime?: string
  handleResult?: string
  orderStatus?: number
  orderStatusText?: string
  payStatus?: number
  payStatusText?: string
  fundStatus?: number
  fundStatusText?: string
  runnerId?: number
  createTime?: string
  updateTime?: string
}

export type AdminCancelRequestHandleAction = 'AGREE' | 'REJECT'

export type AdminCancelRequestHandleRequest = {
  requestId: string
  handleAction: AdminCancelRequestHandleAction
  handleResult: string
}

export type AdminCancelRequestHandleVO = {
  cancelRequestId: number
  cancelNo: string
  orderId: number
  orderNo: string
  handleAction?: string
  cancelStatus?: number
  cancelStatusText?: string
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
  handleUser?: number
  handleTime?: string
  handleResult?: string
}
