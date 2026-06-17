/**
 * 后台用户管理接口。
 *
 * 对应后端：
 * GET   /admin-api/v1/users
 * GET   /admin-api/v1/users/{userId}
 * PATCH /admin-api/v1/users/{userId}/status
 */

import request from '@/axios'
import type {
  AdminUserDetailVO,
  AdminUserPageQueryParams,
  AdminUserPageVO,
  AdminUserStatusUpdateDTO,
  PageResult
} from './types'

/**
 * 用户分页查询。
 *
 * @param params 查询参数
 */
export const getAdminUserPageApi = (
  params: AdminUserPageQueryParams
): Promise<IResponse<PageResult<AdminUserPageVO>>> => {
  return request.get({
    url: '/users',
    params
  })
}

/**
 * 查询用户详情。
 *
 * @param userId 用户 ID
 */
export const getAdminUserDetailApi = (userId: number): Promise<IResponse<AdminUserDetailVO>> => {
  return request.get({
    url: `/users/${userId}`
  })
}

/**
 * 修改用户状态。
 *
 * @param userId 用户 ID
 * @param data 修改参数
 */
export const updateAdminUserStatusApi = (
  userId: number,
  data: AdminUserStatusUpdateDTO
): Promise<IResponse<AdminUserDetailVO>> => {
  return request.patch({
    url: `/users/${userId}/status`,
    data
  })
}
