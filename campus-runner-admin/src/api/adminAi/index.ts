import request from '@/axios'
import type {
  AiModelConfigUpdateRequest,
  AiModelConfigVO,
  AiToolCallLogPageQueryParams,
  AiToolCallLogVO,
  AiToolDefinitionVO,
  AiToolUpdateRequest,
  PageResult
} from './types'

export const getAiModelConfig = (profileCode: string): Promise<IResponse<AiModelConfigVO>> => {
  return request.get({
    url: `/ai/model-config/${profileCode}`
  })
}

export const updateAiModelConfig = (
  profileCode: string,
  data: AiModelConfigUpdateRequest
): Promise<IResponse<AiModelConfigVO>> => {
  return request.put({
    url: `/ai/model-config/${profileCode}`,
    data
  })
}

export const listAiTools = (): Promise<IResponse<AiToolDefinitionVO[]>> => {
  return request.get({
    url: '/ai/tools'
  })
}

export const updateAiTool = (
  toolName: string,
  data: AiToolUpdateRequest
): Promise<IResponse<AiToolDefinitionVO>> => {
  return request.put({
    url: `/ai/tools/${toolName}`,
    data
  })
}

export const pageAiToolCallLogs = (
  params: AiToolCallLogPageQueryParams
): Promise<IResponse<PageResult<AiToolCallLogVO>>> => {
  return request.get({
    url: '/ai/tool-call-logs',
    params
  })
}
