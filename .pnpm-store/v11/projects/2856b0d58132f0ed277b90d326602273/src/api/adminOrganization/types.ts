/**
 * 后台组织管理类型。
 *
 * 对应接口：
 * GET /admin-api/v1/schools
 * PUT /admin-api/v1/schools/{schoolId}
 * GET /admin-api/v1/campuses
 * PUT /admin-api/v1/campuses/{campusId}
 */

export type SchoolVO = {
  schoolId: number
  schoolCode: string
  schoolName: string
  schoolStatus: number
}

export type CampusVO = {
  campusId: number
  schoolId: number
  campusCode: string
  campusName: string
  campusStatus: number
}

export type SchoolUpdateRequest = {
  schoolName?: string
  province?: string
  city?: string
  addressDetail?: string
  schoolStatus?: number
}

export type CampusUpdateRequest = {
  campusName?: string
  addressDetail?: string
  campusStatus?: number
}
