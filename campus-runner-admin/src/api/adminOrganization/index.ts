/**
 * 后台学校校区管理接口。
 */

import request from '@/axios'
import type { CampusUpdateRequest, CampusVO, SchoolUpdateRequest, SchoolVO } from './types'

/**
 * 查询学校列表。
 */
export const getSchoolListApi = (): Promise<IResponse<SchoolVO[]>> => {
  return request.get({
    url: '/schools'
  })
}

/**
 * 修改学校信息。
 */
export const updateSchoolApi = (
  schoolId: number,
  data: SchoolUpdateRequest
): Promise<IResponse<boolean>> => {
  return request.put({
    url: `/schools/${schoolId}`,
    data
  })
}

/**
 * 查询校区列表。
 */
export const getCampusListApi = (): Promise<IResponse<CampusVO[]>> => {
  return request.get({
    url: '/campuses'
  })
}

/**
 * 修改校区信息。
 */
export const updateCampusApi = (
  campusId: number,
  data: CampusUpdateRequest
): Promise<IResponse<boolean>> => {
  return request.put({
    url: `/campuses/${campusId}`,
    data
  })
}
