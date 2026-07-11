import request from '@/axios'
import type {
  AdminCreateDTO,
  AdminPageQueryParams,
  AdminRoleUpdateDTO,
  AdminStatusUpdateDTO,
  AdminVO,
  IdResponse,
  PageResult,
  PermissionTreeVO,
  RoleCreateDTO,
  RolePermissionUpdateDTO,
  RoleVO
} from './types'

/**
 * 管理员分页查询。
 */
export const getAdminPageApi = (
  params: AdminPageQueryParams
): Promise<IResponse<PageResult<AdminVO>>> => {
  return request.get({
    url: '/admins',
    params
  })
}

/**
 * 新增管理员。
 */
export const createAdminApi = (data: AdminCreateDTO): Promise<IResponse<IdResponse>> => {
  return request.post({
    url: '/admins',
    data
  })
}

/**
 * 修改管理员状态。
 */
export const updateAdminStatusApi = (
  adminId: number,
  data: AdminStatusUpdateDTO
): Promise<IResponse<boolean>> => {
  return request.patch({
    url: `/admins/${adminId}/status`,
    data
  })
}

/**
 * 给管理员分配角色。
 */
export const updateAdminRolesApi = (
  adminId: number,
  data: AdminRoleUpdateDTO
): Promise<IResponse<boolean>> => {
  return request.put({
    url: `/admins/${adminId}/roles`,
    data
  })
}

/**
 * 查询角色列表。
 */
export const getRoleListApi = (): Promise<IResponse<RoleVO[]>> => {
  return request.get({
    url: '/roles'
  })
}

/**
 * 新增角色。
 */
export const createRoleApi = (data: RoleCreateDTO): Promise<IResponse<IdResponse>> => {
  return request.post({
    url: '/roles',
    data
  })
}

/**
 * 查询权限树。
 */
export const getPermissionTreeApi = (): Promise<IResponse<PermissionTreeVO[]>> => {
  return request.get({
    url: '/permissions/tree'
  })
}

/**
 * 给角色分配权限。
 */
export const updateRolePermissionsApi = (
  roleId: number,
  data: RolePermissionUpdateDTO
): Promise<IResponse<boolean>> => {
  return request.put({
    url: `/roles/${roleId}/permissions`,
    data
  })
}
