export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminAuditLogPageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  adminId?: number
  adminUsername?: string
  moduleName?: string
  operationType?: string
  bizNo?: string
  successFlag?: number
  traceId?: string
  beginTime?: string
  endTime?: string
}

export type AdminLoginLogPageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  loginUserId?: number
  loginUserType?: number
  loginAccount?: string
  loginIp?: string
  loginStatus?: number
  traceId?: string
  beginTime?: string
  endTime?: string
}

export type AdminAuditLogPageVO = {
  logId: number
  schoolId?: number
  campusId?: number
  adminId?: number
  adminUsername?: string
  moduleName?: string
  operationType?: string
  bizId?: number
  bizNo?: string
  requestMethod?: string
  requestUri?: string
  requestIpMasked?: string
  successFlag?: number
  successFlagText?: string
  errorMessage?: string
  traceId?: string
  operationTime?: string
}

export type AdminLoginLogPageVO = {
  logId: number
  loginUserId?: number
  loginUserType?: number
  loginUserTypeText?: string
  loginAccount?: string
  loginIpMasked?: string
  loginDevice?: string
  userAgentSummary?: string
  loginStatus?: number
  loginStatusText?: string
  failReason?: string
  traceId?: string
  loginTime?: string
}
