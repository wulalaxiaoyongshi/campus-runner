export const OCR_TYPE_OPTIONS = [
  { label: '学生证识别', value: 'STUDENT_CARD' },
  { label: '取件码识别', value: 'PICKUP_CODE' },
  { label: '快递面单识别', value: 'EXPRESS_WAYBILL' },
  { label: '送达凭证识别', value: 'DELIVERY_PROOF' },
  { label: '通用文字识别', value: 'GENERAL_TEXT' }
]

export const OCR_BUSINESS_TYPE_OPTIONS = [
  { label: '跑腿员申请', value: 'RUNNER_APPLICATION' },
  { label: '订单取件', value: 'ORDER_PICKUP' },
  { label: '订单送达', value: 'ORDER_DELIVERY' },
  { label: '投诉证据', value: 'COMPLAINT' },
  { label: '其他', value: 'OTHER' }
]

export const OCR_JOB_STATUS_OPTIONS = [
  { label: '待处理', value: 'PENDING' },
  { label: '处理中', value: 'PROCESSING' },
  { label: '识别成功', value: 'SUCCESS' },
  { label: '识别失败', value: 'FAILED' },
  { label: '待人工复核', value: 'MANUAL_REVIEW' },
  { label: '已驳回', value: 'REJECTED' }
]

export const OCR_REVIEW_DECISION_OPTIONS = [
  { label: '通过', value: 'APPROVE' },
  { label: '驳回', value: 'REJECT' }
]

export const getOptionLabel = (
  options: Array<{ label: string; value: string | number }>,
  value?: string | number | null
) => {
  return options.find((item) => item.value === value)?.label || '-'
}

export const getOcrStatusTagType = (status?: string | null) => {
  if (status === 'PENDING') return 'info'
  if (status === 'PROCESSING') return 'warning'
  if (status === 'SUCCESS') return 'success'
  if (status === 'FAILED') return 'danger'
  if (status === 'MANUAL_REVIEW') return 'warning'
  if (status === 'REJECTED') return 'danger'
  return ''
}

export const getOcrStatusText = (status?: string | null, statusText?: string | null) => {
  return statusText || getOptionLabel(OCR_JOB_STATUS_OPTIONS, status || '') || '-'
}

export const getOcrTypeText = (ocrType?: string | null, ocrTypeText?: string | null) => {
  return ocrTypeText || getOptionLabel(OCR_TYPE_OPTIONS, ocrType || '') || '-'
}

export const getOcrBusinessTypeText = (
  businessType?: string | null,
  businessTypeText?: string | null
) => {
  return businessTypeText || getOptionLabel(OCR_BUSINESS_TYPE_OPTIONS, businessType || '') || '-'
}

export const canManualReviewOcr = (status?: string | null) => {
  return status === 'MANUAL_REVIEW'
}

export const canReprocessOcr = (status?: string | null) => {
  return status === 'FAILED' || status === 'MANUAL_REVIEW' || status === 'REJECTED'
}
