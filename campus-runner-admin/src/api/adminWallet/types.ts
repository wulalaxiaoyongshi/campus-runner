export type PageResult<T> = {
  pageNo: number
  pageSize: number
  total: number
  records: T[]
}

export type AdminWalletPageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  accountNo?: string
  userId?: number
  accountStatus?: number
  beginTime?: string
  endTime?: string
}

export type AdminWalletFlowPageQueryParams = {
  pageNo: number
  pageSize: number
  schoolId?: number
  campusId?: number
  walletId?: number
  userId?: number
  bizNo?: string
  flowType?: number
  direction?: number
  flowStatus?: number
  beginTime?: string
  endTime?: string
}

export type AdminWalletPageVO = {
  walletId: number
  schoolId?: number
  campusId?: number
  accountNo?: string
  userId: number
  availableBalance?: number | string
  frozenBalance?: number | string
  totalIncome?: number | string
  totalWithdraw?: number | string
  accountStatus?: number
  accountStatusText?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type AdminWalletFlowPageVO = {
  flowId: number
  schoolId?: number
  campusId?: number
  flowNo?: string
  walletId?: number
  userId?: number
  relatedOrderId?: number
  relatedOrderNo?: string
  relatedWithdrawId?: number
  bizNo?: string
  idempotentKey?: string
  flowType?: number
  flowTypeText?: string
  direction?: number
  directionText?: string
  amount?: number | string
  availableBefore?: number | string
  availableAfter?: number | string
  frozenBefore?: number | string
  frozenAfter?: number | string
  flowStatus?: number
  flowStatusText?: string
  remark?: string
  createTime?: string
}
