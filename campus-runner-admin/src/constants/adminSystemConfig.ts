/**
 * 后台系统配置模块常量。
 */

export const SYSTEM_CONFIG_TYPE_OPTIONS = [
  { label: '字符串', value: 1 },
  { label: '数字', value: 2 },
  { label: '布尔', value: 3 },
  { label: 'JSON', value: 4 }
]

export const SYSTEM_CONFIG_STATUS_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '启用', value: 1 }
]

export const SYSTEM_CONFIG_EDITABLE_OPTIONS = [
  { label: '不可编辑', value: 0 },
  { label: '可编辑', value: 1 }
]

export const SYSTEM_CONFIG_GROUP_OPTIONS = [
  { label: '校园配置', value: 'campus' },
  { label: '订单配置', value: 'order' },
  { label: '财务配置', value: 'finance' },
  { label: '默认分组', value: 'default' }
]

export const getOptionLabel = (
  options: Array<{ label: string; value: number | string }>,
  value?: number | string | null
) => {
  const item = options.find((option) => option.value === value)
  return item ? item.label : '-'
}

export const getConfigTypeTagType = (type?: number | null) => {
  if (type === 1) return 'info'
  if (type === 2) return 'success'
  if (type === 3) return 'warning'
  if (type === 4) return 'danger'
  return 'info'
}

export const getConfigStatusTagType = (status?: number | null) => {
  if (status === 1) return 'success'
  if (status === 0) return 'danger'
  return 'info'
}

export const getEditableTagType = (editableFlag?: number | null) => {
  if (editableFlag === 1) return 'success'
  if (editableFlag === 0) return 'info'
  return 'info'
}

/**
 * 前端配置值基础校验。
 *
 * 后端仍然会做最终校验。
 */
export const validateConfigValueByType = (configType: number, value: string): string => {
  if (!value || !value.trim()) {
    return '配置值不能为空'
  }

  const text = value.trim()

  if (configType === 2) {
    if (!/^-?\d+(\.\d+)?$/.test(text)) {
      return '配置值必须是数字'
    }
  }

  if (configType === 3) {
    const lower = text.toLowerCase()
    if (!['true', 'false', '1', '0'].includes(lower)) {
      return '配置值必须是 true、false、1 或 0'
    }
  }

  if (configType === 4) {
    try {
      JSON.parse(text)
    } catch (error) {
      return '配置值必须是合法 JSON'
    }
  }

  return ''
}
