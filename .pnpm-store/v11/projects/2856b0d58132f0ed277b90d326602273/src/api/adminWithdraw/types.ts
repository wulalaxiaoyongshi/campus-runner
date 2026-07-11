export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminWithdrawPageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  withdrawNo?: string
  userId?: number
  walletId?: number
  withdrawStatus?: number
  withdrawAccountType?: number
  auditUser?: number
  beginTime?: string
  endTime?: string
}

export type WithdrawApproveRequest = {
  requestId: string
  remark?: string
}

export type WithdrawRejectRequest = {
  requestId: string
  rejectReason: string
}

export type AdminWithdrawPageVO = {
  withdrawId: number
  schoolId?: number
  campusId?: number
  withdrawNo?: string
  userId: number
  walletId: number
  withdrawAmount?: number | string
  withdrawFee?: number | string
  actualArrivalAmount?: number | string
  withdrawAccountType?: number
  withdrawAccountTypeText?: string
  accountName?: string
  accountNoMasked?: string
  withdrawStatus?: number
  withdrawStatusText?: string
  auditUser?: number
  auditTime?: string
  completeTime?: string
  createTime?: string
}

export type AdminWithdrawDetailVO = AdminWithdrawPageVO & {
  requestId?: string
  transferNo?: string
  thirdTransferId?: string
  rejectReason?: string
  failReason?: string
  remark?: string
  version?: number
  updateTime?: string
}

export type AdminWithdrawOperationVO = {
  withdrawId: number
  withdrawNo?: string
  userId?: number
  walletId?: number
  walletFlowId?: number
  withdrawAmount?: number | string
  withdrawStatus?: number
  withdrawStatusText?: string
  transferNo?: string
  rejectReason?: string
  auditUser?: number
  auditTime?: string
  completeTime?: string
}
