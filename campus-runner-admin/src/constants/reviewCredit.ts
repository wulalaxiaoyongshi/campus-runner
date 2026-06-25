import type { TagProps } from 'element-plus'

export const SUBJECT_ROLE = {
  ANY: 0,
  USER: 1,
  RUNNER: 2
} as const

export const CREDIT_RULE_STATUS = {
  DISABLED: 0,
  ENABLED: 1
} as const

export const CREDIT_CHANGE_TYPE = {
  REVIEW_POSITIVE: 1,
  REVIEW_NEGATIVE: 2,
  APPEAL_CORRECTION: 3,
  ADMIN_ADJUST: 4,
  REVIEW_NEUTRAL: 5
} as const

export const REVIEW_VISIBILITY = {
  VISIBLE: 1,
  ADMIN_HIDDEN: 2,
  USER_DELETED: 3
} as const

export const REVIEW_STATUS = {
  NORMAL: 1,
  APPEAL_PROCESSING: 2,
  APPEAL_HANDLED: 3
} as const

export const APPEAL_STATUS = {
  PENDING: 0,
  PROCESSING: 1,
  APPROVED: 2,
  REJECTED: 3,
  CANCELLED: 4
} as const

export const APPEAL_DECISION = {
  KEEP_REVIEW: 1,
  HIDE_REVIEW: 2,
  CREDIT_CORRECTION: 3,
  HIDE_AND_CREDIT_CORRECTION: 4
} as const

export const APPEAL_REASON_TYPE = {
  CONTENT_FALSE: 1,
  MALICIOUS_NEGATIVE: 2,
  INSUFFICIENT_EVIDENCE: 3,
  OTHER: 4
} as const

export const SUBJECT_ROLE_OPTIONS = [
  { label: '不限', value: SUBJECT_ROLE.ANY },
  { label: '用户', value: SUBJECT_ROLE.USER },
  { label: '跑腿员', value: SUBJECT_ROLE.RUNNER }
]

export const SUBJECT_ROLE_STRICT_OPTIONS = [
  { label: '用户', value: SUBJECT_ROLE.USER },
  { label: '跑腿员', value: SUBJECT_ROLE.RUNNER }
]

export const CREDIT_RULE_STATUS_OPTIONS = [
  { label: '禁用', value: CREDIT_RULE_STATUS.DISABLED },
  { label: '启用', value: CREDIT_RULE_STATUS.ENABLED }
]

export const CREDIT_CHANGE_TYPE_OPTIONS = [
  { label: '评价加分', value: CREDIT_CHANGE_TYPE.REVIEW_POSITIVE },
  { label: '评价扣分', value: CREDIT_CHANGE_TYPE.REVIEW_NEGATIVE },
  { label: '申诉修正', value: CREDIT_CHANGE_TYPE.APPEAL_CORRECTION },
  { label: '管理员调整', value: CREDIT_CHANGE_TYPE.ADMIN_ADJUST },
  { label: '评价不变更', value: CREDIT_CHANGE_TYPE.REVIEW_NEUTRAL }
]

export const REVIEW_VISIBILITY_OPTIONS = [
  { label: '可见', value: REVIEW_VISIBILITY.VISIBLE },
  { label: '管理员隐藏', value: REVIEW_VISIBILITY.ADMIN_HIDDEN },
  { label: '用户删除', value: REVIEW_VISIBILITY.USER_DELETED }
]

export const REVIEW_MODERATE_VISIBILITY_OPTIONS = [
  { label: '可见', value: REVIEW_VISIBILITY.VISIBLE },
  { label: '管理员隐藏', value: REVIEW_VISIBILITY.ADMIN_HIDDEN }
]

export const REVIEW_STATUS_OPTIONS = [
  { label: '正常', value: REVIEW_STATUS.NORMAL },
  { label: '申诉处理中', value: REVIEW_STATUS.APPEAL_PROCESSING },
  { label: '申诉已处理', value: REVIEW_STATUS.APPEAL_HANDLED }
]

export const ANONYMOUS_FLAG_OPTIONS = [
  { label: '否', value: 0 },
  { label: '是', value: 1 }
]

export const RATING_OPTIONS = [1, 2, 3, 4, 5].map((value) => ({
  label: `${value} 星`,
  value
}))

export const APPEAL_STATUS_OPTIONS = [
  { label: '待处理', value: APPEAL_STATUS.PENDING },
  { label: '处理中', value: APPEAL_STATUS.PROCESSING },
  { label: '通过', value: APPEAL_STATUS.APPROVED },
  { label: '驳回', value: APPEAL_STATUS.REJECTED },
  { label: '取消', value: APPEAL_STATUS.CANCELLED }
]

export const APPEAL_HANDLE_STATUS_OPTIONS = [
  { label: '通过', value: APPEAL_STATUS.APPROVED },
  { label: '驳回', value: APPEAL_STATUS.REJECTED }
]

export const APPEAL_DECISION_OPTIONS = [
  { label: '维持评价', value: APPEAL_DECISION.KEEP_REVIEW },
  { label: '隐藏评价', value: APPEAL_DECISION.HIDE_REVIEW },
  { label: '修正信用', value: APPEAL_DECISION.CREDIT_CORRECTION },
  { label: '隐藏并修正信用', value: APPEAL_DECISION.HIDE_AND_CREDIT_CORRECTION }
]

export const APPEAL_REASON_TYPE_OPTIONS = [
  { label: '内容不实', value: APPEAL_REASON_TYPE.CONTENT_FALSE },
  { label: '恶意差评', value: APPEAL_REASON_TYPE.MALICIOUS_NEGATIVE },
  { label: '证据不足', value: APPEAL_REASON_TYPE.INSUFFICIENT_EVIDENCE },
  { label: '其他', value: APPEAL_REASON_TYPE.OTHER }
]

type OptionItem = {
  label: string
  value: number | string | boolean
}

export const getOptionLabel = (options: OptionItem[], value?: number | string | boolean | null) => {
  if (value === undefined || value === null || value === '') {
    return '-'
  }

  return options.find((item) => item.value === value)?.label || String(value)
}

export const formatNullableText = (value?: string | number | null) => {
  if (value === undefined || value === null || value === '') {
    return '-'
  }

  return String(value)
}

export const formatTags = (tags?: string[]) => {
  return tags?.length ? tags.join('、') : '-'
}

export const getSignedScoreText = (value?: number | null) => {
  if (value === undefined || value === null) {
    return '-'
  }

  return value > 0 ? `+${value}` : String(value)
}

export const getScoreTagType = (value?: number | null): TagProps['type'] => {
  if (!value) {
    return 'info'
  }

  return value > 0 ? 'success' : 'danger'
}

export const getRuleStatusText = (status?: number | null, statusText?: string | null) => {
  return statusText || getOptionLabel(CREDIT_RULE_STATUS_OPTIONS, status)
}

export const getChangeTypeText = (type?: number | null, typeText?: string | null) => {
  return typeText || getOptionLabel(CREDIT_CHANGE_TYPE_OPTIONS, type)
}

export const getVisibilityText = (visibility?: number | null, visibilityText?: string | null) => {
  return visibilityText || getOptionLabel(REVIEW_VISIBILITY_OPTIONS, visibility)
}

export const getReviewStatusText = (status?: number | null, statusText?: string | null) => {
  return statusText || getOptionLabel(REVIEW_STATUS_OPTIONS, status)
}

export const getAppealStatusText = (status?: number | null, statusText?: string | null) => {
  return statusText || getOptionLabel(APPEAL_STATUS_OPTIONS, status)
}

export const getAppealDecisionText = (decision?: number | null, decisionText?: string | null) => {
  return decisionText || getOptionLabel(APPEAL_DECISION_OPTIONS, decision)
}

export const getRuleStatusTagType = (status?: number | null): TagProps['type'] => {
  return status === CREDIT_RULE_STATUS.ENABLED ? 'success' : 'info'
}

export const getChangeTypeTagType = (type?: number | null): TagProps['type'] => {
  const map: Record<number, TagProps['type']> = {
    [CREDIT_CHANGE_TYPE.REVIEW_POSITIVE]: 'success',
    [CREDIT_CHANGE_TYPE.REVIEW_NEGATIVE]: 'danger',
    [CREDIT_CHANGE_TYPE.APPEAL_CORRECTION]: 'warning',
    [CREDIT_CHANGE_TYPE.ADMIN_ADJUST]: 'primary',
    [CREDIT_CHANGE_TYPE.REVIEW_NEUTRAL]: 'info'
  }

  return type === undefined || type === null ? 'info' : map[type] || 'info'
}

export const getVisibilityTagType = (visibility?: number | null): TagProps['type'] => {
  const map: Record<number, TagProps['type']> = {
    [REVIEW_VISIBILITY.VISIBLE]: 'success',
    [REVIEW_VISIBILITY.ADMIN_HIDDEN]: 'warning',
    [REVIEW_VISIBILITY.USER_DELETED]: 'info'
  }

  return visibility === undefined || visibility === null ? 'info' : map[visibility] || 'info'
}

export const getReviewStatusTagType = (status?: number | null): TagProps['type'] => {
  const map: Record<number, TagProps['type']> = {
    [REVIEW_STATUS.NORMAL]: 'success',
    [REVIEW_STATUS.APPEAL_PROCESSING]: 'warning',
    [REVIEW_STATUS.APPEAL_HANDLED]: 'info'
  }

  return status === undefined || status === null ? 'info' : map[status] || 'info'
}

export const getAppealStatusTagType = (status?: number | null): TagProps['type'] => {
  const map: Record<number, TagProps['type']> = {
    [APPEAL_STATUS.PENDING]: 'warning',
    [APPEAL_STATUS.PROCESSING]: 'primary',
    [APPEAL_STATUS.APPROVED]: 'success',
    [APPEAL_STATUS.REJECTED]: 'danger',
    [APPEAL_STATUS.CANCELLED]: 'info'
  }

  return status === undefined || status === null ? 'info' : map[status] || 'info'
}

export const canModerateReview = (visibility?: number | null) => {
  return visibility === REVIEW_VISIBILITY.VISIBLE || visibility === REVIEW_VISIBILITY.ADMIN_HIDDEN
}

export const canHandleAppeal = (status?: number | null) => {
  return status === APPEAL_STATUS.PENDING || status === APPEAL_STATUS.PROCESSING
}
