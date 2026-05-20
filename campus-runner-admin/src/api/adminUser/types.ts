/**
 * 后台用户管理模块类型定义。
 *
 * 对应后端接口：
 * GET   /admin-api/v1/users
 * GET   /admin-api/v1/users/{userId}
 * PATCH /admin-api/v1/users/{userId}/status
 */

/**
 * 通用分页返回结构。
 *
 * 必须和后端 PageResult<T> 保持一致。
 */
export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

/**
 * 用户分页查询参数。
 */
export type AdminUserPageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  nickname?: string
  phone?: string
  realName?: string
  studentNo?: string
  userStatus?: number
  runnerStatus?: number
  beginTime?: string
  endTime?: string
}

/**
 * 用户分页列表 VO。
 */
export type AdminUserPageVO = {
  userId: number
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

/**
 * 修改用户状态请求体。
 */
export type AdminUserStatusUpdateDTO = {
  userStatus: number
  remark?: string
}

/**
 * 用户详情：基础信息。
 */
export type AdminUserInfoVO = {
  userId: number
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
  remark?: string
  createTime?: string
  updateTime?: string
}

/**
 * 用户详情：最近一次跑腿员申请信息。
 */
export type AdminRunnerApplicationInfoVO = {
  applicationId: number
  applicationNo: string
  userId: number
  realName: string
  phone: string
  studentNo?: string
  college?: string
  dormLocationId?: number
  dormLocationName?: string
  studentCardFileId?: number
  auditStatus: number
  auditUser?: number
  auditTime?: string
  rejectReason?: string
  createTime?: string
}

/**
 * 用户详情：钱包信息。
 */
export type AdminWalletInfoVO = {
  walletId: number
  accountNo: string
  userId: number
  availableBalance: number
  frozenBalance: number
  totalIncome: number
  totalWithdraw: number
  accountStatus: number
  createTime?: string
}

/**
 * 用户详情 VO。
 */
export type AdminUserDetailVO = {
  userInfo: AdminUserInfoVO
  runnerApplication?: AdminRunnerApplicationInfoVO | null
  wallet?: AdminWalletInfoVO | null
}
