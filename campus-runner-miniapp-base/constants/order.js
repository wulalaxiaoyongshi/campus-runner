/**
 * 订单状态、支付状态和取消原因常量。
 *
 * 数值与后端 AppOrderController 使用的订单枚举保持一致。
 */

const ORDER_STATUS = {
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
}

const ORDER_PAY_STATUS = {
  UNPAID: 0,
  PAID: 1,
  REFUNDED: 2,
  PAY_CLOSED: 3
}

const ORDER_FUND_STATUS = {
  UNFROZEN: 0,
  FROZEN: 1,
  SETTLED: 2,
  REFUNDED: 3,
  CLOSED: 4
}

const ORDER_STATUS_TABS = [
  { label: '全部', value: '' },
  { label: '待支付', value: ORDER_STATUS.WAIT_PAY },
  { label: '待接单', value: ORDER_STATUS.WAIT_ACCEPT },
  { label: '已接单', value: ORDER_STATUS.ACCEPTED },
  { label: '配送中', value: ORDER_STATUS.DELIVERING },
  { label: '待确认', value: ORDER_STATUS.WAIT_CONFIRM },
  { label: '已完成', value: ORDER_STATUS.COMPLETED },
  { label: '已取消', value: ORDER_STATUS.CANCELED }
]

const RUNNER_ORDER_TABS = [
  { label: '全部', value: '' },
  { label: '取件', value: ORDER_STATUS.ACCEPTED },
  { label: '配送', value: ORDER_STATUS.DELIVERING },
  { label: '确认', value: ORDER_STATUS.WAIT_CONFIRM },
  { label: '完成', value: ORDER_STATUS.COMPLETED },
  { label: '处理中', value: ORDER_STATUS.PLATFORM_PROCESSING }
]

const ORDER_STATUS_MAP = {
  0: '待支付',
  1: '待接单',
  2: '已接单',
  3: '已取件',
  4: '配送中',
  5: '待确认',
  6: '已完成',
  7: '已取消',
  8: '投诉处理中',
  9: '平台处理中',
  10: '已关闭'
}

const PAY_STATUS_MAP = {
  0: '未支付',
  1: '已支付',
  2: '已退款',
  3: '支付关闭'
}

const FUND_STATUS_MAP = {
  0: '未冻结',
  1: '已冻结',
  2: '已结算',
  3: '已退款',
  4: '已关闭'
}

const CANCEL_REASON_OPTIONS = [
  { label: '其他', value: 0 },
  { label: '不需要了', value: 1 },
  { label: '信息填写错误', value: 2 },
  { label: '等待太久', value: 3 },
  { label: '跑腿员无法配送', value: 4 },
  { label: '异常情况', value: 5 }
]

function getOrderStatusText(order) {
  if (!order) return '-'
  return order.orderStatusText || ORDER_STATUS_MAP[order.orderStatus] || '-'
}

function getPayStatusText(order) {
  if (!order) return '-'
  return order.payStatusText || PAY_STATUS_MAP[order.payStatus] || '-'
}

function getFundStatusText(order) {
  if (!order) return '-'
  return order.fundStatusText || FUND_STATUS_MAP[order.fundStatus] || '-'
}

function canMockPay(order) {
  return (
    order &&
    order.orderStatus === ORDER_STATUS.WAIT_PAY &&
    order.payStatus === ORDER_PAY_STATUS.UNPAID
  )
}

function canCancel(order) {
  return (
    order &&
    (order.orderStatus === ORDER_STATUS.WAIT_PAY ||
      order.orderStatus === ORDER_STATUS.WAIT_ACCEPT)
  )
}

function canConfirm(order) {
  return (
    order &&
    order.orderStatus === ORDER_STATUS.WAIT_CONFIRM &&
    order.payStatus === ORDER_PAY_STATUS.PAID
  )
}

function canComplain(order) {
  return (
    order &&
    order.orderStatus === ORDER_STATUS.WAIT_CONFIRM &&
    order.payStatus === ORDER_PAY_STATUS.PAID &&
    order.fundStatus === ORDER_FUND_STATUS.FROZEN &&
    !!order.deliveredTime
  )
}

function canRunnerAccept(order) {
  return order && order.orderStatus === ORDER_STATUS.WAIT_ACCEPT
}

function canRunnerPickup(order) {
  return order && order.orderStatus === ORDER_STATUS.ACCEPTED
}

function canRunnerStartDelivery(order) {
  return order && order.orderStatus === ORDER_STATUS.PICKED_UP
}

function canRunnerDelivered(order) {
  return order && order.orderStatus === ORDER_STATUS.DELIVERING
}

function canRunnerRequestCancel(order) {
  return (
    order &&
    (order.orderStatus === ORDER_STATUS.ACCEPTED ||
      order.orderStatus === ORDER_STATUS.PICKED_UP ||
      order.orderStatus === ORDER_STATUS.DELIVERING)
  )
}

function getOrderStatusClass(order) {
  const status = order && order.orderStatus

  if (status === ORDER_STATUS.COMPLETED) return 'status-success'
  if (status === ORDER_STATUS.CANCELED || status === ORDER_STATUS.CLOSED) return 'status-muted'
  if (status === ORDER_STATUS.COMPLAINT_PROCESSING || status === ORDER_STATUS.PLATFORM_PROCESSING) return 'status-warning'
  if (status === ORDER_STATUS.WAIT_PAY) return 'status-danger'

  return 'status-primary'
}

module.exports = {
  ORDER_STATUS,
  ORDER_PAY_STATUS,
  ORDER_FUND_STATUS,
  ORDER_STATUS_TABS,
  RUNNER_ORDER_TABS,
  CANCEL_REASON_OPTIONS,
  getOrderStatusText,
  getPayStatusText,
  getFundStatusText,
  canMockPay,
  canCancel,
  canConfirm,
  canComplain,
  canRunnerAccept,
  canRunnerPickup,
  canRunnerStartDelivery,
  canRunnerDelivered,
  canRunnerRequestCancel,
  getOrderStatusClass
}
