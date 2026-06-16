import request from '@/axios'
import type {
  AdminOrderFundPageQueryParams,
  AdminOrderFundPageVO,
  AdminPaymentPageQueryParams,
  AdminPaymentPageVO,
  AdminPlatformIncomePageQueryParams,
  AdminPlatformIncomePageVO,
  AdminRefundPageQueryParams,
  AdminRefundPageVO,
  PageResult
} from './types'

export const getAdminPaymentPageApi = (
  params: AdminPaymentPageQueryParams
): Promise<IResponse<PageResult<AdminPaymentPageVO>>> => {
  return request.get({
    url: '/payment-records',
    params
  })
}

export const getAdminRefundPageApi = (
  params: AdminRefundPageQueryParams
): Promise<IResponse<PageResult<AdminRefundPageVO>>> => {
  return request.get({
    url: '/refund-records',
    params
  })
}

export const getAdminOrderFundPageApi = (
  params: AdminOrderFundPageQueryParams
): Promise<IResponse<PageResult<AdminOrderFundPageVO>>> => {
  return request.get({
    url: '/order-funds',
    params
  })
}

export const getAdminPlatformIncomePageApi = (
  params: AdminPlatformIncomePageQueryParams
): Promise<IResponse<PageResult<AdminPlatformIncomePageVO>>> => {
  return request.get({
    url: '/platform-incomes',
    params
  })
}
