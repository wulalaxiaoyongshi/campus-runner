import request from '@/axios'
import type {
  CreditAdjustmentRequest,
  CreditAdjustmentResultVO,
  CreditRecordPageQueryParams,
  CreditRecordVO,
  CreditRuleUpdateRequest,
  CreditRuleVO,
  PageResult,
  ReviewAppealHandleRequest,
  ReviewAppealPageQueryParams,
  ReviewAppealVO,
  ReviewOperationResultVO,
  ReviewPageQueryParams,
  ReviewPageVO,
  ReviewVisibilityUpdateRequest,
  ReviewVO
} from './types'

export const listCreditRules = (): Promise<IResponse<CreditRuleVO[]>> => {
  return request.get({
    url: '/credit/rules'
  })
}

export const updateCreditRule = (
  ruleCode: string,
  data: CreditRuleUpdateRequest
): Promise<IResponse<CreditRuleVO>> => {
  return request.put({
    url: `/credit/rules/${ruleCode}`,
    data
  })
}

export const pageCreditRecords = (
  params: CreditRecordPageQueryParams
): Promise<IResponse<PageResult<CreditRecordVO>>> => {
  return request.get({
    url: '/credit/records',
    params
  })
}

export const adjustCredit = (
  data: CreditAdjustmentRequest
): Promise<IResponse<CreditAdjustmentResultVO>> => {
  return request.post({
    url: '/credit/adjustments',
    data
  })
}

export const pageReviews = (
  params: ReviewPageQueryParams
): Promise<IResponse<PageResult<ReviewPageVO>>> => {
  return request.get({
    url: '/reviews',
    params
  })
}

export const getReviewDetail = (reviewId: number): Promise<IResponse<ReviewVO>> => {
  return request.get({
    url: `/reviews/${reviewId}`
  })
}

export const updateReviewVisibility = (
  reviewId: number,
  data: ReviewVisibilityUpdateRequest
): Promise<IResponse<ReviewOperationResultVO>> => {
  return request.patch({
    url: `/reviews/${reviewId}/visibility`,
    data
  })
}

export const pageReviewAppeals = (
  params: ReviewAppealPageQueryParams
): Promise<IResponse<PageResult<ReviewAppealVO>>> => {
  return request.get({
    url: '/review-appeals',
    params
  })
}

export const handleReviewAppeal = (
  appealId: number,
  data: ReviewAppealHandleRequest
): Promise<IResponse<ReviewAppealVO>> => {
  return request.post({
    url: `/review-appeals/${appealId}/handle`,
    data
  })
}
