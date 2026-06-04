/**
 * 后台地点管理模块类型定义。
 *
 * 对应后端：
 * GET    /admin-api/v1/locations
 * POST   /admin-api/v1/locations
 * PUT    /admin-api/v1/locations/{locationId}
 * DELETE /admin-api/v1/locations/{locationId}
 * PATCH  /admin-api/v1/locations/{locationId}/status
 */

export type AdminLocationQueryParams = {
  schoolId?: number
  campusId?: number
  locationName?: string
  locationType?: number
  locationStatus?: number
  parentId?: number
}

export type AdminLocationVO = {
  locationId: number
  schoolId: number
  campusId: number
  locationCode: string
  locationName: string
  locationType: number
  parentId: number
  addressDetail?: string
  openTime?: string
  closeTime?: string
  locationStatus: number
  sortNo: number
  remark?: string
  createTime?: string
  updateTime?: string
}

export type LocationCreateRequest = {
  schoolId?: number
  campusId?: number
  locationCode: string
  locationName: string
  locationType: number
  parentId?: number
  addressDetail?: string
  openTime?: string
  closeTime?: string
  locationStatus: number
  sortNo: number
  remark?: string
}

export type LocationUpdateRequest = {
  locationName?: string
  locationType?: number
  parentId?: number
  addressDetail?: string
  openTime?: string
  closeTime?: string
  locationStatus?: number
  sortNo?: number
  remark?: string
}

export type LocationStatusUpdateRequest = {
  locationStatus: number
}
