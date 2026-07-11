/**
 * 后台系统配置接口。
 */

import request from '@/axios'
import type {
  SystemConfigDetailVO,
  SystemConfigHistoryVO,
  SystemConfigQueryParams,
  SystemConfigUpdateRequest,
  SystemConfigVO
} from './types'

/**
 * 查询系统配置列表。
 */
export const getSystemConfigListApi = (
  params?: SystemConfigQueryParams
): Promise<IResponse<SystemConfigVO[]>> => {
  return request.get({
    url: '/system-configs',
    params
  })
}

/**
 * 查询系统配置详情。
 */
export const getSystemConfigDetailApi = (
  configKey: string,
  params?: {
    schoolId?: number
    campusId?: number
  }
): Promise<IResponse<SystemConfigDetailVO>> => {
  return request.get({
    url: `/system-configs/${encodeURIComponent(configKey)}`,
    params
  })
}

/**
 * 修改系统配置。
 */
export const updateSystemConfigApi = (
  configKey: string,
  data: SystemConfigUpdateRequest,
  params?: {
    schoolId?: number
    campusId?: number
  }
): Promise<IResponse<boolean>> => {
  return request.put({
    url: `/system-configs/${encodeURIComponent(configKey)}`,
    params,
    data
  })
}

/**
 * 查询系统配置历史。
 */
export const getSystemConfigHistoryListApi = (
  configKey: string,
  params?: {
    schoolId?: number
    campusId?: number
  }
): Promise<IResponse<SystemConfigHistoryVO[]>> => {
  return request.get({
    url: `/system-configs/${encodeURIComponent(configKey)}/histories`,
    params
  })
}
