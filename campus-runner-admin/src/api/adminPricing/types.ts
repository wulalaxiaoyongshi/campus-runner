export type PageResult<T> = {
  records: T[]
  total: number
  pageNo: number
  pageSize: number
}

export type PricingRulePageQueryParams = {
  pageNo: number
  pageSize: number
  ruleCode?: string
  ruleName?: string
  ruleType?: number
  enabled?: number
}

export type PricingRuleVO = {
  id: number
  schoolId?: number
  campusId?: number
  ruleCode?: string
  ruleName?: string
  ruleType?: number
  ruleTypeName?: string
  priority?: number
  conditionJson?: string
  calculationType?: number
  calculationTypeName?: string
  calculationValue?: number | string
  minAmount?: number | string
  maxAmount?: number | string
  enabled?: number
  enabledName?: string
  effectiveStartTime?: string
  effectiveEndTime?: string
  description?: string
  version?: number
  createTime?: string
  updateTime?: string
}

export type PricingRuleSaveRequest = {
  requestId?: string
  ruleCode: string
  ruleName: string
  ruleType: number
  priority: number
  conditionJson?: string
  calculationType: number
  calculationValue: number | string
  minAmount?: number | string
  maxAmount?: number | string
  enabled: number
  effectiveStartTime?: string
  effectiveEndTime?: string
  description?: string
  version?: number
}

export type PricingRuleStatusRequest = {
  requestId?: string
  enabled: number
  version: number
}

export type PriceSimulationRequest = {
  requestId?: string
  categoryId: number
  pickupLocationId?: number
  deliveryLocationId: number
  weightKg?: number | string
  expectDeliveryTime?: string
}

export type PriceQuoteComponentVO = {
  id?: number
  componentType?: number
  componentTypeName?: string
  ruleId?: number
  ruleCode?: string
  amount?: number | string
  description?: string
  sortNo?: number
}

export type PriceSimulationVO = {
  categoryId?: number
  pickupLocationId?: number
  deliveryLocationId?: number
  distanceMeters?: number
  weightKg?: number | string
  baseAmount?: number | string
  totalAmount?: number | string
  currency?: string
  ruleVersion?: string
  components?: PriceQuoteComponentVO[]
}
