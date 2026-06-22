import request from '@/axios'
import type {
  OrderTimeoutOperationResultVO,
  OrderTimeoutRuleUpdateRequest,
  OrderTimeoutRuleVO,
  OrderTimeoutTaskDetailVO,
  OrderTimeoutTaskPageQueryParams,
  OrderTimeoutTaskPageVO,
  PageResult,
  TimeoutCompensationScanRequest,
  TimeoutCompensationScanResultVO,
  TimeoutTaskCancelRequest,
  TimeoutTaskRetryRequest
} from './types'

export const listOrderTimeoutRules = (): Promise<IResponse<OrderTimeoutRuleVO[]>> => {
  return request.get({
    url: '/order-timeout-rules'
  })
}

export const updateOrderTimeoutRule = (
  ruleCode: string,
  data: OrderTimeoutRuleUpdateRequest
): Promise<IResponse<OrderTimeoutRuleVO>> => {
  return request.put({
    url: `/order-timeout-rules/${ruleCode}`,
    data
  })
}

export const pageOrderTimeoutTasks = (
  params: OrderTimeoutTaskPageQueryParams
): Promise<IResponse<PageResult<OrderTimeoutTaskPageVO>>> => {
  return request.get({
    url: '/order-timeout-tasks',
    params
  })
}

export const getOrderTimeoutTaskDetail = (
  taskId: number
): Promise<IResponse<OrderTimeoutTaskDetailVO>> => {
  return request.get({
    url: `/order-timeout-tasks/${taskId}`
  })
}

export const compensationScanOrderTimeoutTasks = (
  data: TimeoutCompensationScanRequest
): Promise<IResponse<TimeoutCompensationScanResultVO>> => {
  return request.post({
    url: '/order-timeout-tasks/compensation-scan',
    data
  })
}

export const retryOrderTimeoutTask = (
  taskId: number,
  data: TimeoutTaskRetryRequest
): Promise<IResponse<OrderTimeoutOperationResultVO>> => {
  return request.post({
    url: `/order-timeout-tasks/${taskId}/retry`,
    data
  })
}

export const cancelOrderTimeoutTask = (
  taskId: number,
  data: TimeoutTaskCancelRequest
): Promise<IResponse<OrderTimeoutOperationResultVO>> => {
  return request.post({
    url: `/order-timeout-tasks/${taskId}/cancel`,
    data
  })
}
