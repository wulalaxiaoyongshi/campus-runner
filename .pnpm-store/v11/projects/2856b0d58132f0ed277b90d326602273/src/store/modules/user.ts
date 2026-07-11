import { defineStore } from 'pinia'
import { store } from '../index'
import type { AdminCurrentUserVO, AdminLoginVO, UserLoginType, UserType } from '@/api/login/types'
import { getCurrentUserApi, loginApi, loginOutApi } from '@/api/login'
import { ElMessageBox } from 'element-plus'
import { useI18n } from '@/hooks/web/useI18n'
import { useTagsViewStore } from './tagsView'
import { usePermissionStore } from './permission'
import router, { resetRouter } from '@/router'

interface UserState {
  userInfo?: UserType
  tokenKey: string
  token: string
  roleRouters?: string[] | AppCustomRouteRecordRaw[]
  rememberMe: boolean
  loginInfo?: UserLoginType
}

export const useUserStore = defineStore('user', {
  state: (): UserState => {
    return {
      userInfo: undefined,
      tokenKey: 'Authorization',
      token: '',
      roleRouters: undefined,
      rememberMe: true,
      loginInfo: undefined
    }
  },

  getters: {
    getTokenKey(): string {
      return this.tokenKey
    },

    getToken(): string {
      return this.token
    },

    getUserInfo(): UserType | undefined {
      return this.userInfo
    },

    getAdminId(): number | string | undefined {
      return this.userInfo?.adminId
    },

    getUsername(): string {
      return this.userInfo?.username || ''
    },

    getRealName(): string {
      return this.userInfo?.realName || ''
    },

    getRoles(): string[] {
      return this.userInfo?.roles || []
    },

    getPermissions(): string[] {
      return this.userInfo?.permissions || []
    },

    getRoleRouters(): string[] | AppCustomRouteRecordRaw[] | undefined {
      return this.roleRouters
    },

    getRememberMe(): boolean {
      return this.rememberMe
    },

    getLoginInfo(): UserLoginType | undefined {
      return this.loginInfo
    }
  },

  actions: {
    setTokenKey(tokenKey: string) {
      this.tokenKey = tokenKey
    },

    setToken(token: string) {
      this.token = token
    },

    setUserInfo(userInfo?: UserType) {
      this.userInfo = userInfo
      this.setRoleRouters(userInfo?.permissions || [])
    },

    setRoleRouters(roleRouters: string[] | AppCustomRouteRecordRaw[]) {
      this.roleRouters = roleRouters
    },

    setRememberMe(rememberMe: boolean) {
      this.rememberMe = rememberMe
    },

    setLoginInfo(loginInfo: UserLoginType | undefined) {
      this.loginInfo = loginInfo
    },

    buildUserInfo(data: AdminLoginVO | AdminCurrentUserVO): UserType {
      return {
        adminId: data.adminId,
        username: data.username,
        realName: data.realName,
        roles: data.roles || [],
        permissions: data.permissions || []
      }
    },

    /**
     * 管理端登录：保存 token、用户信息、角色和权限。
     */
    async login(loginInfo: UserLoginType) {
      const res = await loginApi(loginInfo)
      const data = res.data

      this.setToken(data.token)
      this.setUserInfo(this.buildUserInfo(data))

      return data
    },

    /**
     * 刷新页面或进入后台时恢复当前管理员信息。
     */
    async getCurrentUser() {
      const res = await getCurrentUserApi()
      const data = res.data

      this.setUserInfo(this.buildUserInfo(data))

      return data
    },

    hasPermission(permission: string | string[]) {
      const permissions = this.getPermissions

      if (permissions.includes('*')) {
        return true
      }

      const targets = Array.isArray(permission) ? permission : [permission]

      return targets.some((item) => permissions.includes(item))
    },

    hasRole(role: string | string[]) {
      const roles = this.getRoles
      const targets = Array.isArray(role) ? role : [role]

      return targets.some((item) => roles.includes(item))
    },

    /**
     * 退出登录确认弹窗。
     */
    logoutConfirm() {
      const { t } = useI18n()

      ElMessageBox.confirm(t('common.loginOutMessage'), t('common.reminder'), {
        confirmButtonText: t('common.ok'),
        cancelButtonText: t('common.cancel'),
        type: 'warning'
      })
        .then(async () => {
          await this.remoteLogout()
        })
        .catch(() => {})
    },

    /**
     * 主动退出登录时请求后端接口。
     */
    async remoteLogout() {
      try {
        if (this.token) {
          await loginOutApi()
        }
      } finally {
        this.clearUserInfo()
      }
    },

    /**
     * 本地退出登录。响应拦截器调用它，避免再次请求后端 logout。
     */
    logout() {
      this.clearUserInfo()
    },

    resetUser() {
      this.clearUserInfo()
    },

    clearUserInfo() {
      const tagsViewStore = useTagsViewStore()
      const permissionStore = usePermissionStore()

      tagsViewStore.delAllViews()
      permissionStore.setIsAddRouters(false)

      this.setToken('')
      this.userInfo = undefined
      this.setRoleRouters([])

      resetRouter()

      if (router.currentRoute.value.path !== '/login') {
        router.replace('/login')
      }
    },

    reset() {
      this.clearUserInfo()
    }
  },

  persist: true
})

export const useUserStoreWithOut = () => {
  return useUserStore(store)
}
