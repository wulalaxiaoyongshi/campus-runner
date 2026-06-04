/**
 * 后台分类管理接口。
 */

import request from '@/axios'
import type {
  AdminCategoryQueryParams,
  AdminCategoryVO,
  CategoryCreateRequest,
  CategoryStatusUpdateRequest,
  CategoryUpdateRequest
} from './types'

/**
 * 查询分类列表。
 */
export const getAdminCategoryListApi = (
  params?: AdminCategoryQueryParams
): Promise<IResponse<AdminCategoryVO[]>> => {
  return request.get({
    url: '/categories',
    params
  })
}

/**
 * 新增分类。
 */
export const createAdminCategoryApi = (
  data: CategoryCreateRequest
): Promise<IResponse<boolean>> => {
  return request.post({
    url: '/categories',
    data
  })
}

/**
 * 修改分类。
 */
export const updateAdminCategoryApi = (
  categoryId: number,
  data: CategoryUpdateRequest
): Promise<IResponse<boolean>> => {
  return request.put({
    url: `/categories/${categoryId}`,
    data
  })
}

/**
 * 删除分类。
 */
export const deleteAdminCategoryApi = (categoryId: number): Promise<IResponse<boolean>> => {
  return request.delete({
    url: `/categories/${categoryId}`
  })
}

/**
 * 启用或禁用分类。
 */
export const updateAdminCategoryStatusApi = (
  categoryId: number,
  data: CategoryStatusUpdateRequest
): Promise<IResponse<boolean>> => {
  return request.patch({
    url: `/categories/${categoryId}/status`,
    data
  })
}
