import { createRouter, createWebHashHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import type { App } from 'vue'
import { Layout } from '@/utils/routerHelper'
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
    redirect: '/dashboard/overview',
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
const legacyAsyncRouterMap: AppRouteRecordRaw[] = [
  {
    path: '/dashboard',
    component: Layout,
    redirect: '/dashboard/overview',
    name: 'Dashboard',
    meta: {
      title: '工作台',
      icon: 'ep:odometer',
      permission: 'dashboard:view'
    },
    children: [
      {
        path: 'overview',
        name: 'AdminDashboardOverview',
        component: () => import('@/views/AdminDashboard/index.vue'),
        meta: {
          title: '数据概览',
          icon: 'ep:data-analysis',
          permission: 'dashboard:view'
        }
      }
    ]
  },
  {
    path: '/monitor',
    component: Layout,
    name: 'MonitorManage',
    meta: {
      title: '监控告警',
      icon: 'ep:warning',
      permission: ['monitor:overview:query', 'monitor:alert:query']
    },
    children: [
      {
        path: '',
        name: 'AdminMonitorAlertManage',
        component: () => import('@/views/AdminMonitor/index.vue'),
        meta: {
          title: '监控告警',
          icon: 'ep:warning',
          permission: ['monitor:overview:query', 'monitor:alert:query']
        }
      }
    ]
  },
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
      },
      {
        path: 'files',
        name: 'AdminFileManage',
        component: () => import('@/views/AdminFile/index.vue'),
        meta: {
          title: '文件管理',
          icon: 'ep:folder-opened',
          permission: 'file:list'
        }
      },
      {
        path: 'organization',
        name: 'AdminOrganizationManage',
        component: () => import('@/views/AdminOrganization/index.vue'),
        meta: {
          title: '学校校区',
          icon: 'ep:office-building',
          permission: 'school:list'
        }
      },
      {
        path: 'applications',
        name: 'AdminRunnerApplicationManage',
        component: () => import('@/views/AdminRunnerApplication/index.vue'),
        meta: {
          title: '跑腿员申请',
          icon: 'ep:document-checked',
          permission: 'runner-application:list'
        }
      },
      {
        path: 'runners',
        name: 'AdminRunnerManage',
        component: () => import('@/views/AdminRunner/index.vue'),
        meta: {
          title: '跑腿员列表',
          icon: 'ep:user',
          permission: 'runner:list'
        }
      },
      {
        path: 'categories',
        name: 'AdminCategoryManage',
        component: () => import('@/views/AdminCategory/index.vue'),
        meta: {
          title: '分类管理',
          icon: 'ep:grid',
          permission: 'category:list'
        }
      },
      {
        path: 'locations',
        name: 'AdminLocationManage',
        component: () => import('@/views/AdminLocation/index.vue'),
        meta: {
          title: '地点管理',
          icon: 'ep:location',
          permission: 'location:list'
        }
      },
      {
        path: 'system-configs',
        name: 'AdminSystemConfigManage',
        component: () => import('@/views/AdminSystemConfig/index.vue'),
        meta: {
          title: '系统配置',
          icon: 'ep:setting',
          permission: 'system-config:list'
        }
      },
      {
        path: 'notices',
        name: 'AdminNoticeManage',
        component: () => import('@/views/AdminNotice/index.vue'),
        meta: {
          title: '公告管理',
          icon: 'ep:bell',
          permission: 'notice:list'
        }
      },
      {
        path: 'audit-logs',
        name: 'AdminAuditLogManage',
        component: () => import('@/views/AdminLogs/AuditLogs.vue'),
        meta: {
          title: '审计日志',
          icon: 'ep:document',
          permission: 'audit-log:list'
        }
      },
      {
        path: 'login-logs',
        name: 'AdminLoginLogManage',
        component: () => import('@/views/AdminLogs/LoginLogs.vue'),
        meta: {
          title: '登录日志',
          icon: 'ep:monitor',
          permission: 'login-log:list'
        }
      },
      {
        path: 'idempotent-records',
        name: 'AdminIdempotentRecordManage',
        component: () => import('@/views/AdminIdempotent/index.vue'),
        meta: {
          title: '幂等记录',
          icon: 'ep:key',
          permission: 'idempotent-record:list'
        }
      }
    ]
  },
  {
    path: '/order-manage',
    component: Layout,
    redirect: '/order-manage/orders',
    name: 'OrderManage',
    meta: {
      title: '订单管理',
      icon: 'ep:tickets'
    },
    children: [
      {
        path: 'orders',
        name: 'AdminOrderManage',
        component: () => import('@/views/AdminOrder/index.vue'),
        meta: {
          title: '订单列表',
          icon: 'ep:tickets',
          permission: 'order:list'
        }
      },
      {
        path: 'complaints',
        name: 'AdminComplaintManage',
        component: () => import('@/views/AdminComplaint/index.vue'),
        meta: {
          title: '投诉管理',
          icon: 'ep:warning',
          permission: 'complaint:list'
        }
      },
      {
        path: 'cancel-requests',
        name: 'AdminCancelRequestManage',
        component: () => import('@/views/AdminCancelRequest/index.vue'),
        meta: {
          title: '取消申请',
          icon: 'ep:circle-close',
          permission: 'order-cancel-request:list'
        }
      },
      {
        path: 'after-sales',
        name: 'AdminAfterSalesManage',
        component: () => import('@/views/AdminAfterSales/index.vue'),
        meta: {
          title: '统一售后管理',
          icon: 'ep:service',
          permission: 'after-sales:query'
        }
      },
      {
        path: 'dispatch',
        name: 'AdminDispatchManage',
        component: () => import('@/views/AdminDispatch/index.vue'),
        meta: {
          title: '智能派单',
          icon: 'ep:connection',
          permission: [
            'dispatch:manage',
            'dispatch:config:query',
            'dispatch:candidate:query',
            'dispatch:task:query'
          ]
        }
      }
    ]
  },
  {
    path: '/order-timeout',
    component: Layout,
    name: 'OrderTimeout',
    meta: {
      title: '订单超时管理',
      icon: 'ep:timer',
      permission: ['order-timeout:task:query', 'order-timeout:rule:query']
    },
    children: [
      {
        path: '',
        name: 'AdminOrderTimeoutManage',
        component: () => import('@/views/AdminOrderTimeout/index.vue'),
        meta: {
          title: '订单超时管理',
          icon: 'ep:timer',
          permission: ['order-timeout:task:query', 'order-timeout:rule:query']
        }
      }
    ]
  },
  {
    path: '/review-credit',
    component: Layout,
    name: 'ReviewCredit',
    meta: {
      title: '评价与信用管理',
      icon: 'ep:star',
      permission: ['review:query', 'credit:record:query']
    },
    children: [
      {
        path: '',
        name: 'AdminReviewCreditManage',
        component: () => import('@/views/ReviewCredit/index.vue'),
        meta: {
          title: '评价与信用管理',
          icon: 'ep:star',
          permission: ['review:query', 'credit:record:query']
        }
      }
    ]
  },
  {
    path: '/realtime',
    component: Layout,
    name: 'RealtimeManage',
    meta: {
      title: '实时监管',
      icon: 'ep:chat-dot-round',
      permission: ['realtime:conversation:query', 'realtime:conversation']
    },
    children: [
      {
        path: 'conversations',
        name: 'RealtimeConversationManage',
        component: () => import('@/views/RealtimeConversations/index.vue'),
        meta: {
          title: '实时会话监管',
          icon: 'ep:chat-line-round',
          permission: ['realtime:conversation:query', 'realtime:conversation']
        }
      }
    ]
  },
  {
    path: '/pricing',
    component: Layout,
    redirect: '/pricing/rules',
    name: 'PricingManage',
    meta: {
      title: '智能定价管理',
      icon: 'ep:price-tag',
      permission: ['pricing:manage', 'pricing:rule:query', 'pricing:simulation']
    },
    children: [
      {
        path: 'rules',
        name: 'AdminPricingRuleManage',
        component: () => import('@/views/AdminPricing/index.vue'),
        meta: {
          title: '定价规则管理',
          icon: 'ep:price-tag',
          permission: 'pricing:rule:query'
        }
      }
    ]
  },
  {
    path: '/eta',
    component: Layout,
    redirect: '/eta/manage',
    name: 'EtaManage',
    meta: {
      title: 'ETA预测管理',
      icon: 'ep:timer',
      permission: ['eta:manage', 'eta:config:query', 'eta:model:query']
    },
    children: [
      {
        path: 'manage',
        name: 'AdminEtaManage',
        component: () => import('@/views/AdminEta/index.vue'),
        meta: {
          title: 'ETA配送预测',
          icon: 'ep:timer',
          permission: ['eta:config:query', 'eta:model:query']
        }
      }
    ]
  },
  {
    path: '/risk',
    component: Layout,
    redirect: '/risk/manage',
    name: 'RiskManage',
    meta: {
      title: '风控管理',
      icon: 'ep:warning-filled',
      permission: [
        'risk:manage',
        'risk:statistics:query',
        'risk:blacklist:query',
        'risk:case:query',
        'risk:event:query',
        'risk:rule:query'
      ]
    },
    children: [
      {
        path: 'manage',
        name: 'AdminRiskManage',
        component: () => import('@/views/AdminRisk/index.vue'),
        meta: {
          title: '异常交易与风控',
          icon: 'ep:warning',
          permission: [
            'risk:statistics:query',
            'risk:blacklist:query',
            'risk:case:query',
            'risk:event:query',
            'risk:rule:query'
          ]
        }
      }
    ]
  },
  {
    path: '/ocr',
    component: Layout,
    redirect: '/ocr/jobs',
    name: 'OcrManage',
    meta: {
      title: 'OCR 管理',
      icon: 'ep:document-copy',
      permission: ['ocr:query', 'ocr:statistics']
    },
    children: [
      {
        path: 'jobs',
        name: 'AdminOcrManage',
        component: () => import('@/views/AdminOcr/index.vue'),
        meta: {
          title: 'OCR 任务管理',
          icon: 'ep:document-copy',
          permission: 'ocr:query'
        }
      }
    ]
  },
  {
    path: '/ai',
    component: Layout,
    redirect: '/ai/model-config',
    name: 'AiManage',
    meta: {
      title: 'AI 管理',
      icon: 'ep:cpu',
      permission: [
        'ai:manage',
        'ai:model-config:query',
        'ai:tool:query',
        'ai:tool-call-log:query',
        'ai-knowledge:manage',
        'ai-knowledge:document:query',
        'ai-customer-service:query',
        'ai-customer-service:analysis',
        'ai-operations:query',
        'ai-operations:execute'
      ]
    },
    children: [
      {
        path: 'customer-service',
        name: 'AdminAiCustomerService',
        component: () => import('@/views/AdminAi/CustomerService.vue'),
        meta: {
          title: 'AI 客服工作台',
          icon: 'ep:service',
          permission: ['ai-customer-service:query', 'ai-customer-service:analysis']
        }
      },
      {
        path: 'operations',
        name: 'AdminAiOperations',
        component: () => import('@/views/AdminAi/Operations.vue'),
        meta: {
          title: '运营 AI 助手',
          icon: 'ep:data-analysis',
          permission: ['ai-operations:query', 'ai-operations:execute']
        }
      },
      {
        path: 'knowledge',
        name: 'AdminAiKnowledge',
        component: () => import('@/views/AdminAi/Knowledge.vue'),
        meta: {
          title: '知识库管理',
          icon: 'ep:collection',
          permission: 'ai-knowledge:document:query'
        }
      },
      {
        path: 'model-config',
        name: 'AdminAiModelConfig',
        component: () => import('@/views/AdminAi/ModelConfig.vue'),
        meta: {
          title: '模型配置',
          icon: 'ep:setting',
          permission: 'ai:model-config:query'
        }
      },
      {
        path: 'tools',
        name: 'AdminAiTools',
        component: () => import('@/views/AdminAi/Tools.vue'),
        meta: {
          title: '工具白名单',
          icon: 'ep:tools',
          permission: 'ai:tool:query'
        }
      },
      {
        path: 'tool-call-logs',
        name: 'AdminAiToolCallLogs',
        component: () => import('@/views/AdminAi/ToolCallLogs.vue'),
        meta: {
          title: '工具调用日志',
          icon: 'ep:document',
          permission: 'ai:tool-call-log:query'
        }
      }
    ]
  },
  {
    path: '/finance-manage',
    component: Layout,
    redirect: '/finance-manage/payment-records',
    name: 'FinanceManage',
    meta: {
      title: '财务管理',
      icon: 'ep:money'
    },
    children: [
      {
        path: 'wallets',
        name: 'AdminWalletManage',
        component: () => import('@/views/AdminWallet/index.vue'),
        meta: {
          title: '钱包账户',
          icon: 'ep:wallet',
          permission: 'wallet:list'
        }
      },
      {
        path: 'wallet-flows',
        name: 'AdminWalletFlowManage',
        component: () => import('@/views/AdminWalletFlows/index.vue'),
        meta: {
          title: '钱包流水',
          icon: 'ep:list',
          permission: 'wallet-flow:list'
        }
      },
      {
        path: 'withdraws',
        name: 'AdminWithdrawManage',
        component: () => import('@/views/AdminWithdraw/index.vue'),
        meta: {
          title: '提现管理',
          icon: 'ep:bank-card',
          permission: 'withdraw:list'
        }
      },
      {
        path: 'payment-records',
        name: 'AdminPaymentRecordManage',
        component: () => import('@/views/AdminFinance/PaymentRecords.vue'),
        meta: {
          title: '支付流水',
          icon: 'ep:credit-card',
          permission: 'payment:list'
        }
      },
      {
        path: 'refund-records',
        name: 'AdminRefundRecordManage',
        component: () => import('@/views/AdminFinance/RefundRecords.vue'),
        meta: {
          title: '退款流水',
          icon: 'ep:refresh-left',
          permission: 'refund:list'
        }
      },
      {
        path: 'order-funds',
        name: 'AdminOrderFundManage',
        component: () => import('@/views/AdminFinance/OrderFunds.vue'),
        meta: {
          title: '订单资金',
          icon: 'ep:wallet',
          permission: 'order-fund:list'
        }
      },
      {
        path: 'platform-incomes',
        name: 'AdminPlatformIncomeManage',
        component: () => import('@/views/AdminFinance/PlatformIncomes.vue'),
        meta: {
          title: '平台收入',
          icon: 'ep:coin',
          permission: 'platform-income:list'
        }
      }
    ]
  }
]

const findLegacyRoute = (
  name: string,
  routes: AppRouteRecordRaw[] = legacyAsyncRouterMap
): AppRouteRecordRaw | undefined => {
  for (const route of routes) {
    if (route.name === name) {
      return route
    }

    if (route.children?.length) {
      const child = findLegacyRoute(name, route.children)
      if (child) {
        return child
      }
    }
  }
}

const getLegacyRoute = (name: string): AppRouteRecordRaw => {
  const route = findLegacyRoute(name)
  if (route) {
    return route
  }
  throw new Error(`Legacy route not found: ${name}`)
}

const reuseRoute = (
  name: string,
  overrides: Partial<AppRouteRecordRaw> = {}
): AppRouteRecordRaw => {
  const source = getLegacyRoute(name)
  const { meta: overrideMeta, ...restOverrides } = overrides

  return {
    ...source,
    ...restOverrides,
    meta: {
      ...(source.meta || {}),
      ...(overrideMeta || {})
    }
  } as AppRouteRecordRaw
}

export const asyncRouterMap: AppRouteRecordRaw[] = [
  {
    path: '/dashboard',
    component: Layout,
    redirect: '/dashboard/overview',
    name: 'Dashboard',
    meta: {
      title: '工作台',
      icon: 'ep:odometer',
      permission: 'dashboard:view'
    },
    children: [reuseRoute('AdminDashboardOverview')]
  },
  {
    path: '/order-manage',
    component: Layout,
    redirect: '/order-manage/orders',
    name: 'OrderFulfillment',
    meta: {
      title: '订单履约',
      icon: 'ep:tickets',
      alwaysShow: true
    },
    children: [
      reuseRoute('AdminOrderManage'),
      reuseRoute('AdminDispatchManage'),
      reuseRoute('AdminOrderTimeoutManage', {
        path: 'order-timeout',
        alias: '/order-timeout',
        meta: {
          title: '订单超时',
          icon: 'ep:timer'
        }
      }),
      reuseRoute('AdminEtaManage', {
        path: 'eta',
        alias: '/eta/manage',
        meta: {
          title: 'ETA 配送预测',
          icon: 'ep:timer'
        }
      }),
      reuseRoute('RealtimeConversationManage', {
        path: 'realtime-conversations',
        alias: '/realtime/conversations',
        meta: {
          title: '实时会话监管',
          icon: 'ep:chat-line-round'
        }
      })
    ]
  },
  {
    path: '/service-review',
    component: Layout,
    redirect: '/service-review/after-sales',
    name: 'ServiceReviewManage',
    meta: {
      title: '售后与评价',
      icon: 'ep:service',
      alwaysShow: true
    },
    children: [
      reuseRoute('AdminAfterSalesManage', {
        path: 'after-sales',
        alias: '/order-manage/after-sales'
      }),
      reuseRoute('AdminComplaintManage', {
        path: 'complaints',
        alias: '/order-manage/complaints'
      }),
      reuseRoute('AdminCancelRequestManage', {
        path: 'cancel-requests',
        alias: '/order-manage/cancel-requests'
      }),
      reuseRoute('AdminReviewCreditManage', {
        path: 'review-credit',
        alias: '/review-credit',
        meta: {
          title: '评价与信用管理',
          icon: 'ep:star'
        }
      })
    ]
  },
  {
    path: '/user-runner',
    component: Layout,
    redirect: '/user-runner/app-users',
    name: 'UserRunnerManage',
    meta: {
      title: '用户与跑腿员',
      icon: 'ep:user',
      alwaysShow: true
    },
    children: [
      reuseRoute('AdminUser', {
        path: 'app-users',
        alias: '/user-manage/app-users'
      }),
      reuseRoute('AdminRunnerApplicationManage', {
        path: 'runner-applications',
        alias: '/system-manage/applications'
      }),
      reuseRoute('AdminRunnerManage', {
        path: 'runners',
        alias: '/system-manage/runners'
      })
    ]
  },
  {
    path: '/campus-config',
    component: Layout,
    redirect: '/campus-config/organization',
    name: 'CampusConfigManage',
    meta: {
      title: '校园基础配置',
      icon: 'ep:office-building',
      alwaysShow: true
    },
    children: [
      reuseRoute('AdminOrganizationManage', {
        path: 'organization',
        alias: '/system-manage/organization'
      }),
      reuseRoute('AdminCategoryManage', {
        path: 'categories',
        alias: '/system-manage/categories',
        meta: {
          title: '服务分类'
        }
      }),
      reuseRoute('AdminLocationManage', {
        path: 'locations',
        alias: '/system-manage/locations'
      }),
      reuseRoute('AdminNoticeManage', {
        path: 'notices',
        alias: '/system-manage/notices'
      })
    ]
  },
  {
    path: '/finance-manage',
    component: Layout,
    redirect: '/finance-manage/payment-records',
    name: 'FinanceManage',
    meta: {
      title: '财务结算',
      icon: 'ep:money',
      alwaysShow: true
    },
    children: [
      reuseRoute('AdminWalletManage'),
      reuseRoute('AdminWalletFlowManage'),
      reuseRoute('AdminWithdrawManage'),
      reuseRoute('AdminPaymentRecordManage'),
      reuseRoute('AdminRefundRecordManage'),
      reuseRoute('AdminOrderFundManage'),
      reuseRoute('AdminPlatformIncomeManage')
    ]
  },
  {
    path: '/strategy-risk',
    component: Layout,
    redirect: '/strategy-risk/pricing-rules',
    name: 'StrategyRiskManage',
    meta: {
      title: '策略与风控',
      icon: 'ep:operation',
      alwaysShow: true
    },
    children: [
      reuseRoute('AdminPricingRuleManage', {
        path: 'pricing-rules',
        alias: '/pricing/rules',
        meta: {
          title: '智能定价',
          icon: 'ep:price-tag'
        }
      }),
      reuseRoute('AdminRiskManage', {
        path: 'risk',
        alias: '/risk/manage',
        meta: {
          title: '风控管理',
          icon: 'ep:warning-filled'
        }
      })
    ]
  },
  {
    path: '/ai',
    component: Layout,
    redirect: '/ai/customer-service',
    name: 'AiManage',
    meta: {
      title: 'AI 能力中心',
      icon: 'ep:cpu',
      alwaysShow: true
    },
    children: [
      reuseRoute('AdminAiCustomerService'),
      reuseRoute('AdminAiOperations'),
      reuseRoute('AdminAiKnowledge'),
      reuseRoute('AdminOcrManage', {
        path: 'ocr-jobs',
        alias: '/ocr/jobs',
        meta: {
          title: 'OCR 任务管理',
          icon: 'ep:document-copy'
        }
      }),
      reuseRoute('AdminAiModelConfig'),
      reuseRoute('AdminAiTools'),
      reuseRoute('AdminAiToolCallLogs')
    ]
  },
  {
    path: '/system-manage',
    component: Layout,
    redirect: '/system-manage/monitor',
    name: 'SystemManage',
    meta: {
      title: '系统运维',
      icon: 'ep:setting',
      alwaysShow: true
    },
    children: [
      reuseRoute('AdminMonitorAlertManage', {
        path: 'monitor',
        alias: '/monitor'
      }),
      reuseRoute('AdminFileManage'),
      reuseRoute('RbacAdminManage'),
      reuseRoute('RbacRoleManage'),
      reuseRoute('AdminSystemConfigManage'),
      reuseRoute('AdminAuditLogManage'),
      reuseRoute('AdminLoginLogManage'),
      reuseRoute('AdminIdempotentRecordManage')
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
