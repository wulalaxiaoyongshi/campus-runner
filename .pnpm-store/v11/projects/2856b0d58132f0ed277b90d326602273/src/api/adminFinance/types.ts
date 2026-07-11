export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminFinancePageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  beginTime?: string
  endTime?: string
}

export type AdminPaymentPageQueryParams = AdminFinancePageQueryParams & {
  payNo?: string
  outTradeNo?: string
  orderNo?: string
  userId?: number
  payChannel?: number
  payStatus?: number
}

export type AdminRefundPageQueryParams = AdminFinancePageQueryParams & {
  refundNo?: string
  outRefundNo?: string
  orderNo?: string
  userId?: number
  refundChannel?: number
  refundStatus?: number
}

export type AdminOrderFundPageQueryParams = AdminFinancePageQueryParams & {
  orderNo?: string
  userId?: number
  runnerId?: number
  fundStatus?: number
}

export type AdminPlatformIncomePageQueryParams = AdminFinancePageQueryParams & {
  incomeNo?: string
  orderNo?: string
  userId?: number
  runnerId?: number
  incomeStatus?: number
}

export type AdminPaymentPageVO = {
  paymentId: number
  schoolId?: number
  campusId?: number
  payNo: string
  outTradeNo?: string
  orderId: number
  orderNo: string
  userId: number
  payChannel?: number
  payChannelText?: string
  payAmount?: number | string
  payStatus?: number
  payStatusText?: string
  transactionId?: string
  requestId?: string
  notifyStatus?: number
  notifyCount?: number
  lastNotifyTime?: string
  payTime?: string
  expireTime?: string
  createTime?: string
}

export type AdminRefundPageVO = {
  refundId: number
  schoolId?: number
  campusId?: number
  refundNo: string
  outRefundNo?: string
  orderId: number
  orderNo: string
  paymentId?: number
  payNo?: string
  userId: number
  refundChannel?: number
  refundChannelText?: string
  refundAmount?: number | string
  refundStatus?: number
  refundStatusText?: string
  refundReason?: string
  requestId?: string
  transactionRefundId?: string
  notifyStatus?: number
  notifyCount?: number
  lastNotifyTime?: string
  refundTime?: string
  createTime?: string
}

export type AdminOrderFundPageVO = {
  fundRecordId: number
  schoolId?: number
  campusId?: number
  orderId: number
  orderNo: string
  userId: number
  runnerId?: number
  orderAmount?: number | string
  frozenAmount?: number | string
  runnerIncomeAmount?: number | string
  platformCommissionAmount?: number | string
  commissionRateSnapshot?: number | string
  fundStatus?: number
  fundStatusText?: string
  freezeTime?: string
  settleTime?: string
  refundTime?: string
  closeTime?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type AdminPlatformIncomePageVO = {
  platformIncomeId: number
  schoolId?: number
  campusId?: number
  incomeNo: string
  orderId: number
  orderNo: string
  userId: number
  runnerId?: number
  orderAmount?: number | string
  commissionRate?: number | string
  incomeAmount?: number | string
  incomeStatus?: number
  incomeStatusText?: string
  incomeTime?: string
  remark?: string
  createTime?: string
}
