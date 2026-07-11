/**
 * 后台公告管理常量。
 */

export const NOTICE_TYPE_OPTIONS = [
  { label: '普通公告', value: 1 },
  { label: '系统通知', value: 2 },
  { label: '规则说明', value: 3 },
  { label: '活动公告', value: 4 }
]

export const NOTICE_STATUS_OPTIONS = [
  { label: '草稿', value: 0 },
  { label: '已发布', value: 1 },
  { label: '已下线', value: 2 }
]

export const NOTICE_TOP_FLAG_OPTIONS = [
  { label: '不置顶', value: 0 },
  { label: '置顶', value: 1 }
]

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const getNoticeTypeTagType = (type?: number | null) => {
  if (type === 1) return 'info'
  if (type === 2) return 'warning'
  if (type === 3) return 'success'
  if (type === 4) return 'danger'
  return 'info'
}

export const getNoticeStatusTagType = (status?: number | null) => {
  if (status === 0) return 'info'
  if (status === 1) return 'success'
  if (status === 2) return 'warning'
  return 'info'
}

export const getTopFlagTagType = (topFlag?: number | null) => {
  if (topFlag === 1) return 'danger'
  return 'info'
}

/**
 * 公告内容表格预览。
 */
export const getNoticeContentPreview = (content?: string, maxLength = 80) => {
  if (!content) {
    return '-'
  }

  const text = content.replace(/\s+/g, ' ').trim()

  if (text.length <= maxLength) {
    return text
  }

  return `${text.slice(0, maxLength)}...`
}
