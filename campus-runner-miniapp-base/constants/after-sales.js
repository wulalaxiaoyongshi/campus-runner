const { formatDateTime, formatMoney } = require('../utils/format')

const CASE_STATUS = {
  SUBMITTED: 0,
  WAIT_EVIDENCE: 1,
  PROCESSING: 2,
  WAIT_USER_CONFIRM: 3,
  RESOLVED: 4,
  CLOSED: 5,
  REJECTED: 6,
  CANCELLED: 7
}

const COMPLAINT_STATUS = {
  PENDING: 0,
  PROCESSING: 1,
  REFUNDED: 2,
  SETTLED: 3,
  REJECTED: 4,
  CLOSED: 5
}

const CASE_STATUS_TABS = [
  { label: '全部', value: '' },
  { label: '处理中', value: CASE_STATUS.PROCESSING },
  { label: '已解决', value: CASE_STATUS.RESOLVED },
  { label: '已关闭', value: CASE_STATUS.CLOSED },
  { label: '已驳回', value: CASE_STATUS.REJECTED },
  { label: '已取消', value: CASE_STATUS.CANCELLED }
]

const CANCEL_STATUS_TABS = [
  { label: '全部', value: '' },
  { label: '待处理', value: 0 },
  { label: '已同意', value: 1 },
  { label: '已拒绝', value: 2 },
  { label: '已撤销', value: 3 }
]

const REFUND_STATUS_TABS = [
  { label: '全部', value: '' },
  { label: '处理中', value: 0 },
  { label: '退款成功', value: 1 },
  { label: '退款失败', value: 2 }
]

function statusClass(status) {
  return caseStatusClass(status)
}

function caseStatusClass(status) {
  if (status === CASE_STATUS.RESOLVED || status === 1) return 'status-success'
  if (status === CASE_STATUS.REJECTED || status === 2) return 'status-danger'
  if (status === CASE_STATUS.CLOSED || status === CASE_STATUS.CANCELLED || status === 3) {
    return 'status-muted'
  }
  return 'status-warning'
}

function complaintStatusClass(status) {
  if (status === COMPLAINT_STATUS.REFUNDED || status === COMPLAINT_STATUS.SETTLED) return 'status-success'
  if (status === COMPLAINT_STATUS.REJECTED) return 'status-danger'
  if (status === COMPLAINT_STATUS.CLOSED) return 'status-muted'
  return 'status-warning'
}

function cancelStatusClass(status) {
  if (status === 1) return 'status-success'
  if (status === 2) return 'status-danger'
  if (status === 3) return 'status-muted'
  return 'status-warning'
}

function refundStatusClass(status) {
  if (status === 1) return 'status-success'
  if (status === 2) return 'status-danger'
  return 'status-warning'
}

function priorityClass(priority) {
  if (priority === 4) return 'status-danger'
  if (priority === 3) return 'status-warning'
  if (priority === 1) return 'status-muted'
  return 'status-primary'
}

function text(value, emptyText) {
  if (value === undefined || value === null || value === '') return emptyText || '-'
  return String(value)
}

function isVisibleTimeline(item) {
  if (!item) return false
  if (item.visibleToUser !== undefined && item.visibleToUser !== null) {
    return Number(item.visibleToUser) === 1
  }
  if (item.userVisible !== undefined && item.userVisible !== null) {
    return item.userVisible === true
  }
  return true
}

function formatTimeline(item) {
  return {
    ...item,
    idKey: item.id || `${item.eventType || 'event'}-${item.createTime || ''}`,
    createTimeText: formatDateTime(item.createTime),
    titleText: text(item.eventTitle || item.eventType),
    contentText: text(item.eventContent),
    statusText: text(item.toStatusText),
    operatorText: text(item.operatorNameSnapshot || item.operatorTypeText || item.operatorId)
  }
}

function formatAfterSalesCase(item) {
  return {
    ...item,
    idKey: item.id || item.caseNo,
    caseStatusClass: caseStatusClass(item.caseStatus),
    priorityClass: priorityClass(item.priority),
    lastEventTimeText: formatDateTime(item.lastEventTime),
    createTimeText: formatDateTime(item.createTime),
    updateTimeText: formatDateTime(item.updateTime)
  }
}

function formatComplaint(item) {
  return {
    ...item,
    idKey: item.id || item.complaintNo,
    complaintStatusClass: complaintStatusClass(item.complaintStatus),
    afterSalesStatusClass: caseStatusClass(item.afterSalesCaseStatus),
    canAppendEvidence:
      item.complaintStatus === COMPLAINT_STATUS.PENDING ||
      item.complaintStatus === COMPLAINT_STATUS.PROCESSING,
    canCancel:
      item.complaintStatus === COMPLAINT_STATUS.PENDING ||
      item.complaintStatus === COMPLAINT_STATUS.PROCESSING,
    createTimeText: formatDateTime(item.createTime),
    updateTimeText: formatDateTime(item.updateTime),
    handleTimeText: formatDateTime(item.handleTime),
    timelines: (Array.isArray(item.timelines) ? item.timelines : [])
      .filter(isVisibleTimeline)
      .map(formatTimeline),
    evidences: (Array.isArray(item.evidences) ? item.evidences : []).map((evidence) => ({
      ...evidence,
      idKey: evidence.id || evidence.fileId || evidence.fileUrl,
      fileNameText: text(evidence.fileName || (evidence.fileId ? `文件ID：${evidence.fileId}` : '证据文件'))
    }))
  }
}

function formatCancelRequest(item) {
  return {
    ...item,
    idKey: item.id || item.cancelNo || item.requestNo,
    requestStatusClass: cancelStatusClass(item.requestStatus),
    afterSalesStatusClass: caseStatusClass(item.afterSalesCaseStatus),
    createTimeText: formatDateTime(item.createTime),
    updateTimeText: formatDateTime(item.updateTime),
    handleTimeText: formatDateTime(item.handleTime),
    timelines: (Array.isArray(item.timelines) ? item.timelines : [])
      .filter(isVisibleTimeline)
      .map(formatTimeline)
  }
}

function formatRefund(item) {
  return {
    ...item,
    idKey: item.id || item.refundNo,
    refundAmountText: formatMoney(item.refundAmount, '-'),
    refundStatusClass: refundStatusClass(item.refundStatus),
    afterSalesStatusClass: caseStatusClass(item.afterSalesCaseStatus),
    createTimeText: formatDateTime(item.createTime),
    applyTimeText: formatDateTime(item.applyTime),
    successTimeText: formatDateTime(item.successTime),
    timelines: (Array.isArray(item.timelines) ? item.timelines : [])
      .filter(isVisibleTimeline)
      .map(formatTimeline)
  }
}

module.exports = {
  CASE_STATUS,
  COMPLAINT_STATUS,
  CASE_STATUS_TABS,
  CANCEL_STATUS_TABS,
  REFUND_STATUS_TABS,
  statusClass,
  caseStatusClass,
  complaintStatusClass,
  cancelStatusClass,
  refundStatusClass,
  priorityClass,
  text,
  isVisibleTimeline,
  formatTimeline,
  formatAfterSalesCase,
  formatComplaint,
  formatCancelRequest,
  formatRefund
}
