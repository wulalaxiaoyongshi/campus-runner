import request from '@/axios'
import type {
  AdminCancelRequestHandleRequest,
  AdminCancelRequestHandleVO,
  AdminCancelRequestPageQueryParams,
  AdminCancelRequestPageVO,
  PageResult
} from './types'

export const getAdminCancelRequestPageApi = (
  params: AdminCancelRequestPageQueryParams
): Promise<IResponse<PageResult<AdminCancelRequestPageVO>>> => {
  return request.get({
    url: '/order-cancel-requests',
    params
  })
}

export const handleAdminCancelRequestApi = (
  cancelRequestId: number,
  data: AdminCancelRequestHandleRequest
): Promise<IResponse<AdminCancelRequestHandleVO>> => {
  return request.post({
    url: `/order-cancel-requests/${cancelRequestId}/handle`,
    data
  })
}
