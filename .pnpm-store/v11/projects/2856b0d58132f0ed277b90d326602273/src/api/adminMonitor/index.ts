import request from '@/axios'
import type {
  AdminMonitorOverviewVO,
  AlertAcknowledgeRequest,
  AlertResolveRequest,
  BusinessAlertDetailVO,
  BusinessAlertHandleResultVO,
  BusinessAlertPageQueryParams,
  BusinessAlertPageVO,
  PageResult
} from './types'

export const getAdminMonitorOverviewApi = (): Promise<IResponse<AdminMonitorOverviewVO>> => {
  return request.get({
    url: '/monitor/overview'
  })
}

export const getAdminMonitorAlertPageApi = (
  params: BusinessAlertPageQueryParams
): Promise<IResponse<PageResult<BusinessAlertPageVO>>> => {
  return request.get({
    url: '/monitor/alerts',
    params
  })
}

export const getAdminMonitorAlertDetailApi = (
  alertId: number
): Promise<IResponse<BusinessAlertDetailVO>> => {
  return request.get({
    url: `/monitor/alerts/${alertId}`
  })
}

export const acknowledgeAdminMonitorAlertApi = (
  alertId: number,
  data: AlertAcknowledgeRequest
): Promise<IResponse<BusinessAlertHandleResultVO>> => {
  return request.post({
    url: `/monitor/alerts/${alertId}/acknowledge`,
    data
  })
}

export const resolveAdminMonitorAlertApi = (
  alertId: number,
  data: AlertResolveRequest
): Promise<IResponse<BusinessAlertHandleResultVO>> => {
  return request.post({
    url: `/monitor/alerts/${alertId}/resolve`,
    data
  })
}
