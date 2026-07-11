import request from '@/axios'
import type {
  EtaBacktestJobVO,
  EtaBacktestStartRequest,
  EtaConfigUpdateRequest,
  EtaConfigVO,
  EtaModelMetricListVO,
  EtaModelMetricQueryParams
} from './types'

export const getEtaConfig = (): Promise<IResponse<EtaConfigVO>> => {
  return request.get({
    url: '/eta/config'
  })
}

export const updateEtaConfig = (data: EtaConfigUpdateRequest): Promise<IResponse<EtaConfigVO>> => {
  return request.put({
    url: '/eta/config',
    data
  })
}

export const startEtaBacktest = (
  data: EtaBacktestStartRequest
): Promise<IResponse<EtaBacktestJobVO>> => {
  return request.post({
    url: '/eta/backtests',
    data
  })
}

export const getEtaModelMetrics = (
  params: EtaModelMetricQueryParams
): Promise<IResponse<EtaModelMetricListVO>> => {
  return request.get({
    url: '/eta/model-metrics',
    params
  })
}
