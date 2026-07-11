import { useUserStoreWithOut } from '@/store/modules/user'

/**
 * 判断当前管理员是否拥有指定权限。
 * permissions 中包含 "*" 表示拥有全部权限。
 */
export const hasPermission = (permissionCode: string): boolean => {
  const userStore = useUserStoreWithOut()
  const permissions = userStore.getPermissions

  if (!permissionCode) {
    return true
  }

  return permissions.includes('*') || permissions.includes(permissionCode)
}

/**
 * 判断当前管理员是否拥有指定角色。
 */
export const hasRole = (roleCode: string): boolean => {
  const userStore = useUserStoreWithOut()
  const roles = userStore.getRoles

  if (!roleCode) {
    return true
  }

  return roles.includes(roleCode)
}
