import request from '@/axios'
import type { AdminIdempotentPageQueryParams, AdminIdempotentPageVO, PageResult } from './types'

export const getAdminIdempotentPageApi = (
  params: AdminIdempotentPageQueryParams
): Promise<IResponse<PageResult<AdminIdempotentPageVO>>> => {
  return request.get({
    url: '/idempotent-records',
    params
  })
}
