import request from '@/axios'
import type {
  AdminComplaintDetailVO,
  AdminComplaintHandleRequest,
  AdminComplaintHandleVO,
  AdminComplaintPageQueryParams,
  AdminComplaintPageVO,
  AiComplaintAnalysisFeedbackRequest,
  AiRequestIdBody,
  AiComplaintAnalysisVO,
  PageResult
} from './types'

export const getAdminComplaintPageApi = (
  params: AdminComplaintPageQueryParams
): Promise<IResponse<PageResult<AdminComplaintPageVO>>> => {
  return request.get({
    url: '/complaints',
    params
  })
}

export const getAdminComplaintDetailApi = (
  complaintId: number
): Promise<IResponse<AdminComplaintDetailVO>> => {
  return request.get({
    url: `/complaints/${complaintId}`
  })
}

export const handleAdminComplaintApi = (
  complaintId: number,
  data: AdminComplaintHandleRequest
): Promise<IResponse<AdminComplaintHandleVO>> => {
  return request.post({
    url: `/complaints/${complaintId}/handle`,
    data
  })
}

export const generateComplaintAiAnalysis = (
  complaintId: number,
  data: AiRequestIdBody
): Promise<IResponse<AiComplaintAnalysisVO>> => {
  return request.post({
    url: `/complaints/${complaintId}/ai-analysis`,
    data,
    headers: {
      'Idempotency-Key': data.requestId
    }
  })
}

export const getComplaintAiAnalysis = (
  complaintId: number
): Promise<IResponse<AiComplaintAnalysisVO>> => {
  return request.get({
    url: `/complaints/${complaintId}/ai-analysis`
  })
}

export const regenerateComplaintAiAnalysis = (
  complaintId: number,
  data: AiRequestIdBody
): Promise<IResponse<AiComplaintAnalysisVO>> => {
  return request.post({
    url: `/complaints/${complaintId}/ai-analysis/regenerate`,
    data,
    headers: {
      'Idempotency-Key': data.requestId
    }
  })
}

export const feedbackComplaintAiAnalysis = (
  analysisId: number,
  data: AiComplaintAnalysisFeedbackRequest
): Promise<IResponse<boolean>> => {
  return request.post({
    url: `/ai/complaint-analyses/${analysisId}/feedback`,
    data
  })
}
