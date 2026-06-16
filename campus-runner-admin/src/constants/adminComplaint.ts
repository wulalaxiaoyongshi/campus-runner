import type {
  AdminComplaintDetailVO,
  AdminComplaintHandleAction,
  AdminComplaintPageVO
} from '@/api/adminComplaint/types'

export const COMPLAINT_STATUS = {
  PENDING: 0,
  PROCESSING: 1,
  REFUNDED: 2,
  SETTLED: 3,
  REJECTED: 4,
  CLOSED: 5
} as const

export const COMPLAINT_TYPE_OPTIONS = [
  { label: '未送达', value: 1 },
  { label: '送达超时', value: 2 },
  { label: '物品丢失', value: 3 },
  { label: '取错物品', value: 4 },
  { label: '服务态度问题', value: 5 },
  { label: '联系不上跑腿员', value: 6 },
  { label: '其他', value: 7 }
]

export const COMPLAINT_STATUS_OPTIONS = [
  { label: '待处理', value: COMPLAINT_STATUS.PENDING },
  { label: '处理中', value: COMPLAINT_STATUS.PROCESSING },
  { label: '已退款', value: COMPLAINT_STATUS.REFUNDED },
  { label: '已结算', value: COMPLAINT_STATUS.SETTLED },
  { label: '已驳回', value: COMPLAINT_STATUS.REJECTED },
  { label: '已关闭', value: COMPLAINT_STATUS.CLOSED }
]

export const COMPLAINT_HANDLE_ACTION_OPTIONS: Array<{
  label: string
  value: AdminComplaintHandleAction
}> = [
  { label: '全额退款', value: 'REFUND' },
  { label: '结算订单', value: 'SETTLE' },
  { label: '驳回投诉', value: 'REJECT' },
  { label: '关闭投诉', value: 'CLOSE' }
]

export const COMPLAINT_HANDLE_CONFIRM_TEXT: Record<AdminComplaintHandleAction, string> = {
  REFUND: '确认全额退款并结束本次投诉处理吗？退款金额以当前订单金额为准。',
  SETTLE: '确认判定订单履约完成并结算给跑腿员吗？该操作会改变订单资金状态。',
  REJECT: '确认驳回本次投诉吗？订单将按后端规则恢复到对应状态。',
  CLOSE: '确认关闭本次投诉和相关订单吗？请确认资金状态已经满足后端要求。'
}

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const getComplaintTypeText = (
  row?: Pick<AdminComplaintPageVO | AdminComplaintDetailVO, 'complaintType' | 'complaintTypeText'>
) => row?.complaintTypeText || getOptionLabel(COMPLAINT_TYPE_OPTIONS, row?.complaintType)

export const getComplaintStatusText = (
  row?: Pick<
    AdminComplaintPageVO | AdminComplaintDetailVO,
    'complaintStatus' | 'complaintStatusText'
  >
) => row?.complaintStatusText || getOptionLabel(COMPLAINT_STATUS_OPTIONS, row?.complaintStatus)

export const getComplaintStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === COMPLAINT_STATUS.REFUNDED || status === COMPLAINT_STATUS.SETTLED) {
    return 'success'
  }

  if (status === COMPLAINT_STATUS.REJECTED || status === COMPLAINT_STATUS.CLOSED) {
    return 'info'
  }

  if (status === COMPLAINT_STATUS.PROCESSING) {
    return 'warning'
  }

  return 'danger'
}

export const canHandleComplaint = (row?: AdminComplaintPageVO | AdminComplaintDetailVO | null) => {
  return (
    !!row &&
    (row.complaintStatus === COMPLAINT_STATUS.PENDING ||
      row.complaintStatus === COMPLAINT_STATUS.PROCESSING)
  )
}
