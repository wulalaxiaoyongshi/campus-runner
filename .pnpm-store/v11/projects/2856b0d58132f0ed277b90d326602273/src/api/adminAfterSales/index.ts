import request from '@/axios'
import type {
  AfterSalesAssignRequest,
  AfterSalesCaseDetailVO,
  AfterSalesCasePageQueryParams,
  AfterSalesCasePageVO,
  AfterSalesCloseRequest,
  AfterSalesNoteRequest,
  AfterSalesNoteVO,
  AfterSalesOperationResultVO,
  PageResult
} from './types'

export const pageAfterSalesCases = (
  params: AfterSalesCasePageQueryParams
): Promise<IResponse<PageResult<AfterSalesCasePageVO>>> => {
  return request.get({
    url: '/after-sales-cases',
    params
  })
}

export const getAfterSalesCaseDetail = (
  caseId: number
): Promise<IResponse<AfterSalesCaseDetailVO>> => {
  return request.get({
    url: `/after-sales-cases/${caseId}`
  })
}

export const assignAfterSalesCase = (
  caseId: number,
  data: AfterSalesAssignRequest
): Promise<IResponse<AfterSalesOperationResultVO>> => {
  return request.post({
    url: `/after-sales-cases/${caseId}/assign`,
    data
  })
}

export const addAfterSalesNote = (
  caseId: number,
  data: AfterSalesNoteRequest
): Promise<IResponse<AfterSalesNoteVO>> => {
  return request.post({
    url: `/after-sales-cases/${caseId}/notes`,
    data
  })
}

export const closeAfterSalesCase = (
  caseId: number,
  data: AfterSalesCloseRequest
): Promise<IResponse<AfterSalesOperationResultVO>> => {
  return request.post({
    url: `/after-sales-cases/${caseId}/close`,
    data
  })
}
