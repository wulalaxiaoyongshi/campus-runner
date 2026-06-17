import request from '@/axios'
import type {
  AdminAuditLogPageQueryParams,
  AdminAuditLogPageVO,
  AdminLoginLogPageQueryParams,
  AdminLoginLogPageVO,
  PageResult
} from './types'

export const getAdminAuditLogPageApi = (
  params: AdminAuditLogPageQueryParams
): Promise<IResponse<PageResult<AdminAuditLogPageVO>>> => {
  return request.get({
    url: '/audit-logs',
    params
  })
}

export const getAdminLoginLogPageApi = (
  params: AdminLoginLogPageQueryParams
): Promise<IResponse<PageResult<AdminLoginLogPageVO>>> => {
  return request.get({
    url: '/login-logs',
    params
  })
}
