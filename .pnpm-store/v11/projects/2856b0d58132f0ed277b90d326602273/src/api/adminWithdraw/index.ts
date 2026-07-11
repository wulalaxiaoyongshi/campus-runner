import request from '@/axios'
import type {
  AdminWithdrawDetailVO,
  AdminWithdrawOperationVO,
  AdminWithdrawPageQueryParams,
  AdminWithdrawPageVO,
  PageResult,
  WithdrawApproveRequest,
  WithdrawRejectRequest
} from './types'

export const getAdminWithdrawPageApi = (
  params: AdminWithdrawPageQueryParams
): Promise<IResponse<PageResult<AdminWithdrawPageVO>>> => {
  return request.get({
    url: '/withdraws',
    params
  })
}

export const getAdminWithdrawDetailApi = (
  withdrawId: number
): Promise<IResponse<AdminWithdrawDetailVO>> => {
  return request.get({
    url: `/withdraws/${withdrawId}`
  })
}

export const approveAdminWithdrawApi = (
  withdrawId: number,
  data: WithdrawApproveRequest
): Promise<IResponse<AdminWithdrawOperationVO>> => {
  return request.post({
    url: `/withdraws/${withdrawId}/approve`,
    data
  })
}

export const rejectAdminWithdrawApi = (
  withdrawId: number,
  data: WithdrawRejectRequest
): Promise<IResponse<AdminWithdrawOperationVO>> => {
  return request.post({
    url: `/withdraws/${withdrawId}/reject`,
    data
  })
}
