export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminOrderPageQueryParams = {
  pageNo: number
  pageSize: number
  orderNo?: string
  userId?: number
  runnerId?: number
  categoryId?: number
  orderStatus?: number
  payStatus?: number
  fundStatus?: number
  contactPhone?: string
  beginTime?: string
  endTime?: string
}

export type AdminOrderPageVO = {
  orderId: number
  orderNo: string
  schoolId: number
  campusId: number
  userId: number
  runnerId?: number
  categoryId: number
  categoryCode?: string
  categoryName?: string
  pickupLocationName?: string
  deliveryLocationName?: string
  contactName?: string
  contactPhone?: string
  orderAmount?: number | string
  platformCommissionAmount?: number | string
  runnerIncomeAmount?: number | string
  orderStatus?: number
  orderStatusText?: string
  payStatus?: number
  payStatusText?: string
  fundStatus?: number
  fundStatusText?: string
  createTime?: string
  payTime?: string
  acceptTime?: string
  completeTime?: string
  cancelTime?: string
}

export type OrderDetailVO = {
  orderId: number
  schoolId: number
  campusId: number
  orderNo: string
  requestId?: string
  userId: number
  runnerId?: number
  categoryId: number
  categoryCode?: string
  categoryName?: string
  pickupLocationId?: number
  pickupLocationName?: string
  pickupAddressDetail?: string
  pickupCodeMasked?: string
  deliveryLocationId: number
  deliveryLocationName?: string
  deliveryAddressDetail?: string
  contactName?: string
  contactPhone?: string
  itemDescription?: string
  orderRemark?: string
  orderAmount?: number | string
  commissionRateSnapshot?: number | string
  platformCommissionAmount?: number | string
  runnerIncomeAmount?: number | string
  orderStatus?: number
  orderStatusText?: string
  payStatus?: number
  payStatusText?: string
  fundStatus?: number
  fundStatusText?: string
  expectDeliveryTime?: string
  createTime?: string
  updateTime?: string
  payTime?: string
  acceptTime?: string
  pickupTime?: string
  deliveryStartTime?: string
  deliveredTime?: string
  completeTime?: string
  cancelTime?: string
  cancelReason?: string
  closeReason?: string
  statusLogs?: OrderStatusLogVO[]
}

export type OrderAdminDetailVO = {
  order?: OrderDetailVO
  payments?: PaymentBriefVO[]
  refunds?: RefundBriefVO[]
  statusLogs?: OrderStatusLogVO[]
}

export type OrderStatusLogVO = {
  logId: number
  orderId: number
  orderNo: string
  fromStatus?: number
  fromStatusText?: string
  toStatus?: number
  toStatusText?: string
  eventType?: number
  eventTypeText?: string
  operatorType?: number
  operatorTypeText?: string
  operatorId?: number
  operationDesc?: string
  reason?: string
  createTime?: string
}

export type PaymentBriefVO = {
  paymentId: number
  payNo?: string
  outTradeNo?: string
  payChannel?: number
  payChannelText?: string
  payAmount?: number | string
  payStatus?: number
  payStatusText?: string
  payTime?: string
  createTime?: string
}

export type RefundBriefVO = {
  refundId: number
  refundNo?: string
  outRefundNo?: string
  refundChannel?: number
  refundChannelText?: string
  refundAmount?: number | string
  refundStatus?: number
  refundStatusText?: string
  refundReason?: string
  refundTime?: string
  createTime?: string
}

export type AdminInterveneOrderRequest = {
  requestId: string
  reason: string
}

export type AdminForceCancelOrderRequest = {
  requestId: string
  refundFlag: boolean
  cancelReason: string
}

export type AdminForceCompleteOrderRequest = {
  requestId: string
  completeReason: string
}

export type AdminCloseOrderRequest = {
  requestId: string
  closeReason: string
}

export type AdminOrderOperationVO = {
  orderId: number
  orderNo: string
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
  operationTime?: string
  operationDesc?: string
}
