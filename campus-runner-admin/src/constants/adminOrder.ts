import type { AdminOrderPageVO, OrderDetailVO } from '@/api/adminOrder/types'

export const ORDER_STATUS = {
  WAIT_PAY: 0,
  WAIT_ACCEPT: 1,
  ACCEPTED: 2,
  PICKED_UP: 3,
  DELIVERING: 4,
  WAIT_CONFIRM: 5,
  COMPLETED: 6,
  CANCELED: 7,
  COMPLAINT_PROCESSING: 8,
  PLATFORM_PROCESSING: 9,
  CLOSED: 10
} as const

export const ORDER_PAY_STATUS = {
  UNPAID: 0,
  PAID: 1,
  REFUNDED: 2,
  PAY_CLOSED: 3
} as const

export const ORDER_FUND_STATUS = {
  UNFROZEN: 0,
  FROZEN: 1,
  SETTLED: 2,
  REFUNDED: 3,
  CLOSED: 4
} as const

export const ORDER_STATUS_OPTIONS = [
  { label: '待支付', value: ORDER_STATUS.WAIT_PAY },
  { label: '待接单', value: ORDER_STATUS.WAIT_ACCEPT },
  { label: '已接单', value: ORDER_STATUS.ACCEPTED },
  { label: '已取件', value: ORDER_STATUS.PICKED_UP },
  { label: '配送中', value: ORDER_STATUS.DELIVERING },
  { label: '待确认', value: ORDER_STATUS.WAIT_CONFIRM },
  { label: '已完成', value: ORDER_STATUS.COMPLETED },
  { label: '已取消', value: ORDER_STATUS.CANCELED },
  { label: '投诉处理中', value: ORDER_STATUS.COMPLAINT_PROCESSING },
  { label: '平台处理中', value: ORDER_STATUS.PLATFORM_PROCESSING },
  { label: '已关闭', value: ORDER_STATUS.CLOSED }
]

export const ORDER_PAY_STATUS_OPTIONS = [
  { label: '未支付', value: ORDER_PAY_STATUS.UNPAID },
  { label: '已支付', value: ORDER_PAY_STATUS.PAID },
  { label: '已退款', value: ORDER_PAY_STATUS.REFUNDED },
  { label: '支付关闭', value: ORDER_PAY_STATUS.PAY_CLOSED }
]

export const ORDER_FUND_STATUS_OPTIONS = [
  { label: '未冻结', value: ORDER_FUND_STATUS.UNFROZEN },
  { label: '已冻结', value: ORDER_FUND_STATUS.FROZEN },
  { label: '已结算', value: ORDER_FUND_STATUS.SETTLED },
  { label: '已退款', value: ORDER_FUND_STATUS.REFUNDED },
  { label: '已关闭', value: ORDER_FUND_STATUS.CLOSED }
]

export type OrderOperationType = 'intervene' | 'forceCancel' | 'forceComplete' | 'close'

export const ORDER_OPERATION_CONFIG: Record<
  OrderOperationType,
  {
    title: string
    permission: string
    reasonField: 'reason' | 'cancelReason' | 'completeReason' | 'closeReason'
    reasonLabel: string
    confirmText: string
    alertType: 'info' | 'warning' | 'success' | 'error'
    alertTitle: string
  }
> = {
  intervene: {
    title: '管理员介入',
    permission: 'order:intervene',
    reasonField: 'reason',
    reasonLabel: '介入原因',
    confirmText: '确认介入',
    alertType: 'warning',
    alertTitle: '介入后订单将进入平台处理中，后续需要由管理员继续处理。'
  },
  forceCancel: {
    title: '强制取消',
    permission: 'order:force-cancel',
    reasonField: 'cancelReason',
    reasonLabel: '取消原因',
    confirmText: '确认取消',
    alertType: 'error',
    alertTitle: '强制取消会改变订单状态；已支付订单必须勾选退款。'
  },
  forceComplete: {
    title: '强制完成',
    permission: 'order:force-complete',
    reasonField: 'completeReason',
    reasonLabel: '完成原因',
    confirmText: '确认完成',
    alertType: 'warning',
    alertTitle: '强制完成会触发订单完成与资金结算，只有满足后端条件的订单可成功。'
  },
  close: {
    title: '关闭订单',
    permission: 'order:close',
    reasonField: 'closeReason',
    reasonLabel: '关闭原因',
    confirmText: '确认关闭',
    alertType: 'warning',
    alertTitle: '关闭订单只适用于待支付或已取消且资金已处理完成的订单。'
  }
}

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const getOrderStatusText = (
  row?: Pick<AdminOrderPageVO | OrderDetailVO, 'orderStatus' | 'orderStatusText'> | null
) => row?.orderStatusText || getOptionLabel(ORDER_STATUS_OPTIONS, row?.orderStatus)

export const getPayStatusText = (
  row?: Pick<AdminOrderPageVO | OrderDetailVO, 'payStatus' | 'payStatusText'> | null
) => row?.payStatusText || getOptionLabel(ORDER_PAY_STATUS_OPTIONS, row?.payStatus)

export const getFundStatusText = (
  row?: Pick<AdminOrderPageVO | OrderDetailVO, 'fundStatus' | 'fundStatusText'> | null
) => row?.fundStatusText || getOptionLabel(ORDER_FUND_STATUS_OPTIONS, row?.fundStatus)

export const getOrderStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === ORDER_STATUS.COMPLETED) return 'success'
  if (status === ORDER_STATUS.CANCELED || status === ORDER_STATUS.CLOSED) return 'info'
  if (status === ORDER_STATUS.PLATFORM_PROCESSING || status === ORDER_STATUS.COMPLAINT_PROCESSING) {
    return 'danger'
  }
  if (status === ORDER_STATUS.WAIT_PAY || status === ORDER_STATUS.WAIT_CONFIRM) return 'warning'
  return 'info'
}

export const getPayStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === ORDER_PAY_STATUS.PAID) return 'success'
  if (status === ORDER_PAY_STATUS.UNPAID) return 'warning'
  if (status === ORDER_PAY_STATUS.REFUNDED) return 'info'
  return 'info'
}

export const getFundStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === ORDER_FUND_STATUS.SETTLED) return 'success'
  if (status === ORDER_FUND_STATUS.FROZEN) return 'warning'
  if (status === ORDER_FUND_STATUS.REFUNDED || status === ORDER_FUND_STATUS.CLOSED) return 'info'
  return 'info'
}

export const isTerminalOrder = (status?: number | null) => {
  return (
    status === ORDER_STATUS.COMPLETED ||
    status === ORDER_STATUS.CANCELED ||
    status === ORDER_STATUS.CLOSED
  )
}

export const canInterveneOrder = (order?: AdminOrderPageVO | OrderDetailVO | null) => {
  return (
    !!order &&
    !isTerminalOrder(order.orderStatus) &&
    order.orderStatus !== ORDER_STATUS.PLATFORM_PROCESSING
  )
}

export const canForceCancelOrder = (order?: AdminOrderPageVO | OrderDetailVO | null) => {
  return (
    !!order &&
    order.orderStatus !== ORDER_STATUS.COMPLETED &&
    order.orderStatus !== ORDER_STATUS.CLOSED &&
    order.orderStatus !== ORDER_STATUS.CANCELED
  )
}

export const canForceCompleteOrder = (order?: AdminOrderPageVO | OrderDetailVO | null) => {
  return (
    !!order &&
    order.orderStatus !== ORDER_STATUS.CANCELED &&
    order.orderStatus !== ORDER_STATUS.CLOSED &&
    order.payStatus === ORDER_PAY_STATUS.PAID &&
    !!order.runnerId
  )
}

export const canCloseOrder = (order?: AdminOrderPageVO | OrderDetailVO | null) => {
  if (!order) return false

  if (order.orderStatus === ORDER_STATUS.WAIT_PAY) {
    return true
  }

  if (order.orderStatus !== ORDER_STATUS.CANCELED) {
    return false
  }

  const payFinished =
    order.payStatus === ORDER_PAY_STATUS.REFUNDED || order.payStatus === ORDER_PAY_STATUS.PAY_CLOSED
  const fundFinished =
    order.fundStatus === ORDER_FUND_STATUS.REFUNDED || order.fundStatus === ORDER_FUND_STATUS.CLOSED

  return payFinished && fundFinished
}
