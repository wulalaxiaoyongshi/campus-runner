/**
 * 后台公告管理模块类型定义。
 *
 * 对应后端：
 * GET    /admin-api/v1/notices
 * POST   /admin-api/v1/notices
 * PUT    /admin-api/v1/notices/{noticeId}
 * DELETE /admin-api/v1/notices/{noticeId}
 * POST   /admin-api/v1/notices/{noticeId}/publish
 * POST   /admin-api/v1/notices/{noticeId}/offline
 */

export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminNoticePageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  noticeTitle?: string
  noticeType?: number
  noticeStatus?: number
  topFlag?: number
  beginTime?: string
  endTime?: string
}

export type AdminNoticePageVO = {
  noticeId: number
  schoolId: number
  campusId: number
  noticeTitle: string
  noticeContent: string
  noticeType: number
  noticeStatus: number
  topFlag: number
  publishTime?: string
  offlineTime?: string
  createTime?: string
  updateTime?: string
}

export type AdminNoticeDetailVO = {
  noticeId: number
  schoolId: number
  campusId: number
  noticeTitle: string
  noticeContent: string
  noticeType: number
  noticeStatus: number
  topFlag: number
  publishTime?: string
  offlineTime?: string
  createTime?: string
  updateTime?: string
}

export type AdminNoticeCreateRequest = {
  schoolId?: number
  campusId?: number
  noticeTitle: string
  noticeContent: string
  noticeType: number
  topFlag: number
}

export type AdminNoticeUpdateRequest = {
  noticeTitle?: string
  noticeContent?: string
  noticeType?: number
  topFlag?: number
}
