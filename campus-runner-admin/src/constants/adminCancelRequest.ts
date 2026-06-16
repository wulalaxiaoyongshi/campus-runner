import type {
  AdminCancelRequestHandleAction,
  AdminCancelRequestPageVO
} from '@/api/adminCancelRequest/types'

export const CANCEL_REQUEST_STATUS = {
  PENDING: 0,
  AGREED: 1,
  REJECTED: 2,
  WITHDRAWN: 3
} as const

export const CANCEL_REQUESTER_TYPE_OPTIONS = [
  { label: '用户', value: 1 },
  { label: '跑腿员', value: 2 },
  { label: '管理员', value: 3 }
]

export const CANCEL_REQUEST_STATUS_OPTIONS = [
  { label: '待处理', value: CANCEL_REQUEST_STATUS.PENDING },
  { label: '已同意', value: CANCEL_REQUEST_STATUS.AGREED },
  { label: '已拒绝', value: CANCEL_REQUEST_STATUS.REJECTED },
  { label: '已撤销', value: CANCEL_REQUEST_STATUS.WITHDRAWN }
]

export const CANCEL_REASON_TYPE_OPTIONS = [
  { label: '其他', value: 0 },
  { label: '不需要了', value: 1 },
  { label: '信息填写错误', value: 2 },
  { label: '等待太久', value: 3 },
  { label: '跑腿员无法配送', value: 4 },
  { label: '异常情况', value: 5 }
]

export const CANCEL_REQUEST_HANDLE_ACTION_OPTIONS: Array<{
  label: string
  value: AdminCancelRequestHandleAction
}> = [
  { label: '同意取消', value: 'AGREE' },
  { label: '驳回申请', value: 'REJECT' }
]

export const CANCEL_REQUEST_HANDLE_CONFIRM_TEXT: Record<AdminCancelRequestHandleAction, string> = {
  AGREE: '确认同意取消申请吗？订单将被取消，已支付订单会按后端规则发起退款。',
  REJECT: '确认驳回取消申请吗？订单将按后端规则恢复到原状态。'
}

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const getRequesterTypeText = (
  row?: Pick<AdminCancelRequestPageVO, 'requesterType' | 'requesterTypeText'>
) => row?.requesterTypeText || getOptionLabel(CANCEL_REQUESTER_TYPE_OPTIONS, row?.requesterType)

export const getCancelReasonTypeText = (
  row?: Pick<AdminCancelRequestPageVO, 'cancelReasonType' | 'cancelReasonTypeText'>
) => row?.cancelReasonTypeText || getOptionLabel(CANCEL_REASON_TYPE_OPTIONS, row?.cancelReasonType)

export const getCancelRequestStatusText = (
  row?: Pick<AdminCancelRequestPageVO, 'cancelStatus' | 'cancelStatusText'>
) => row?.cancelStatusText || getOptionLabel(CANCEL_REQUEST_STATUS_OPTIONS, row?.cancelStatus)

export const getCancelRequestStatusTagType = (status?: number | null): ElementPlusInfoType => {
  if (status === CANCEL_REQUEST_STATUS.AGREED) return 'success'
  if (status === CANCEL_REQUEST_STATUS.PENDING) return 'warning'
  if (status === CANCEL_REQUEST_STATUS.REJECTED) return 'danger'
  return 'info'
}

export const canHandleCancelRequest = (row?: AdminCancelRequestPageVO | null) => {
  return !!row && row.cancelStatus === CANCEL_REQUEST_STATUS.PENDING
}
