import request from '@/axios'
import type { AdminCurrentUserVO, AdminLoginDTO, AdminLoginVO } from './types'

/**
 * 管理员登录。
 * baseURL 已经是 /admin-api/v1，这里只写接口相对路径。
 */
export const loginApi = (data: AdminLoginDTO): Promise<IResponse<AdminLoginVO>> => {
  return request.post({
    url: '/auth/login',
    data
  })
}

/**
 * 获取当前管理员信息。
 */
export const getCurrentUserApi = (): Promise<IResponse<AdminCurrentUserVO>> => {
  return request.get({
    url: '/auth/me'
  })
}

/**
 * 管理员退出登录。
 */
export const loginOutApi = (): Promise<IResponse<boolean>> => {
  return request.post({
    url: '/auth/logout'
  })
}

/**
 * 兼容模板旧代码：当前阶段不从后端获取动态路由。
 */
export const getAdminRoleApi = (): Promise<IResponse<AppCustomRouteRecordRaw[]>> => {
  return Promise.resolve({
    code: 200,
    message: 'success',
    data: [],
    success: true
  })
}

/**
 * 兼容模板旧代码：当前阶段不从后端获取动态路由。
 */
export const getTestRoleApi = (): Promise<IResponse<string[]>> => {
  return Promise.resolve({
    code: 200,
    message: 'success',
    data: [],
    success: true
  })
}
