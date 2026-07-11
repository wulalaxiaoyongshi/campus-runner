const OCR_TYPE_OPTIONS = [
  { label: '学生证识别', value: 'STUDENT_CARD' },
  { label: '取件码识别', value: 'PICKUP_CODE' },
  { label: '快递面单识别', value: 'EXPRESS_WAYBILL' },
  { label: '送达凭证识别', value: 'DELIVERY_PROOF' },
  { label: '通用文字识别', value: 'GENERAL_TEXT' }
]

const OCR_BUSINESS_TYPE_OPTIONS = [
  { label: '跑腿员申请', value: 'RUNNER_APPLICATION' },
  { label: '订单取件', value: 'ORDER_PICKUP' },
  { label: '订单送达', value: 'ORDER_DELIVERY' },
  { label: '投诉证据', value: 'COMPLAINT' },
  { label: '其他', value: 'OTHER' }
]

const OCR_STATUS_TEXT = {
  PENDING: '待处理',
  PROCESSING: '处理中',
  SUCCESS: '识别成功',
  FAILED: '识别失败',
  MANUAL_REVIEW: '待人工复核',
  REJECTED: '已驳回'
}

function findOptionLabel(options, value) {
  const option = options.find((item) => item.value === value)
  return option ? option.label : '-'
}

function getOcrTypeText(value, fallback) {
  return fallback || findOptionLabel(OCR_TYPE_OPTIONS, value)
}

function getOcrBusinessTypeText(value, fallback) {
  return fallback || findOptionLabel(OCR_BUSINESS_TYPE_OPTIONS, value)
}

function getOcrStatusText(value, fallback) {
  return fallback || OCR_STATUS_TEXT[value] || '-'
}

function getOcrStatusClass(value) {
  if (value === 'SUCCESS') return 'status-success'
  if (value === 'FAILED' || value === 'REJECTED') return 'status-danger'
  if (value === 'PROCESSING' || value === 'MANUAL_REVIEW') return 'status-warning'
  return 'status-info'
}

function isOcrRunning(value) {
  return value === 'PENDING' || value === 'PROCESSING'
}

function getOcrUploadBizType(ocrType, businessType) {
  if (ocrType === 'STUDENT_CARD') return 1
  if (businessType === 'COMPLAINT') return 2
  if (ocrType === 'PICKUP_CODE') return 3
  if (ocrType === 'DELIVERY_PROOF') return 4
  return 5
}

module.exports = {
  OCR_TYPE_OPTIONS,
  OCR_BUSINESS_TYPE_OPTIONS,
  OCR_STATUS_TEXT,
  getOcrTypeText,
  getOcrBusinessTypeText,
  getOcrStatusText,
  getOcrStatusClass,
  isOcrRunning,
  getOcrUploadBizType
}
