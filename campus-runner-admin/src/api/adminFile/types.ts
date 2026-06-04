/**
 * 后台文件管理模块类型定义。
 *
 * 对应后端：
 * GET /admin-api/v1/files
 * GET /admin-api/v1/files/{fileId}/preview
 */

export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminFilePageQueryParams = {
  pageNo: number
  pageSize: number
  originalName?: string
  bizType?: number
  uploaderId?: number
  uploaderType?: number
  accessLevel?: number
  bindStatus?: number
  fileStatus?: number
  beginTime?: string
  endTime?: string
}

export type AdminFileVO = {
  fileId: number
  originalName: string
  fileExt?: string
  mimeType: string
  fileSize: number
  bizType: number
  uploaderId: number
  uploaderType: number
  accessLevel: number
  bindStatus: number
  fileStatus: number
  createTime?: string
  previewUrl?: string
}
