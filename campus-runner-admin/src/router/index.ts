import { createRouter, createWebHashHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import type { App } from 'vue'
import { Layout, getParentLayout } from '@/utils/routerHelper'
import { useI18n } from '@/hooks/web/useI18n'

const { t } = useI18n()

/**
 * 固定路由。
 *
 * 固定路由一般包括：
 * 1. 登录页
 * 2. 404 页面
 * 3. 重定向页面
 * 4. 根路由
 *
 * 注意：
 * 1. Vue Router 要求所有 route.name 必须唯一。
 * 2. Redirect 父路由和子路由不能同名。
 * 3. Root 默认跳转到 /user-manage/app-users，方便你当前阶段测试用户管理模块。
 */
export const constantRouterMap: AppRouteRecordRaw[] = [
  {
    path: '/',
    component: Layout,
    redirect: '/user-manage/app-users',
    name: 'Root',
    meta: {
      hidden: true
    }
  },
  {
    path: '/redirect',
    component: Layout,
    redirect: '/redirect/index',
    name: 'RedirectWrap',
    children: [
      {
        path: ':path(.*)',
        name: 'Redirect',
        component: () => import('@/views/Redirect/Redirect.vue'),
        meta: {
          hidden: true,
          noTagsView: true
        }
      }
    ],
    meta: {
      hidden: true,
      noTagsView: true
    }
  },
  {
    path: '/login',
    component: () => import('@/views/Login/Login.vue'),
    name: 'Login',
    meta: {
      hidden: true,
      title: t('router.login'),
      noTagsView: true
    }
  },
  {
    path: '/404',
    component: () => import('@/views/Error/404.vue'),
    name: 'NoFind',
    meta: {
      hidden: true,
      title: '404',
      noTagsView: true
    }
  }
]

/**
 * 异步路由。
 *
 * 当前阶段我们加入：
 * 1. 用户管理 / 小程序用户
 *
 * 对应后端接口：
 * GET   /admin-api/v1/users
 * GET   /admin-api/v1/users/{userId}
 * PATCH /admin-api/v1/users/{userId}/status
 *
 * 注意：
 * 1. UserManage 是一级菜单。
 * 2. AdminUser 是二级菜单。
 * 3. route.name 不能和其他路由重复。
 * 4. component 路径必须和 src/views/AdminUser/index.vue 完全一致。
 */
export const asyncRouterMap: AppRouteRecordRaw[] = [
  {
    path: '/user-manage',
    component: Layout,
    redirect: '/user-manage/app-users',
    name: 'UserManage',
    meta: {
      title: '用户管理',
      icon: 'ep:user'
    },
    children: [
      {
        path: 'app-users',
        name: 'AdminUser',
        component: () => import('@/views/AdminUser/index.vue'),
        meta: {
          title: '小程序用户',
          icon: 'ep:user-filled'
        }
      }
    ]
  },
  {
    path: '/system-manage',
    component: Layout,
    redirect: '/system-manage/admins',
    name: 'SystemManage',
    meta: {
      title: '系统管理',
      icon: 'ep:setting'
    },
    children: [
      {
        path: 'admins',
        name: 'RbacAdminManage',
        component: () => import('@/views/AdminRbac/AdminManage/index.vue'),
        meta: {
          title: '管理员管理',
          icon: 'ep:user-filled',
          permission: 'admin:list'
        }
      },
      {
        path: 'roles',
        name: 'RbacRoleManage',
        component: () => import('@/views/AdminRbac/RoleManage/index.vue'),
        meta: {
          title: '角色权限',
          icon: 'ep:lock',
          permission: 'role:list'
        }
      }
    ]
  },

  /**
   * 模板自带多级菜单示例。
   *
   * 当前阶段可以保留，方便对比模板结构。
   * 等校园跑跑后台功能逐步完善后，可以删除这个 Level 菜单。
   */
  {
    path: '/level',
    component: Layout,
    redirect: '/level/menu1/menu1-1/menu1-1-1',
    name: 'Level',
    meta: {
      title: t('router.level'),
      icon: 'carbon:skill-level-advanced'
    },
    children: [
      {
        path: 'menu1',
        name: 'Menu1',
        component: getParentLayout(),
        redirect: '/level/menu1/menu1-1/menu1-1-1',
        meta: {
          title: t('router.menu1')
        },
        children: [
          {
            path: 'menu1-1',
            name: 'Menu11',
            component: getParentLayout(),
            redirect: '/level/menu1/menu1-1/menu1-1-1',
            meta: {
              title: t('router.menu11'),
              alwaysShow: true
            },
            children: [
              {
                path: 'menu1-1-1',
                name: 'Menu111',
                component: () => import('@/views/Level/Menu111.vue'),
                meta: {
                  title: t('router.menu111')
                }
              }
            ]
          },
          {
            path: 'menu1-2',
            name: 'Menu12',
            component: () => import('@/views/Level/Menu12.vue'),
            meta: {
              title: t('router.menu12')
            }
          }
        ]
      },
      {
        path: 'menu2',
        name: 'Menu2',
        component: () => import('@/views/Level/Menu2.vue'),
        meta: {
          title: t('router.menu2')
        }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHashHistory(),
  strict: true,
  routes: constantRouterMap as RouteRecordRaw[],
  scrollBehavior: () => ({ left: 0, top: 0 })
})

/**
 * 重置路由。
 *
 * 退出登录时会删除动态添加的路由。
 *
 * 注意：
 * 1. RedirectWrap、Redirect、Login、NoFind、Root 是固定路由，不能删除。
 * 2. UserManage、AdminUser 属于 asyncRouterMap，会在登录后重新动态添加。
 */
export const resetRouter = (): void => {
  const resetWhiteNameList = ['RedirectWrap', 'Redirect', 'Login', 'NoFind', 'Root']

  router.getRoutes().forEach((route) => {
    const { name } = route
    if (name && !resetWhiteNameList.includes(name as string)) {
      router.hasRoute(name) && router.removeRoute(name)
    }
  })
}

export const setupRouter = (app: App<Element>) => {
  app.use(router)
}

export default router
