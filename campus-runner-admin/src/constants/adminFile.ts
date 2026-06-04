/**
 * 后台文件管理模块常量。
 */

export const FILE_BIZ_TYPE_OPTIONS = [
  { label: '学生证照片', value: 1 },
  { label: '投诉证据', value: 2 },
  { label: '取件凭证', value: 3 },
  { label: '送达凭证', value: 4 },
  { label: '其他', value: 5 }
]

export const FILE_UPLOADER_TYPE_OPTIONS = [
  { label: '小程序用户', value: 1 },
  { label: '管理员', value: 2 }
]

export const FILE_ACCESS_LEVEL_OPTIONS = [
  { label: '私有', value: 1 },
  { label: '公开', value: 2 }
]

export const FILE_BIND_STATUS_OPTIONS = [
  { label: '未绑定业务', value: 0 },
  { label: '已绑定业务', value: 1 }
]

export const FILE_STATUS_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '正常', value: 1 }
]

export const getOptionLabel = (
  options: Array<{ label: string; value: number }>,
  value?: number | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const getFileStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  return 'info'
}

export const getAccessLevelTagType = (accessLevel?: number | null) => {
  if (accessLevel === 1) return 'warning'
  if (accessLevel === 2) return 'success'
  return 'info'
}

export const getBindStatusTagType = (bindStatus?: number | null) => {
  if (bindStatus === 1) return 'success'
  if (bindStatus === 0) return 'info'
  return 'info'
}

/**
 * 格式化文件大小。
 */
export const formatFileSize = (size?: number | null) => {
  if (size === undefined || size === null) return '-'

  if (size < 1024) {
    return `${size} B`
  }

  if (size < 1024 * 1024) {
    return `${(size / 1024).toFixed(2)} KB`
  }

  return `${(size / 1024 / 1024).toFixed(2)} MB`
}

/**
 * 判断是否图片。
 */
export const isImageMimeType = (mimeType?: string) => {
  return !!mimeType && mimeType.startsWith('image/')
}

/**
 * 判断是否 PDF。
 */
export const isPdfMimeType = (mimeType?: string) => {
  return mimeType === 'application/pdf'
}
