import request from '@/axios'
import type {
  AdminRunnerApplicationApproveRequest,
  AdminRunnerApplicationDetailVO,
  AdminRunnerApplicationPageQueryParams,
  AdminRunnerApplicationPageVO,
  AdminRunnerApplicationRejectRequest,
  PageResult
} from './types'

/**
 * 查询跑腿员申请列表。
 */
export const getAdminRunnerApplicationPageApi = (
  params: AdminRunnerApplicationPageQueryParams
): Promise<IResponse<PageResult<AdminRunnerApplicationPageVO>>> => {
  return request.get({
    url: '/runner/applications',
    params
  })
}

/**
 * 查询跑腿员申请详情。
 */
export const getAdminRunnerApplicationDetailApi = (
  applicationId: number
): Promise<IResponse<AdminRunnerApplicationDetailVO>> => {
  return request.get({
    url: `/runner/applications/${applicationId}`
  })
}

/**
 * 审核通过跑腿员申请。
 */
export const approveAdminRunnerApplicationApi = (
  applicationId: number,
  data?: AdminRunnerApplicationApproveRequest
): Promise<IResponse<boolean>> => {
  return request.post({
    url: `/runner/applications/${applicationId}/approve`,
    data: data || {}
  })
}

/**
 * 审核拒绝跑腿员申请。
 */
export const rejectAdminRunnerApplicationApi = (
  applicationId: number,
  data: AdminRunnerApplicationRejectRequest
): Promise<IResponse<boolean>> => {
  return request.post({
    url: `/runner/applications/${applicationId}/reject`,
    data
  })
}
