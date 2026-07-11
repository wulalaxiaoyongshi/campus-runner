import request from '@/axios'
import type {
  OcrJobPageQueryParams,
  OcrJobVO,
  OcrManualReviewRequest,
  OcrReprocessRequest,
  OcrStatisticsVO,
  PageResult
} from './types'

export const pageOcrJobs = (
  params: OcrJobPageQueryParams
): Promise<IResponse<PageResult<OcrJobVO>>> => {
  return request.get({
    url: '/ocr/jobs',
    params
  })
}

export const getOcrJobDetail = (jobId: number): Promise<IResponse<OcrJobVO>> => {
  return request.get({
    url: `/ocr/jobs/${jobId}`
  })
}

export const manualReviewOcrJob = (
  jobId: number,
  data: OcrManualReviewRequest
): Promise<IResponse<OcrJobVO>> => {
  return request.post({
    url: `/ocr/jobs/${jobId}/manual-review`,
    data
  })
}

export const reprocessOcrJob = (
  jobId: number,
  data: OcrReprocessRequest
): Promise<IResponse<OcrJobVO>> => {
  return request.post({
    url: `/ocr/jobs/${jobId}/reprocess`,
    data
  })
}

export const getOcrStatistics = (): Promise<IResponse<OcrStatisticsVO>> => {
  return request.get({
    url: '/ocr/statistics'
  })
}
