import request from '@/axios'
import type {
  AdminCloseOrderRequest,
  AdminForceCancelOrderRequest,
  AdminForceCompleteOrderRequest,
  AdminInterveneOrderRequest,
  AdminOrderOperationVO,
  AdminOrderPageQueryParams,
  AdminOrderPageVO,
  OrderAdminDetailVO,
  OrderStatusLogVO,
  PageResult
} from './types'

export const getAdminOrderPageApi = (
  params: AdminOrderPageQueryParams
): Promise<IResponse<PageResult<AdminOrderPageVO>>> => {
  return request.get({
    url: '/orders',
    params
  })
}

export const getAdminOrderDetailApi = (orderId: number): Promise<IResponse<OrderAdminDetailVO>> => {
  return request.get({
    url: `/orders/${orderId}`
  })
}

export const getAdminOrderStatusLogsApi = (
  orderId: number
): Promise<IResponse<OrderStatusLogVO[]>> => {
  return request.get({
    url: `/orders/${orderId}/status-logs`
  })
}

export const interveneAdminOrderApi = (
  orderId: number,
  data: AdminInterveneOrderRequest
): Promise<IResponse<AdminOrderOperationVO>> => {
  return request.post({
    url: `/orders/${orderId}/intervene`,
    data
  })
}

export const forceCancelAdminOrderApi = (
  orderId: number,
  data: AdminForceCancelOrderRequest
): Promise<IResponse<AdminOrderOperationVO>> => {
  return request.post({
    url: `/orders/${orderId}/force-cancel`,
    data
  })
}

export const forceCompleteAdminOrderApi = (
  orderId: number,
  data: AdminForceCompleteOrderRequest
): Promise<IResponse<AdminOrderOperationVO>> => {
  return request.post({
    url: `/orders/${orderId}/force-complete`,
    data
  })
}

export const closeAdminOrderApi = (
  orderId: number,
  data: AdminCloseOrderRequest
): Promise<IResponse<AdminOrderOperationVO>> => {
  return request.post({
    url: `/orders/${orderId}/close`,
    data
  })
}
