/**
 * Admin RBAC 模块类型定义。
 *
 * 对应后端：
 * GET   /admin-api/v1/admins
 * POST  /admin-api/v1/admins
 * PATCH /admin-api/v1/admins/{adminId}/status
 * PUT   /admin-api/v1/admins/{adminId}/roles
 * GET   /admin-api/v1/roles
 * POST  /admin-api/v1/roles
 * GET   /admin-api/v1/permissions/tree
 * PUT   /admin-api/v1/roles/{roleId}/permissions
 */

export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type IdResponse = {
  id: number
}

export type AdminPageQueryParams = {
  pageNo: number
  pageSize: number
  username?: string
  adminStatus?: number
}

export type AdminVO = {
  adminId: number
  username: string
  realName: string
  phone?: string
  adminStatus: number
  superAdminFlag: number
}

export type AdminCreateDTO = {
  username: string
  password: string
  realName: string
  phone?: string
  email?: string
  roleIds?: number[]
}

export type AdminStatusUpdateDTO = {
  adminStatus: number
  reason: string
}

export type AdminRoleUpdateDTO = {
  roleIds: number[]
}

export type RoleVO = {
  roleId: number
  roleCode: string
  roleName: string
  roleStatus: number
}

export type RoleCreateDTO = {
  roleCode: string
  roleName: string
  roleStatus?: number
  sortNo?: number
  remark?: string
}

export type PermissionTreeVO = {
  permissionId: number
  permissionCode: string
  permissionName: string
  permissionType: number
  children?: PermissionTreeVO[]
}

export type RolePermissionUpdateDTO = {
  permissionIds: number[]
}
