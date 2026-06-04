/**
 * 后台地点管理接口。
 */

import request from '@/axios'
import type {
  AdminLocationQueryParams,
  AdminLocationVO,
  LocationCreateRequest,
  LocationStatusUpdateRequest,
  LocationUpdateRequest
} from './types'

/**
 * 查询地点列表。
 */
export const getAdminLocationListApi = (
  params?: AdminLocationQueryParams
): Promise<IResponse<AdminLocationVO[]>> => {
  return request.get({
    url: '/locations',
    params
  })
}

/**
 * 新增地点。
 */
export const createAdminLocationApi = (
  data: LocationCreateRequest
): Promise<IResponse<boolean>> => {
  return request.post({
    url: '/locations',
    data
  })
}

/**
 * 修改地点。
 */
export const updateAdminLocationApi = (
  locationId: number,
  data: LocationUpdateRequest
): Promise<IResponse<boolean>> => {
  return request.put({
    url: `/locations/${locationId}`,
    data
  })
}

/**
 * 删除地点。
 */
export const deleteAdminLocationApi = (locationId: number): Promise<IResponse<boolean>> => {
  return request.delete({
    url: `/locations/${locationId}`
  })
}

/**
 * 启用或禁用地点。
 */
export const updateAdminLocationStatusApi = (
  locationId: number,
  data: LocationStatusUpdateRequest
): Promise<IResponse<boolean>> => {
  return request.patch({
    url: `/locations/${locationId}/status`,
    data
  })
}
