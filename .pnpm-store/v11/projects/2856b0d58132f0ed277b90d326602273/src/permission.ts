import router from './router'
import type { RouteRecordRaw } from 'vue-router'
import { useTitle } from '@/hooks/web/useTitle'
import { useNProgress } from '@/hooks/web/useNProgress'
import { usePermissionStoreWithOut } from '@/store/modules/permission'
import { usePageLoading } from '@/hooks/web/usePageLoading'
import { NO_REDIRECT_WHITE_LIST } from '@/constants'
import { useUserStoreWithOut } from '@/store/modules/user'

const { start, done } = useNProgress()
const { loadStart, loadDone } = usePageLoading()

router.beforeEach(async (to, _from, next) => {
  start()
  loadStart()

  const userStore = useUserStoreWithOut()
  const permissionStore = usePermissionStoreWithOut()

  try {
    const token = userStore.getToken

    if (!token) {
      if (NO_REDIRECT_WHITE_LIST.includes(to.path)) {
        next()
      } else {
        next(`/login?redirect=${to.path}`)
      }
      return
    }

    if (to.path === '/login') {
      next({ path: '/' })
      return
    }

    if (!permissionStore.getIsAddRouters) {
      /**
       * 页面刷新后 Pinia 可能已经恢复 userInfo，
       * 但仍需要调用 /auth/me 校验 token，并刷新 roles 和 permissions。
       */
      await userStore.getCurrentUser()

      await permissionStore.generateRoutes('static', userStore.getPermissions).catch(() => {})

      permissionStore.getAddRouters.forEach((route) => {
        const routeName = route.name as string | undefined

        if (routeName && router.hasRoute(routeName)) {
          return
        }

        router.addRoute(route as unknown as RouteRecordRaw)
      })

      permissionStore.setIsAddRouters(true)

      next({ ...to, replace: true })
      return
    }

    next()
  } catch (error) {
    console.error('路由守卫恢复登录态失败：', error)
    userStore.clearUserInfo()

    if (to.path !== '/login') {
      next('/login')
    } else {
      next()
    }
  }
})

router.afterEach((to) => {
  useTitle(to?.meta?.title as string)
  done()
  loadDone()
})

router.onError((error) => {
  console.error('路由加载错误：', error)
  done()
  loadDone()
})
