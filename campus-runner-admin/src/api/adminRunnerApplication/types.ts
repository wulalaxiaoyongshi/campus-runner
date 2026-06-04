export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminRunnerApplicationPageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  applicationNo?: string
  userId?: number
  realName?: string
  phone?: string
  studentNo?: string
  auditStatus?: number
  beginTime?: string
  endTime?: string
}

export type AdminRunnerApplicationPageVO = {
  applicationId: number
  schoolId: number
  campusId: number
  applicationNo: string
  userId: number
  realName: string
  phone: string
  studentNo?: string
  college?: string
  dormLocationName?: string
  auditStatus: number
  auditUser?: number
  auditTime?: string
  rejectReason?: string
  createTime?: string
}

export type AdminRunnerApplicationDetailVO = {
  applicationId: number
  schoolId: number
  campusId: number
  applicationNo: string
  userId: number
  realName: string
  phone: string
  studentNo?: string
  college?: string
  dormLocationId?: number
  dormLocationName?: string
  studentCardFileId: number
  studentCardPreviewUrl?: string
  auditStatus: number
  auditUser?: number
  auditTime?: string
  rejectReason?: string
  version: number
  createTime?: string
  updateTime?: string
}

export type AdminRunnerApplicationApproveRequest = {
  remark?: string
}

export type AdminRunnerApplicationRejectRequest = {
  rejectReason: string
}
