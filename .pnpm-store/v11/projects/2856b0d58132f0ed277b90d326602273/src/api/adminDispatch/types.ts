export type PageResult<T> = {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

export type DispatchConfigVO = {
  id?: number
  schoolId?: number
  campusId?: number
  enabled?: number
  enabledName?: string
  autoDispatchEnabled?: number
  autoDispatchEnabledName?: string
  recommendEnabled?: number
  recommendEnabledName?: string
  maxCandidateCount?: number
  maxDispatchDistanceMeters?: number
  dispatchTimeoutSeconds?: number
  recommendCacheSeconds?: number
  distanceWeight?: number | string
  ratingWeight?: number | string
  creditWeight?: number | string
  activityWeight?: number | string
  modelMode?: string
  modelModeName?: string
  activeModelVersion?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type DispatchConfigUpdateDTO = {
  requestId: string
  enabled: number
  autoDispatchEnabled: number
  recommendEnabled: number
  maxCandidateCount: number
  maxDispatchDistanceMeters: number
  dispatchTimeoutSeconds: number
  recommendCacheSeconds: number
  distanceWeight: number | string
  ratingWeight: number | string
  creditWeight: number | string
  activityWeight: number | string
  modelMode: string
  activeModelVersion: string
  version: number
}

export type DispatchAutoStartDTO = {
  requestId: string
  remark?: string
}

export type DispatchManualAssignDTO = {
  requestId: string
  runnerId: number
  assignReason?: string
}

export type DispatchTaskRetryDTO = {
  requestId: string
  retryReason?: string
}

export type DispatchOperationVO = {
  orderId?: number
  orderNo?: string
  taskId?: number
  taskNo?: string
  dispatchType?: string
  taskStatus?: number
  taskStatusName?: string
  selectedRunnerId?: number
  selectedRunnerName?: string
  operationDesc?: string
  operationTime?: string
}

export type DispatchCandidateQueryDTO = {
  limit?: number
  refresh?: boolean
}

export type DispatchTaskCandidateVO = {
  id?: number
  taskId?: number
  taskNo?: string
  orderId?: number
  orderNo?: string
  runnerId?: number
  runnerName?: string
  runnerPhone?: string
  distanceMeters?: number | string
  distanceScore?: number | string
  ratingScore?: number | string
  creditScore?: number | string
  activityScore?: number | string
  totalScore?: number | string
  scoreDetailJson?: string
  candidateStatus?: number
  candidateStatusName?: string
  createTime?: string
}

export type DispatchCandidateListVO = {
  orderId?: number
  orderNo?: string
  total?: number
  fromCache?: boolean
  candidates?: DispatchTaskCandidateVO[]
}

export type DispatchTaskPageQueryDTO = {
  pageNo: number
  pageSize: number
  taskNo?: string
  orderNo?: string
  orderId?: number
  dispatchType?: string
  taskStatus?: number
  selectedRunnerId?: number
  beginTime?: string
  endTime?: string
}

export type DispatchTaskVO = {
  id?: number
  taskNo?: string
  requestId?: string
  schoolId?: number
  campusId?: number
  orderId?: number
  orderNo?: string
  dispatchType?: string
  dispatchTypeName?: string
  triggerSource?: string
  triggerSourceName?: string
  taskStatus?: number
  taskStatusName?: string
  selectedRunnerId?: number
  selectedRunnerName?: string
  selectedScore?: number | string
  candidateCount?: number
  failReason?: string
  startedAt?: string
  finishedAt?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type DispatchTaskDetailVO = {
  task?: DispatchTaskVO
  candidates?: DispatchTaskCandidateVO[]
}
