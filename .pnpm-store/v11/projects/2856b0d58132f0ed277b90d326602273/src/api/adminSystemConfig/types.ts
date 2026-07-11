/**
 * 后台系统配置模块类型定义。
 */

export type SystemConfigQueryParams = {
  schoolId?: number
  campusId?: number
  configKey?: string
  configGroup?: string
  configStatus?: number
  editableFlag?: number
}

export type SystemConfigVO = {
  configId: number
  schoolId: number
  campusId: number
  configKey: string
  configValue: string
  configType: number
  configGroup: string
  configName: string
  description?: string
  configStatus: number
  editableFlag: number
  createTime?: string
  updateTime?: string
}

export type SystemConfigDetailVO = {
  configId: number
  schoolId: number
  campusId: number
  configKey: string
  configValue: string
  configType: number
  configGroup: string
  configName: string
  description?: string
  configStatus: number
  editableFlag: number
  createTime?: string
  updateTime?: string
}

export type SystemConfigUpdateRequest = {
  configValue: string
  changeReason?: string
}

export type SystemConfigHistoryVO = {
  historyId: number
  schoolId: number
  campusId: number
  configId: number
  configKey: string
  oldValue?: string
  newValue: string
  changeReason?: string
  operatorId: number
  operatorName?: string
  createTime?: string
}
