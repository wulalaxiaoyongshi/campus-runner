export const PRICING_RULE_TYPE_OPTIONS = [
  { label: '基础价', value: 1 },
  { label: '距离加价', value: 2 },
  { label: '时间加价', value: 3 },
  { label: '重量加价', value: 4 },
  { label: '分类加价', value: 5 },
  { label: '优惠', value: 6 }
]

export const PRICING_CALCULATION_TYPE_OPTIONS = [
  { label: '固定金额', value: 1 },
  { label: '每公里', value: 2 },
  { label: '每公斤', value: 3 },
  { label: '百分比', value: 4 }
]

export const PRICING_ENABLED_OPTIONS = [
  { label: '禁用', value: 0 },
  { label: '启用', value: 1 }
]

export const CONDITION_JSON_EXAMPLES = [
  {
    label: '无条件',
    value: ''
  },
  {
    label: '距离超过 1 公里',
    value: '{"field":"distanceMeters","op":"GT","value":1000}'
  },
  {
    label: '夜间 22 点到次日 6 点',
    value: '{"field":"hour","op":"BETWEEN","value":[22,6]}'
  },
  {
    label: '指定分类',
    value: '{"field":"categoryId","op":"EQ","value":1}'
  },
  {
    label: '多条件 AND',
    value:
      '{"logic":"AND","conditions":[{"field":"categoryId","op":"EQ","value":1},{"field":"distanceMeters","op":"GT","value":1000}]}'
  }
]

export const getPricingEnabledTagType = (enabled?: number | null) => {
  if (enabled === 1) return 'success'
  if (enabled === 0) return 'info'
  return ''
}

export const getPricingEnabledText = (enabled?: number | null, enabledName?: string | null) => {
  return enabledName || PRICING_ENABLED_OPTIONS.find((item) => item.value === enabled)?.label || '-'
}

export const getPricingRuleTypeText = (ruleType?: number | null, ruleTypeName?: string | null) => {
  return (
    ruleTypeName || PRICING_RULE_TYPE_OPTIONS.find((item) => item.value === ruleType)?.label || '-'
  )
}

export const getPricingCalculationTypeText = (
  calculationType?: number | null,
  calculationTypeName?: string | null
) => {
  return (
    calculationTypeName ||
    PRICING_CALCULATION_TYPE_OPTIONS.find((item) => item.value === calculationType)?.label ||
    '-'
  )
}
