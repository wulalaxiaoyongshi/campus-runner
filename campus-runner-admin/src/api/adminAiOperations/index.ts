import request from '@/axios'
import { postSseRequest, type PostSseRequestOptions } from '@/utils/postSseRequest'
import type {
  OpsAiExportRequest,
  OpsAiQueryFeedbackRequest,
  OpsAiQueryHistoryPageQueryParams,
  OpsAiQueryHistoryVO,
  OpsAiQueryRequest,
  OpsAiQueryResultVO,
  OpsAiSessionCreateRequest,
  OpsAiSessionPageQueryParams,
  OpsAiSessionVO,
  OpsMetricCatalogVO,
  PageResult
} from './types'

export const listOpsMetricCatalog = (): Promise<IResponse<OpsMetricCatalogVO[]>> => {
  return request.get({
    url: '/ai/operations/metric-catalog'
  })
}

export const createOpsAiSession = (
  data: OpsAiSessionCreateRequest
): Promise<IResponse<OpsAiSessionVO>> => {
  return request.post({
    url: '/ai/operations/sessions',
    data
  })
}

export const pageOpsAiSessions = (
  params: OpsAiSessionPageQueryParams
): Promise<IResponse<PageResult<OpsAiSessionVO>>> => {
  return request.get({
    url: '/ai/operations/sessions',
    params
  })
}

export const getOpsAiSession = (sessionId: number): Promise<IResponse<OpsAiSessionVO>> => {
  return request.get({
    url: `/ai/operations/sessions/${sessionId}`
  })
}

export const queryOpsAi = (
  sessionId: number,
  data: OpsAiQueryRequest
): Promise<IResponse<OpsAiQueryResultVO>> => {
  return request.post({
    url: `/ai/operations/sessions/${sessionId}/query`,
    data,
    headers: {
      'Idempotency-Key': data.requestId
    }
  })
}

export const streamOpsAiQuery = (
  sessionId: number,
  data: OpsAiQueryRequest,
  options: Pick<PostSseRequestOptions<OpsAiQueryRequest>, 'signal' | 'onEvent'> & {
    headers?: Record<string, string>
  }
): Promise<void> => {
  return postSseRequest({
    url: `/ai/operations/sessions/${sessionId}/query/stream`,
    data,
    signal: options.signal,
    headers: {
      'Idempotency-Key': data.requestId,
      ...(options.headers || {})
    },
    onEvent: options.onEvent
  })
}

export const pageOpsAiQueryHistory = (
  params: OpsAiQueryHistoryPageQueryParams
): Promise<IResponse<PageResult<OpsAiQueryHistoryVO>>> => {
  return request.get({
    url: '/ai/operations/query-history',
    params
  })
}

export const getOpsAiQueryResult = (queryId: number): Promise<IResponse<OpsAiQueryResultVO>> => {
  return request.get({
    url: `/ai/operations/queries/${queryId}`
  })
}

export const feedbackOpsAiQuery = (
  queryId: number,
  data: OpsAiQueryFeedbackRequest
): Promise<IResponse<boolean>> => {
  return request.post({
    url: `/ai/operations/queries/${queryId}/feedback`,
    data
  })
}

export const exportOpsAiQuery = (
  queryId: number,
  data: OpsAiExportRequest
): Promise<IResponse<unknown>> => {
  return request.post({
    url: `/ai/operations/queries/${queryId}/exports`,
    data,
    headers: {
      'Idempotency-Key': data.requestId
    }
  })
}
