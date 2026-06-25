const { formatDateTime } = require('../utils/format')

const SUBJECT_ROLE_OPTIONS = [
  { label: '全部', value: '' },
  { label: '用户', value: 1 },
  { label: '跑腿员', value: 2 }
]

const CREDIT_CHANGE_TYPE_OPTIONS = [
  { label: '全部', value: '' },
  { label: '评价加分', value: 1 },
  { label: '评价扣分', value: 2 },
  { label: '申诉修正', value: 3 },
  { label: '管理员调整', value: 4 },
  { label: '评价不变更', value: 5 }
]

const REVIEW_TABS = [
  { label: '我发出的', value: 'given' },
  { label: '我收到的', value: 'received' }
]

const REVIEW_TAG_OPTIONS = [
  '准时',
  '沟通顺畅',
  '服务认真',
  '物品完好',
  '态度友好',
  '响应快',
  '描述清楚',
  '体验一般',
  '沟通困难',
  '服务待改进'
]

const APPEAL_REASON_TYPE_OPTIONS = [
  { label: '内容不实', value: 1 },
  { label: '恶意差评', value: 2 },
  { label: '证据不足', value: 3 },
  { label: '其他', value: 4 }
]

function getOptionText(options, value, emptyText) {
  const matched = options.find((item) => String(item.value) === String(value))
  return matched ? matched.label : (emptyText || '-')
}

function formatScore(value) {
  if (value === undefined || value === null || value === '') return '-'
  const numberValue = Number(value)
  return Number.isFinite(numberValue) ? String(numberValue) : '-'
}

function formatSignedScore(value) {
  if (value === undefined || value === null || value === '') return '0'
  const numberValue = Number(value)
  if (!Number.isFinite(numberValue)) return '0'
  if (numberValue > 0) return `+${numberValue}`
  return String(numberValue)
}

function getScoreClass(value) {
  const numberValue = Number(value)
  if (numberValue > 0) return 'score-plus'
  if (numberValue < 0) return 'score-minus'
  return 'score-neutral'
}

function getRatingStars(rating) {
  const score = Number(rating) || 0
  return [1, 2, 3, 4, 5].map((item) => ({
    value: item,
    active: item <= score
  }))
}

function formatCreditRecord(item) {
  return {
    ...item,
    idKey: item.id || item.recordNo,
    changeScoreText: formatSignedScore(item.changeScore),
    scoreClass: getScoreClass(item.changeScore),
    beforeScoreText: formatScore(item.beforeScore),
    afterScoreText: formatScore(item.afterScore),
    subjectRoleTextDisplay: item.subjectRoleText || getOptionText(SUBJECT_ROLE_OPTIONS, item.subjectRole),
    changeTypeTextDisplay: item.changeTypeText || getOptionText(CREDIT_CHANGE_TYPE_OPTIONS, item.changeType),
    createTimeText: formatDateTime(item.createTime)
  }
}

function formatReviewItem(item) {
  const tags = Array.isArray(item.tags) ? item.tags : []
  const canAppeal =
    Number(item.visibility) === 1 &&
    (Number(item.reviewStatus) === 1 || Number(item.reviewStatus) === 2)

  return {
    ...item,
    idKey: item.id || item.reviewNo,
    tags,
    stars: getRatingStars(item.rating),
    anonymousText: Number(item.anonymousFlag) === 1 || item.anonymous === true ? '匿名' : '实名',
    creditImpactText: formatSignedScore(item.creditImpact),
    creditImpactClass: getScoreClass(item.creditImpact),
    createTimeText: formatDateTime(item.createTime),
    canAppeal
  }
}

module.exports = {
  SUBJECT_ROLE_OPTIONS,
  CREDIT_CHANGE_TYPE_OPTIONS,
  REVIEW_TABS,
  REVIEW_TAG_OPTIONS,
  APPEAL_REASON_TYPE_OPTIONS,
  getOptionText,
  formatScore,
  formatSignedScore,
  getScoreClass,
  getRatingStars,
  formatCreditRecord,
  formatReviewItem
}
