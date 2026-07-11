export type EtaConfigVO = {
  id?: number
  schoolId?: number
  campusId?: number
  enabled?: number
  enabledName?: string
  recalculateIntervalSeconds?: number
  locationChangeThresholdMeters?: number
  fallbackPickupMinutes?: number
  fallbackDeliveryMinutesPerKm?: number | string
  modelMode?: string
  modelModeName?: string
  activeModelVersion?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type EtaConfigUpdateRequest = {
  requestId: string
  enabled: number
  recalculateIntervalSeconds: number
  locationChangeThresholdMeters: number
  fallbackPickupMinutes: number
  fallbackDeliveryMinutesPerKm: number | string
  modelMode: string
  activeModelVersion: string
  version: number
}

export type EtaBacktestStartRequest = {
  requestId: string
  modelVersion: string
  startTime: string
  endTime: string
  sampleLimit: number
}

export type EtaBacktestJobVO = {
  id?: number
  jobNo?: string
  requestId?: string
  schoolId?: number
  campusId?: number
  modelVersion?: string
  startTime?: string
  endTime?: string
  jobStatus?: number
  jobStatusName?: string
  sampleCount?: number
  maeMinutes?: number | string
  rmseMinutes?: number | string
  within10MinutesRate?: number | string
  p50ErrorMinutes?: number | string
  p90ErrorMinutes?: number | string
  startedAt?: string
  finishedAt?: string
  failReason?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type EtaModelMetricQueryParams = {
  modelVersion?: string
  beginTime?: string
  endTime?: string
  limit?: number
}

export type EtaModelMetricVO = {
  id?: number
  schoolId?: number
  campusId?: number
  modelVersion?: string
  sampleCount?: number
  maeMinutes?: number | string
  rmseMinutes?: number | string
  within10MinutesRate?: number | string
  p50ErrorMinutes?: number | string
  p90ErrorMinutes?: number | string
  periodStart?: string
  periodEnd?: string
  sourceJobId?: number
  createTime?: string
}

export type EtaModelMetricListVO = {
  modelVersion?: string
  total?: number
  records?: EtaModelMetricVO[]
}
