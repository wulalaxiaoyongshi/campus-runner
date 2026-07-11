import request from '@/axios'
import type {
  PageResult,
  RiskBlacklistCreateRequest,
  RiskBlacklistPageQueryParams,
  RiskBlacklistRemoveRequest,
  RiskBlacklistVO,
  RiskCaseAssignRequest,
  RiskCaseDetailVO,
  RiskCaseHandleRequest,
  RiskCasePageQueryParams,
  RiskCaseVO,
  RiskEventPageQueryParams,
  RiskEventVO,
  RiskOperationVO,
  RiskRuleCreateRequest,
  RiskRuleDeleteRequest,
  RiskRulePageQueryParams,
  RiskRuleUpdateRequest,
  RiskRuleVO,
  RiskStatisticsQueryParams,
  RiskStatisticsVO
} from './types'

export const pageRiskBlacklists = (
  params: RiskBlacklistPageQueryParams
): Promise<IResponse<PageResult<RiskBlacklistVO>>> => {
  return request.get({
    url: '/risk/blacklists',
    params
  })
}

export const createRiskBlacklist = (
  data: RiskBlacklistCreateRequest
): Promise<IResponse<RiskOperationVO>> => {
  return request.post({
    url: '/risk/blacklists',
    data
  })
}

export const removeRiskBlacklist = (
  blacklistId: number,
  data: RiskBlacklistRemoveRequest
): Promise<IResponse<RiskOperationVO>> => {
  return request.delete({
    url: `/risk/blacklists/${blacklistId}`,
    data
  })
}

export const pageRiskCases = (
  params: RiskCasePageQueryParams
): Promise<IResponse<PageResult<RiskCaseVO>>> => {
  return request.get({
    url: '/risk/cases',
    params
  })
}

export const getRiskCaseDetail = (caseId: number): Promise<IResponse<RiskCaseDetailVO>> => {
  return request.get({
    url: `/risk/cases/${caseId}`
  })
}

export const assignRiskCase = (
  caseId: number,
  data: RiskCaseAssignRequest
): Promise<IResponse<RiskOperationVO>> => {
  return request.post({
    url: `/risk/cases/${caseId}/assign`,
    data
  })
}

export const handleRiskCase = (
  caseId: number,
  data: RiskCaseHandleRequest
): Promise<IResponse<RiskOperationVO>> => {
  return request.post({
    url: `/risk/cases/${caseId}/handle`,
    data
  })
}

export const pageRiskEvents = (
  params: RiskEventPageQueryParams
): Promise<IResponse<PageResult<RiskEventVO>>> => {
  return request.get({
    url: '/risk/events',
    params
  })
}

export const getRiskEventDetail = (eventId: number): Promise<IResponse<RiskEventVO>> => {
  return request.get({
    url: `/risk/events/${eventId}`
  })
}

export const pageRiskRules = (
  params: RiskRulePageQueryParams
): Promise<IResponse<PageResult<RiskRuleVO>>> => {
  return request.get({
    url: '/risk/rules',
    params
  })
}

export const createRiskRule = (data: RiskRuleCreateRequest): Promise<IResponse<RiskRuleVO>> => {
  return request.post({
    url: '/risk/rules',
    data
  })
}

export const updateRiskRule = (
  ruleId: number,
  data: RiskRuleUpdateRequest
): Promise<IResponse<RiskRuleVO>> => {
  return request.put({
    url: `/risk/rules/${ruleId}`,
    data
  })
}

export const deleteRiskRule = (
  ruleId: number,
  data: RiskRuleDeleteRequest
): Promise<IResponse<RiskOperationVO>> => {
  return request.delete({
    url: `/risk/rules/${ruleId}`,
    data
  })
}

export const getRiskStatistics = (
  params: RiskStatisticsQueryParams
): Promise<IResponse<RiskStatisticsVO>> => {
  return request.get({
    url: '/risk/statistics',
    params
  })
}
