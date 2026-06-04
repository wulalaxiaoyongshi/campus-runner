/**
 * 后台公告管理接口。
 */

import request from '@/axios'
import type {
  AdminNoticeCreateRequest,
  AdminNoticeDetailVO,
  AdminNoticePageQueryParams,
  AdminNoticePageVO,
  AdminNoticeUpdateRequest,
  PageResult
} from './types'

/**
 * 查询公告分页列表。
 */
export const getAdminNoticePageApi = (
  params: AdminNoticePageQueryParams
): Promise<IResponse<PageResult<AdminNoticePageVO>>> => {
  return request.get({
    url: '/notices',
    params
  })
}

/**
 * 新增公告。
 */
export const createAdminNoticeApi = (
  data: AdminNoticeCreateRequest
): Promise<IResponse<AdminNoticeDetailVO>> => {
  return request.post({
    url: '/notices',
    data
  })
}

/**
 * 修改公告。
 */
export const updateAdminNoticeApi = (
  noticeId: number,
  data: AdminNoticeUpdateRequest
): Promise<IResponse<AdminNoticeDetailVO>> => {
  return request.put({
    url: `/notices/${noticeId}`,
    data
  })
}

/**
 * 删除公告。
 */
export const deleteAdminNoticeApi = (noticeId: number): Promise<IResponse<boolean>> => {
  return request.delete({
    url: `/notices/${noticeId}`
  })
}

/**
 * 发布公告。
 */
export const publishAdminNoticeApi = (noticeId: number): Promise<IResponse<boolean>> => {
  return request.post({
    url: `/notices/${noticeId}/publish`
  })
}

/**
 * 下线公告。
 */
export const offlineAdminNoticeApi = (noticeId: number): Promise<IResponse<boolean>> => {
  return request.post({
    url: `/notices/${noticeId}/offline`
  })
}
