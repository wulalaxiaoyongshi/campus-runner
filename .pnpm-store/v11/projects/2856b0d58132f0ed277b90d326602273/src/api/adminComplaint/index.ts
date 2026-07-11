import request from '@/axios'
import type {
  AdminComplaintDetailVO,
  AdminComplaintHandleRequest,
  AdminComplaintHandleVO,
  AdminComplaintPageQueryParams,
  AdminComplaintPageVO,
  PageResult
} from './types'

export const getAdminComplaintPageApi = (
  params: AdminComplaintPageQueryParams
): Promise<IResponse<PageResult<AdminComplaintPageVO>>> => {
  return request.get({
    url: '/complaints',
    params
  })
}

export const getAdminComplaintDetailApi = (
  complaintId: number
): Promise<IResponse<AdminComplaintDetailVO>> => {
  return request.get({
    url: `/complaints/${complaintId}`
  })
}

export const handleAdminComplaintApi = (
  complaintId: number,
  data: AdminComplaintHandleRequest
): Promise<IResponse<AdminComplaintHandleVO>> => {
  return request.post({
    url: `/complaints/${complaintId}/handle`,
    data
  })
}
