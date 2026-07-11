import request from '@/axios'

/**
 * 清理管理员权限缓存。
 * baseURL 已经是 /admin-api/v1，这里不要重复写接口前缀。
 */
export const clearAdminPermissionCacheApi = (
  adminUserId: number | string
): Promise<IResponse<boolean>> => {
  return request.delete({
    url: `/auth/permissions/cache/${adminUserId}`
  })
}
