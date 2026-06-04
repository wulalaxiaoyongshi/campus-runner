/**
 * 后台文件管理接口。
 *
 * 对应后端：
 * GET /admin-api/v1/files
 * GET /admin-api/v1/files/{fileId}/preview
 */

import request from '@/axios'
import type { AxiosResponse } from 'axios'
import type { AdminFilePageQueryParams, AdminFileVO, PageResult } from './types'

/**
 * 后台文件分页查询。
 *
 * @param params 查询参数
 */
export const getAdminFilePageApi = (
  params: AdminFilePageQueryParams
): Promise<IResponse<PageResult<AdminFileVO>>> => {
  return request.get({
    url: '/files',
    params
  })
}

/**
 * 后台文件预览。
 *
 * 注意：
 * 预览接口返回的是文件流，不是 Result<T>。
 * axios 响应拦截器里 responseType === 'blob' 时会直接返回 AxiosResponse。
 *
 * @param fileId 文件 ID
 */
export const previewAdminFileApi = (fileId: number): Promise<AxiosResponse<Blob>> => {
  return request.get({
    url: `/files/${fileId}/preview`,
    responseType: 'blob'
  }) as Promise<AxiosResponse<Blob>>
}
