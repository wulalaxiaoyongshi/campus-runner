import request from '@/axios'
import type {
  PageResult,
  PriceSimulationRequest,
  PriceSimulationVO,
  PricingRulePageQueryParams,
  PricingRuleSaveRequest,
  PricingRuleStatusRequest,
  PricingRuleVO
} from './types'

export const pagePricingRules = (
  params: PricingRulePageQueryParams
): Promise<IResponse<PageResult<PricingRuleVO>>> => {
  return request.get({
    url: '/pricing/rules',
    params
  })
}

export const createPricingRule = (
  data: PricingRuleSaveRequest
): Promise<IResponse<PricingRuleVO>> => {
  return request.post({
    url: '/pricing/rules',
    data
  })
}

export const getPricingRuleDetail = (ruleId: number): Promise<IResponse<PricingRuleVO>> => {
  return request.get({
    url: `/pricing/rules/${ruleId}`
  })
}

export const updatePricingRule = (
  ruleId: number,
  data: PricingRuleSaveRequest
): Promise<IResponse<PricingRuleVO>> => {
  return request.put({
    url: `/pricing/rules/${ruleId}`,
    data
  })
}

export const deletePricingRule = (ruleId: number): Promise<IResponse<boolean>> => {
  return request.delete({
    url: `/pricing/rules/${ruleId}`
  })
}

export const updatePricingRuleStatus = (
  ruleId: number,
  data: PricingRuleStatusRequest
): Promise<IResponse<PricingRuleVO>> => {
  return request.patch({
    url: `/pricing/rules/${ruleId}/status`,
    data
  })
}

export const simulateOrderPricing = (
  data: PriceSimulationRequest
): Promise<IResponse<PriceSimulationVO>> => {
  return request.post({
    url: '/pricing/simulations',
    data
  })
}
