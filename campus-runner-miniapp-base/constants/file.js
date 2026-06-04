/**
 * 文件模块常量。
 */

const FILE_BIZ_TYPE = {
  STUDENT_CARD: 1,
  COMPLAINT_EVIDENCE: 2,
  PICKUP_PROOF: 3,
  DELIVERY_PROOF: 4,
  OTHER: 5
}

const FILE_BIZ_TYPE_OPTIONS = [
  { label: '学生证照片', value: 1 },
  { label: '投诉证据', value: 2 },
  { label: '取件凭证', value: 3 },
  { label: '送达凭证', value: 4 },
  { label: '其他', value: 5 }
]

const ALLOWED_IMAGE_EXTENSIONS = ['jpg', 'jpeg', 'png', 'webp']

const ALLOWED_DOCUMENT_EXTENSIONS = ['pdf']

const ALLOWED_EXTENSIONS = ALLOWED_IMAGE_EXTENSIONS.concat(ALLOWED_DOCUMENT_EXTENSIONS)

const MAX_FILE_SIZE = 10 * 1024 * 1024

function getFileExt(fileNameOrPath) {
  if (!fileNameOrPath) return ''

  const queryIndex = fileNameOrPath.indexOf('?')
  const pureName = queryIndex >= 0 ? fileNameOrPath.substring(0, queryIndex) : fileNameOrPath

  const dotIndex = pureName.lastIndexOf('.')
  if (dotIndex < 0 || dotIndex === pureName.length - 1) {
    return ''
  }

  return pureName.substring(dotIndex + 1).toLowerCase()
}

function getFileName(fileNameOrPath) {
  if (!fileNameOrPath) return '未知文件'

  const normalized = fileNameOrPath.replace(/\\/g, '/')
  const slashIndex = normalized.lastIndexOf('/')

  if (slashIndex >= 0) {
    return normalized.substring(slashIndex + 1)
  }

  return normalized
}

function isAllowedExt(ext) {
  return ALLOWED_EXTENSIONS.indexOf(String(ext || '').toLowerCase()) >= 0
}

function isImageExt(ext) {
  return ALLOWED_IMAGE_EXTENSIONS.indexOf(String(ext || '').toLowerCase()) >= 0
}

function isPdfExt(ext) {
  return String(ext || '').toLowerCase() === 'pdf'
}

function formatFileSize(size) {
  if (size === undefined || size === null) return '-'

  if (size < 1024) {
    return size + ' B'
  }

  if (size < 1024 * 1024) {
    return (size / 1024).toFixed(2) + ' KB'
  }

  return (size / 1024 / 1024).toFixed(2) + ' MB'
}

module.exports = {
  FILE_BIZ_TYPE,
  FILE_BIZ_TYPE_OPTIONS,
  ALLOWED_IMAGE_EXTENSIONS,
  ALLOWED_DOCUMENT_EXTENSIONS,
  ALLOWED_EXTENSIONS,
  MAX_FILE_SIZE,
  getFileExt,
  getFileName,
  isAllowedExt,
  isImageExt,
  isPdfExt,
  formatFileSize
}