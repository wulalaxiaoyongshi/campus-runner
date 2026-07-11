export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminRunnerPageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  realName?: string
  phone?: string
  studentNo?: string
  college?: string
  runnerStatus?: number
  beginTime?: string
  endTime?: string
}

export type AdminRunnerPageVO = {
  runnerId: number
  schoolId: number
  campusId: number
  nickname?: string
  avatarUrl?: string
  phone?: string
  realName?: string
  studentNo?: string
  college?: string
  gender: number
  userStatus: number
  runnerStatus: number
  lastLoginTime?: string
  lastLoginIp?: string
  createTime?: string
}

export type AdminRunnerStatusUpdateRequest = {
  runnerStatus: number
  remark?: string
}
