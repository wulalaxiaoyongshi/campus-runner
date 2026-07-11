import type { TagProps } from 'element-plus'
import type { AfterSalesCaseDetailVO, AfterSalesCasePageVO } from '@/api/adminAfterSales/types'

export const AFTER_SALES_CASE_STATUS = {
  SUBMITTED: 0,
  WAIT_EVIDENCE: 1,
  PROCESSING: 2,
  WAIT_USER_CONFIRM: 3,
  RESOLVED: 4,
  CLOSED: 5,
  REJECTED: 6,
  CANCELLED: 7
} as const

export const AFTER_SALES_CASE_TYPE_OPTIONS = [
  { label: '投诉', value: 1 },
  { label: '订单取消', value: 2 },
  { label: '退款', value: 3 },
  { label: '评价申诉', value: 4 },
  { label: '其他', value: 5 }
]

export const AFTER_SALES_SOURCE_TYPE_OPTIONS = [
  { label: '投诉', value: 'COMPLAINT' },
  { label: '订单取消申请', value: 'ORDER_CANCEL' },
  { label: '退款记录', value: 'REFUND' },
  { label: '评价申诉', value: 'REVIEW_APPEAL' },
  { label: '其他', value: 'OTHER' }
]

export const AFTER_SALES_CASE_STATUS_OPTIONS = [
  { label: '已提交', value: AFTER_SALES_CASE_STATUS.SUBMITTED },
  { label: '待补充证据', value: AFTER_SALES_CASE_STATUS.WAIT_EVIDENCE },
  { label: '处理中', value: AFTER_SALES_CASE_STATUS.PROCESSING },
  { label: '待用户确认', value: AFTER_SALES_CASE_STATUS.WAIT_USER_CONFIRM },
  { label: '已解决', value: AFTER_SALES_CASE_STATUS.RESOLVED },
  { label: '已关闭', value: AFTER_SALES_CASE_STATUS.CLOSED },
  { label: '已驳回', value: AFTER_SALES_CASE_STATUS.REJECTED },
  { label: '已取消', value: AFTER_SALES_CASE_STATUS.CANCELLED }
]

export const AFTER_SALES_PRIORITY_OPTIONS = [
  { label: '低', value: 1 },
  { label: '普通', value: 2 },
  { label: '高', value: 3 },
  { label: '紧急', value: 4 }
]

export const AFTER_SALES_NOTE_TYPE_OPTIONS = [
  { label: '普通备注', value: 1 },
  { label: '处理结论', value: 2 },
  { label: '风险提示', value: 3 }
]

export const AFTER_SALES_NOTE_VISIBILITY_OPTIONS = [
  { label: '仅后台', value: 0 },
  { label: '用户可见', value: 1 }
]

export const AFTER_SALES_CLOSE_STATUS_OPTIONS = [
  { label: '已解决', value: AFTER_SALES_CASE_STATUS.RESOLVED },
  { label: '已关闭', value: AFTER_SALES_CASE_STATUS.CLOSED },
  { label: '已驳回', value: AFTER_SALES_CASE_STATUS.REJECTED }
]

type OptionItem = {
  label: string
  value: number | string | boolean
}

export const getAfterSalesOptionLabel = (
  options: OptionItem[],
  value?: number | string | boolean | null
) => {
  if (value === undefined || value === null || value === '') return '-'
  return options.find((item) => item.value === value)?.label || String(value)
}

export const getAfterSalesCaseTypeText = (
  row?: Pick<AfterSalesCasePageVO | AfterSalesCaseDetailVO, 'caseType' | 'caseTypeText'>
) => row?.caseTypeText || getAfterSalesOptionLabel(AFTER_SALES_CASE_TYPE_OPTIONS, row?.caseType)

export const getAfterSalesSourceTypeText = (
  row?: Pick<AfterSalesCasePageVO | AfterSalesCaseDetailVO, 'sourceType' | 'sourceTypeText'>
) =>
  row?.sourceTypeText || getAfterSalesOptionLabel(AFTER_SALES_SOURCE_TYPE_OPTIONS, row?.sourceType)

export const getAfterSalesCaseStatusText = (
  row?: Pick<AfterSalesCasePageVO | AfterSalesCaseDetailVO, 'caseStatus' | 'caseStatusText'>
) =>
  row?.caseStatusText || getAfterSalesOptionLabel(AFTER_SALES_CASE_STATUS_OPTIONS, row?.caseStatus)

export const getAfterSalesPriorityText = (
  row?: Pick<AfterSalesCasePageVO | AfterSalesCaseDetailVO, 'priority' | 'priorityText'>
) => row?.priorityText || getAfterSalesOptionLabel(AFTER_SALES_PRIORITY_OPTIONS, row?.priority)

export const getAfterSalesNoteVisibilityText = (
  visibility?: number | null,
  visibilityText?: string
) => visibilityText || getAfterSalesOptionLabel(AFTER_SALES_NOTE_VISIBILITY_OPTIONS, visibility)

export const getAfterSalesCaseStatusTagType = (status?: number | null): TagProps['type'] => {
  const map: Record<number, TagProps['type']> = {
    [AFTER_SALES_CASE_STATUS.SUBMITTED]: 'primary',
    [AFTER_SALES_CASE_STATUS.WAIT_EVIDENCE]: 'warning',
    [AFTER_SALES_CASE_STATUS.PROCESSING]: 'warning',
    [AFTER_SALES_CASE_STATUS.WAIT_USER_CONFIRM]: 'primary',
    [AFTER_SALES_CASE_STATUS.RESOLVED]: 'success',
    [AFTER_SALES_CASE_STATUS.CLOSED]: 'info',
    [AFTER_SALES_CASE_STATUS.REJECTED]: 'danger',
    [AFTER_SALES_CASE_STATUS.CANCELLED]: 'info'
  }

  return status === undefined || status === null ? 'info' : map[status] || 'info'
}

export const getAfterSalesPriorityTagType = (priority?: number | null): TagProps['type'] => {
  if (priority === 4) return 'danger'
  if (priority === 3) return 'warning'
  if (priority === 1) return 'info'
  return 'primary'
}

export const canAssignAfterSalesCase = (
  row?: AfterSalesCasePageVO | AfterSalesCaseDetailVO | null
) => {
  const assignableStatuses: number[] = [
    AFTER_SALES_CASE_STATUS.SUBMITTED,
    AFTER_SALES_CASE_STATUS.WAIT_EVIDENCE,
    AFTER_SALES_CASE_STATUS.PROCESSING,
    AFTER_SALES_CASE_STATUS.WAIT_USER_CONFIRM
  ]

  return !!row && assignableStatuses.includes(row.caseStatus as number)
}

export const canAddAfterSalesNote = (
  row?: AfterSalesCasePageVO | AfterSalesCaseDetailVO | null
) => {
  const finishedStatuses: number[] = [
    AFTER_SALES_CASE_STATUS.RESOLVED,
    AFTER_SALES_CASE_STATUS.CLOSED,
    AFTER_SALES_CASE_STATUS.REJECTED,
    AFTER_SALES_CASE_STATUS.CANCELLED
  ]

  return !!row && !finishedStatuses.includes(row.caseStatus as number)
}

export const canCloseAfterSalesCase = (
  row?: AfterSalesCasePageVO | AfterSalesCaseDetailVO | null
) => {
  const closeableStatuses: number[] = [
    AFTER_SALES_CASE_STATUS.SUBMITTED,
    AFTER_SALES_CASE_STATUS.WAIT_EVIDENCE,
    AFTER_SALES_CASE_STATUS.PROCESSING,
    AFTER_SALES_CASE_STATUS.WAIT_USER_CONFIRM,
    AFTER_SALES_CASE_STATUS.RESOLVED
  ]

  return !!row && closeableStatuses.includes(row.caseStatus as number)
}
