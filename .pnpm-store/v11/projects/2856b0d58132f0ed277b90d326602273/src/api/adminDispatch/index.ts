import request from '@/axios'
import type {
  DispatchAutoStartDTO,
  DispatchCandidateListVO,
  DispatchCandidateQueryDTO,
  DispatchConfigUpdateDTO,
  DispatchConfigVO,
  DispatchManualAssignDTO,
  DispatchOperationVO,
  DispatchTaskDetailVO,
  DispatchTaskPageQueryDTO,
  DispatchTaskRetryDTO,
  DispatchTaskVO,
  PageResult
} from './types'

export const getDispatchConfig = (): Promise<IResponse<DispatchConfigVO>> => {
  return request.get({
    url: '/dispatch/config'
  })
}

export const updateDispatchConfig = (
  data: DispatchConfigUpdateDTO
): Promise<IResponse<DispatchConfigVO>> => {
  return request.put({
    url: '/dispatch/config',
    data
  })
}

export const startAutoDispatch = (
  orderId: number,
  data: DispatchAutoStartDTO
): Promise<IResponse<DispatchOperationVO>> => {
  return request.post({
    url: `/dispatch/orders/${orderId}/auto-dispatch`,
    data
  })
}

export const getDispatchCandidates = (
  orderId: number,
  params: DispatchCandidateQueryDTO
): Promise<IResponse<DispatchCandidateListVO>> => {
  return request.get({
    url: `/dispatch/orders/${orderId}/candidates`,
    params
  })
}

export const manualAssign = (
  orderId: number,
  data: DispatchManualAssignDTO
): Promise<IResponse<DispatchOperationVO>> => {
  return request.post({
    url: `/dispatch/orders/${orderId}/manual-assign`,
    data
  })
}

export const getDispatchTasks = (
  params: DispatchTaskPageQueryDTO
): Promise<IResponse<PageResult<DispatchTaskVO>>> => {
  return request.get({
    url: '/dispatch/tasks',
    params
  })
}

export const getDispatchTaskDetail = (taskId: number): Promise<IResponse<DispatchTaskDetailVO>> => {
  return request.get({
    url: `/dispatch/tasks/${taskId}`
  })
}

export const retryDispatchTask = (
  taskId: number,
  data: DispatchTaskRetryDTO
): Promise<IResponse<DispatchOperationVO>> => {
  return request.post({
    url: `/dispatch/tasks/${taskId}/retry`,
    data
  })
}
