import request from '@/axios'
import type {
  AdminRunnerPageQueryParams,
  AdminRunnerPageVO,
  AdminRunnerStatusUpdateRequest,
  PageResult
} from './types'

/**
 * 查询跑腿员列表。
 */
export const getAdminRunnerPageApi = (
  params: AdminRunnerPageQueryParams
): Promise<IResponse<PageResult<AdminRunnerPageVO>>> => {
  return request.get({
    url: '/runners',
    params
  })
}

/**
 * 冻结或解冻跑腿员。
 */
export const updateAdminRunnerStatusApi = (
  runnerId: number,
  data: AdminRunnerStatusUpdateRequest
): Promise<IResponse<boolean>> => {
  return request.patch({
    url: `/runners/${runnerId}/status`,
    data
  })
}
