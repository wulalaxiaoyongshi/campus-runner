import request from '@/axios'
import type { AdminDashboardOverviewVO } from './types'

export const getAdminDashboardOverviewApi = (): Promise<IResponse<AdminDashboardOverviewVO>> => {
  return request.get({
    url: '/dashboard/overview'
  })
}
