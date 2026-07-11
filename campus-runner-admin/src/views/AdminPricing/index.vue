<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  createPricingRule,
  deletePricingRule,
  getPricingRuleDetail,
  pagePricingRules,
  simulateOrderPricing,
  updatePricingRule,
  updatePricingRuleStatus
} from '@/api/adminPricing'
import type {
  PriceSimulationVO,
  PricingRulePageQueryParams,
  PricingRuleSaveRequest,
  PricingRuleVO
} from '@/api/adminPricing/types'
import {
  CONDITION_JSON_EXAMPLES,
  PRICING_CALCULATION_TYPE_OPTIONS,
  PRICING_ENABLED_OPTIONS,
  PRICING_RULE_TYPE_OPTIONS,
  getPricingCalculationTypeText,
  getPricingEnabledTagType,
  getPricingEnabledText,
  getPricingRuleTypeText
} from '@/constants/adminPricing'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const loading = ref(false)
const total = ref(0)
const ruleList = ref<PricingRuleVO[]>([])

const detailVisible = ref(false)
const detailLoading = ref(false)
const currentDetail = ref<PricingRuleVO | null>(null)

const ruleDialogVisible = ref(false)
const ruleSubmitting = ref(false)
const ruleDialogMode = ref<'create' | 'edit'>('create')
const currentRule = ref<PricingRuleVO | null>(null)
const ruleFormRef = ref<FormInstance>()

const simulationDialogVisible = ref(false)
const simulationSubmitting = ref(false)
const simulationFormRef = ref<FormInstance>()
const simulationResult = ref<PriceSimulationVO | null>(null)

const queryParams = reactive<PricingRulePageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  ruleCode: '',
  ruleName: '',
  ruleType: undefined,
  enabled: undefined
})

const ruleForm = reactive({
  requestId: '',
  ruleCode: '',
  ruleName: '',
  ruleType: undefined as number | undefined,
  priority: 1,
  conditionJson: '',
  calculationType: undefined as number | undefined,
  calculationValue: 0,
  minAmount: undefined as number | undefined,
  maxAmount: undefined as number | undefined,
  enabled: 1,
  effectiveStartTime: '',
  effectiveEndTime: '',
  description: '',
  version: undefined as number | undefined
})

const simulationForm = reactive({
  requestId: '',
  categoryId: undefined as number | undefined,
  pickupLocationId: undefined as number | undefined,
  deliveryLocationId: undefined as number | undefined,
  weightKg: undefined as number | undefined,
  expectDeliveryTime: ''
})

const hasQueryPermission = computed(() => hasPermission('pricing:rule:query'))
const hasCreatePermission = computed(() => hasPermission('pricing:rule:create'))
const hasUpdatePermission = computed(() => hasPermission('pricing:rule:update'))
const hasDeletePermission = computed(() => hasPermission('pricing:rule:delete'))
const hasStatusPermission = computed(() => hasPermission('pricing:rule:status'))
const hasSimulationPermission = computed(() => hasPermission('pricing:simulation'))
const hasAnyPermission = computed(
  () => hasQueryPermission.value || hasPermission('pricing:manage') || hasSimulationPermission.value
)

const ruleDialogTitle = computed(() => {
  return ruleDialogMode.value === 'create' ? '新增定价规则' : '编辑定价规则'
})

const generateRequestId = (prefix: string) => {
  return `${prefix}-${createRequestId()}`
}

const formatNullableText = (value?: string | number | null) => {
  return value === undefined || value === null || value === '' ? '-' : value
}

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const formatAmount = (value?: string | number | null, digits = 2) => {
  if (value === undefined || value === null || value === '') {
    return '-'
  }

  const numberValue = Number(value)
  return Number.isNaN(numberValue) ? String(value) : numberValue.toFixed(digits)
}

const hasRuleVersion = (version: unknown) => {
  return version !== undefined && version !== null && version !== ''
}

const clearRuleRequestId = () => {
  if (ruleDialogVisible.value && !ruleSubmitting.value) {
    ruleForm.requestId = ''
  }
}

const clearSimulationRequestId = () => {
  if (simulationDialogVisible.value && !simulationSubmitting.value) {
    simulationForm.requestId = ''
    simulationResult.value = null
  }
}

const validateConditionJson = (
  _rule: unknown,
  value: string,
  callback: (error?: Error) => void
) => {
  if (!value || !value.trim()) {
    callback()
    return
  }

  try {
    JSON.parse(value)
    callback()
  } catch (error) {
    callback(new Error('条件 JSON 必须是合法 JSON 字符串'))
  }
}

const validateAmountRange = (
  _rule: unknown,
  _value: unknown,
  callback: (error?: Error) => void
) => {
  const minAmount = ruleForm.minAmount
  const maxAmount = ruleForm.maxAmount

  if (
    minAmount !== undefined &&
    maxAmount !== undefined &&
    minAmount !== null &&
    maxAmount !== null &&
    Number(minAmount) > Number(maxAmount)
  ) {
    callback(new Error('最低金额不能大于最高金额'))
    return
  }

  callback()
}

const ruleRules: FormRules = {
  ruleCode: [
    { required: true, message: '请输入规则编码', trigger: 'blur' },
    { max: 64, message: '规则编码不能超过 64 个字符', trigger: 'blur' }
  ],
  ruleName: [
    { required: true, message: '请输入规则名称', trigger: 'blur' },
    { max: 128, message: '规则名称不能超过 128 个字符', trigger: 'blur' }
  ],
  ruleType: [{ required: true, message: '请选择规则类型', trigger: 'change' }],
  priority: [
    { required: true, message: '请输入优先级', trigger: 'blur' },
    { type: 'number', min: 1, max: 9999, message: '优先级范围为 1-9999', trigger: 'blur' }
  ],
  conditionJson: [
    { max: 4096, message: '条件 JSON 不能超过 4096 个字符', trigger: 'blur' },
    { validator: validateConditionJson, trigger: 'blur' }
  ],
  calculationType: [{ required: true, message: '请选择计算方式', trigger: 'change' }],
  calculationValue: [
    { required: true, message: '请输入计算值', trigger: 'blur' },
    { type: 'number', min: 0, message: '计算值不能小于 0', trigger: 'blur' }
  ],
  minAmount: [
    { type: 'number', min: 0, message: '最低金额不能小于 0', trigger: 'blur' },
    { validator: validateAmountRange, trigger: 'blur' }
  ],
  maxAmount: [
    { type: 'number', min: 0, message: '最高金额不能小于 0', trigger: 'blur' },
    { validator: validateAmountRange, trigger: 'blur' }
  ],
  enabled: [{ required: true, message: '请选择启用状态', trigger: 'change' }],
  description: [{ max: 512, message: '规则说明不能超过 512 个字符', trigger: 'blur' }]
}

const simulationRules: FormRules = {
  categoryId: [{ required: true, message: '请输入分类 ID', trigger: 'blur' }],
  deliveryLocationId: [{ required: true, message: '请输入送达地点 ID', trigger: 'blur' }],
  weightKg: [{ type: 'number', min: 0, message: '重量不能小于 0', trigger: 'blur' }]
}

const buildQuery = (): PricingRulePageQueryParams => {
  return {
    pageNo: queryParams.pageNo,
    pageSize: queryParams.pageSize,
    ruleCode: queryParams.ruleCode || undefined,
    ruleName: queryParams.ruleName || undefined,
    ruleType: queryParams.ruleType,
    enabled: queryParams.enabled
  }
}

const loadRules = async () => {
  if (!hasQueryPermission.value) {
    return
  }

  loading.value = true

  try {
    const res = await pagePricingRules(buildQuery())
    ruleList.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadRules()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.ruleCode = ''
  queryParams.ruleName = ''
  queryParams.ruleType = undefined
  queryParams.enabled = undefined
  loadRules()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadRules()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadRules()
}

const resetRuleForm = () => {
  ruleForm.requestId = ''
  ruleForm.ruleCode = ''
  ruleForm.ruleName = ''
  ruleForm.ruleType = undefined
  ruleForm.priority = 1
  ruleForm.conditionJson = ''
  ruleForm.calculationType = undefined
  ruleForm.calculationValue = 0
  ruleForm.minAmount = undefined
  ruleForm.maxAmount = undefined
  ruleForm.enabled = 1
  ruleForm.effectiveStartTime = ''
  ruleForm.effectiveEndTime = ''
  ruleForm.description = ''
  ruleForm.version = undefined
  currentRule.value = null
  ruleFormRef.value?.clearValidate()
}

const fillRuleForm = (rule: PricingRuleVO) => {
  ruleForm.ruleCode = rule.ruleCode || ''
  ruleForm.ruleName = rule.ruleName || ''
  ruleForm.ruleType = rule.ruleType
  ruleForm.priority = rule.priority ?? 1
  ruleForm.conditionJson = rule.conditionJson || ''
  ruleForm.calculationType = rule.calculationType
  ruleForm.calculationValue = Number(rule.calculationValue ?? 0)
  ruleForm.minAmount =
    rule.minAmount === undefined || rule.minAmount === null ? undefined : Number(rule.minAmount)
  ruleForm.maxAmount =
    rule.maxAmount === undefined || rule.maxAmount === null ? undefined : Number(rule.maxAmount)
  ruleForm.enabled = rule.enabled ?? 1
  ruleForm.effectiveStartTime = rule.effectiveStartTime || ''
  ruleForm.effectiveEndTime = rule.effectiveEndTime || ''
  ruleForm.description = rule.description || ''
  ruleForm.version = rule.version
}

const openCreateDialog = () => {
  if (!hasCreatePermission.value) {
    ElMessage.error('无新增定价规则权限')
    return
  }

  resetRuleForm()
  ruleDialogMode.value = 'create'
  ruleForm.requestId = generateRequestId('pricing-rule')
  ruleDialogVisible.value = true
}

const openEditDialog = async (row: PricingRuleVO) => {
  if (!hasUpdatePermission.value) {
    ElMessage.error('无编辑定价规则权限')
    return
  }

  if (!row.id) return

  resetRuleForm()
  ruleDialogMode.value = 'edit'
  currentRule.value = row
  fillRuleForm(row)
  ruleForm.requestId = generateRequestId('pricing-rule')
  ruleDialogVisible.value = true

  try {
    const res = await getPricingRuleDetail(row.id)
    currentRule.value = res.data || row
    fillRuleForm(currentRule.value)
  } catch (error) {
    ruleDialogVisible.value = false
  }
}

const buildRulePayload = (): PricingRuleSaveRequest => {
  return {
    requestId: ruleForm.requestId,
    ruleCode: ruleForm.ruleCode.trim(),
    ruleName: ruleForm.ruleName.trim(),
    ruleType: Number(ruleForm.ruleType),
    priority: Number(ruleForm.priority),
    conditionJson: ruleForm.conditionJson.trim() || undefined,
    calculationType: Number(ruleForm.calculationType),
    calculationValue: Number(ruleForm.calculationValue).toFixed(4),
    minAmount:
      ruleForm.minAmount === undefined || ruleForm.minAmount === null
        ? undefined
        : Number(ruleForm.minAmount).toFixed(2),
    maxAmount:
      ruleForm.maxAmount === undefined || ruleForm.maxAmount === null
        ? undefined
        : Number(ruleForm.maxAmount).toFixed(2),
    enabled: Number(ruleForm.enabled),
    effectiveStartTime: ruleForm.effectiveStartTime || undefined,
    effectiveEndTime: ruleForm.effectiveEndTime || undefined,
    description: ruleForm.description.trim() || undefined,
    version:
      ruleDialogMode.value === 'edit' && hasRuleVersion(ruleForm.version)
        ? Number(ruleForm.version)
        : undefined
  }
}

const submitRule = async () => {
  const valid = await ruleFormRef.value?.validate()

  if (!valid) {
    return
  }

  if (ruleDialogMode.value === 'edit' && !hasRuleVersion(ruleForm.version)) {
    ElMessage.error('缺少规则版本号，请刷新后重试')
    return
  }

  if (!ruleForm.requestId) {
    ruleForm.requestId = generateRequestId('pricing-rule')
  }

  ruleSubmitting.value = true

  try {
    if (ruleDialogMode.value === 'create') {
      await createPricingRule(buildRulePayload())
      ElMessage.success('定价规则新增成功')
    } else if (currentRule.value?.id) {
      await updatePricingRule(currentRule.value.id, buildRulePayload())
      ElMessage.success('定价规则保存成功')
    }

    ruleForm.requestId = ''
    ruleDialogVisible.value = false
    await loadRules()
  } finally {
    ruleSubmitting.value = false
  }
}

const openDetail = async (row: PricingRuleVO) => {
  if (!hasQueryPermission.value) {
    ElMessage.error('无定价规则详情权限')
    return
  }

  if (!row.id) return

  detailVisible.value = true
  detailLoading.value = true
  currentDetail.value = null

  try {
    const res = await getPricingRuleDetail(row.id)
    currentDetail.value = res.data || null
  } finally {
    detailLoading.value = false
  }
}

const handleStatusChange = async (row: PricingRuleVO) => {
  if (!hasStatusPermission.value) {
    ElMessage.error('无启禁定价规则权限')
    return
  }

  if (!row.id || !hasRuleVersion(row.version)) {
    ElMessage.error('缺少规则版本号，请刷新后重试')
    return
  }

  const nextEnabled = row.enabled === 1 ? 0 : 1
  const actionText = nextEnabled === 1 ? '启用' : '禁用'

  try {
    await ElMessageBox.confirm(
      `${actionText}后会影响后续订单报价，请确认规则配置和生效时间正确。`,
      `${actionText}定价规则`,
      {
        confirmButtonText: actionText,
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch (error) {
    return
  }

  try {
    await updatePricingRuleStatus(row.id, {
      requestId: generateRequestId('pricing-status'),
      enabled: nextEnabled,
      version: Number(row.version)
    })
    ElMessage.success(`${actionText}成功`)
    await loadRules()
  } catch (error) {
    await loadRules()
  }
}

const handleDelete = async (row: PricingRuleVO) => {
  if (!hasDeletePermission.value) {
    ElMessage.error('无删除定价规则权限')
    return
  }

  if (!row.id) return

  try {
    await ElMessageBox.confirm(
      '后端仅允许删除已禁用或未生效的定价规则。删除后不可恢复，确认继续吗？',
      '删除定价规则',
      {
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        type: 'warning',
        confirmButtonClass: 'el-button--danger'
      }
    )
  } catch (error) {
    return
  }

  await deletePricingRule(row.id)
  ElMessage.success('删除成功')
  await loadRules()
}

const applyConditionExample = (value: string) => {
  ruleForm.conditionJson = value
  clearRuleRequestId()
  ruleFormRef.value?.validateField('conditionJson')
}

const resetSimulationForm = () => {
  simulationForm.requestId = ''
  simulationForm.categoryId = undefined
  simulationForm.pickupLocationId = undefined
  simulationForm.deliveryLocationId = undefined
  simulationForm.weightKg = undefined
  simulationForm.expectDeliveryTime = ''
  simulationResult.value = null
  simulationFormRef.value?.clearValidate()
}

const openSimulationDialog = () => {
  if (!hasSimulationPermission.value) {
    ElMessage.error('无模拟计价权限')
    return
  }

  resetSimulationForm()
  simulationForm.requestId = generateRequestId('pricing-sim')
  simulationDialogVisible.value = true
}

const submitSimulation = async () => {
  const valid = await simulationFormRef.value?.validate()

  if (!valid || !simulationForm.categoryId || !simulationForm.deliveryLocationId) {
    return
  }

  if (!simulationForm.requestId) {
    simulationForm.requestId = generateRequestId('pricing-sim')
  }

  simulationSubmitting.value = true

  try {
    const res = await simulateOrderPricing({
      requestId: simulationForm.requestId,
      categoryId: simulationForm.categoryId,
      pickupLocationId: simulationForm.pickupLocationId,
      deliveryLocationId: simulationForm.deliveryLocationId,
      weightKg:
        simulationForm.weightKg === undefined || simulationForm.weightKg === null
          ? undefined
          : Number(simulationForm.weightKg).toFixed(2),
      expectDeliveryTime: simulationForm.expectDeliveryTime || undefined
    })
    simulationResult.value = res.data || null
    ElMessage.success('模拟计价完成')
    simulationForm.requestId = ''
  } finally {
    simulationSubmitting.value = false
  }
}

onMounted(() => {
  loadRules()
})
</script>

<template>
  <div class="admin-pricing-page">
    <template v-if="hasAnyPermission">
      <ElCard shadow="never" class="query-card">
        <ElForm :inline="true" :model="queryParams" class="query-form">
          <ElFormItem label="规则编码">
            <ElInput
              v-model="queryParams.ruleCode"
              clearable
              placeholder="请输入规则编码"
              @keyup.enter="handleSearch"
            />
          </ElFormItem>
          <ElFormItem label="规则名称">
            <ElInput
              v-model="queryParams.ruleName"
              clearable
              placeholder="请输入规则名称"
              @keyup.enter="handleSearch"
            />
          </ElFormItem>
          <ElFormItem label="规则类型">
            <ElSelect
              v-model="queryParams.ruleType"
              clearable
              placeholder="全部"
              style="width: 150px"
            >
              <ElOption
                v-for="item in PRICING_RULE_TYPE_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="启用状态">
            <ElSelect
              v-model="queryParams.enabled"
              clearable
              placeholder="全部"
              style="width: 130px"
            >
              <ElOption
                v-for="item in PRICING_ENABLED_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem>
            <ElButton type="primary" :loading="loading" @click="handleSearch">查询</ElButton>
            <ElButton :disabled="loading" @click="handleReset">重置</ElButton>
          </ElFormItem>
        </ElForm>
      </ElCard>

      <ElCard shadow="never" class="section-card">
        <template #header>
          <div class="card-header">
            <div>
              <div class="card-title">定价规则管理</div>
              <div class="card-subtitle">维护订单报价使用的规则、优先级、生效时间和金额限制</div>
            </div>
            <div class="header-actions">
              <ElButton
                v-if="hasSimulationPermission"
                type="warning"
                plain
                @click="openSimulationDialog"
              >
                模拟计价
              </ElButton>
              <ElButton v-if="hasCreatePermission" type="primary" @click="openCreateDialog">
                新增规则
              </ElButton>
              <ElButton :loading="loading" @click="loadRules">刷新</ElButton>
            </div>
          </div>
        </template>

        <ElTable v-loading="loading" :data="ruleList" border row-key="id">
          <ElTableColumn prop="id" label="ID" width="90" fixed="left" />
          <ElTableColumn prop="ruleCode" label="规则编码" min-width="170" show-overflow-tooltip />
          <ElTableColumn prop="ruleName" label="规则名称" min-width="170" show-overflow-tooltip />
          <ElTableColumn prop="ruleTypeName" label="规则类型" width="120">
            <template #default="{ row }">
              {{ getPricingRuleTypeText(row.ruleType, row.ruleTypeName) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="priority" label="优先级" width="90" />
          <ElTableColumn prop="calculationTypeName" label="计算方式" width="120">
            <template #default="{ row }">
              {{ getPricingCalculationTypeText(row.calculationType, row.calculationTypeName) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="calculationValue" label="计算值" width="120">
            <template #default="{ row }">{{ formatAmount(row.calculationValue, 4) }}</template>
          </ElTableColumn>
          <ElTableColumn prop="minAmount" label="最低金额" width="120">
            <template #default="{ row }">{{ formatAmount(row.minAmount) }}</template>
          </ElTableColumn>
          <ElTableColumn prop="maxAmount" label="最高金额" width="120">
            <template #default="{ row }">{{ formatAmount(row.maxAmount) }}</template>
          </ElTableColumn>
          <ElTableColumn prop="enabledName" label="状态" width="100">
            <template #default="{ row }">
              <ElTag :type="getPricingEnabledTagType(row.enabled)">
                {{ getPricingEnabledText(row.enabled, row.enabledName) }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn prop="effectiveStartTime" label="生效开始" width="170">
            <template #default="{ row }">{{ formatTime(row.effectiveStartTime) }}</template>
          </ElTableColumn>
          <ElTableColumn prop="effectiveEndTime" label="生效结束" width="170">
            <template #default="{ row }">{{ formatTime(row.effectiveEndTime) }}</template>
          </ElTableColumn>
          <ElTableColumn prop="version" label="版本" width="90" />
          <ElTableColumn prop="updateTime" label="更新时间" width="170">
            <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
          </ElTableColumn>
          <ElTableColumn label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <ElButton v-if="hasQueryPermission" link type="primary" @click="openDetail(row)">
                详情
              </ElButton>
              <ElButton v-if="hasUpdatePermission" link type="primary" @click="openEditDialog(row)">
                编辑
              </ElButton>
              <ElButton
                v-if="hasStatusPermission"
                link
                :type="row.enabled === 1 ? 'warning' : 'success'"
                @click="handleStatusChange(row)"
              >
                {{ row.enabled === 1 ? '禁用' : '启用' }}
              </ElButton>
              <ElButton v-if="hasDeletePermission" link type="danger" @click="handleDelete(row)">
                删除
              </ElButton>
            </template>
          </ElTableColumn>
        </ElTable>

        <div class="pagination-wrapper">
          <ElPagination
            v-model:current-page="queryParams.pageNo"
            v-model:page-size="queryParams.pageSize"
            :total="total"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next, jumper"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
          />
        </div>
      </ElCard>
    </template>

    <ElResult v-else icon="warning" title="无智能定价管理权限" sub-title="请联系管理员开通权限" />

    <ElDialog
      v-model="ruleDialogVisible"
      :title="ruleDialogTitle"
      width="860px"
      destroy-on-close
      @closed="resetRuleForm"
    >
      <ElForm
        ref="ruleFormRef"
        :model="ruleForm"
        :rules="ruleRules"
        label-width="120px"
        class="dialog-form"
      >
        <ElRow :gutter="16">
          <ElCol :span="12">
            <ElFormItem label="规则编码" prop="ruleCode">
              <ElInput
                v-model="ruleForm.ruleCode"
                maxlength="64"
                clearable
                @input="clearRuleRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="规则名称" prop="ruleName">
              <ElInput
                v-model="ruleForm.ruleName"
                maxlength="128"
                clearable
                @input="clearRuleRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="规则类型" prop="ruleType">
              <ElSelect
                v-model="ruleForm.ruleType"
                class="w-[100%]"
                placeholder="请选择规则类型"
                @change="clearRuleRequestId"
              >
                <ElOption
                  v-for="item in PRICING_RULE_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="优先级" prop="priority">
              <ElInputNumber
                v-model="ruleForm.priority"
                :min="1"
                :max="9999"
                class="w-[100%]"
                @change="clearRuleRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="计算方式" prop="calculationType">
              <ElSelect
                v-model="ruleForm.calculationType"
                class="w-[100%]"
                placeholder="请选择计算方式"
                @change="clearRuleRequestId"
              >
                <ElOption
                  v-for="item in PRICING_CALCULATION_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="计算值" prop="calculationValue">
              <ElInputNumber
                v-model="ruleForm.calculationValue"
                :min="0"
                :precision="4"
                :step="0.1"
                class="w-[100%]"
                @change="clearRuleRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="最低金额" prop="minAmount">
              <ElInputNumber
                v-model="ruleForm.minAmount"
                :min="0"
                :precision="2"
                :step="1"
                class="w-[100%]"
                @change="clearRuleRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="最高金额" prop="maxAmount">
              <ElInputNumber
                v-model="ruleForm.maxAmount"
                :min="0"
                :precision="2"
                :step="1"
                class="w-[100%]"
                @change="clearRuleRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="启用状态" prop="enabled">
              <ElSelect
                v-model="ruleForm.enabled"
                class="w-[100%]"
                placeholder="请选择启用状态"
                @change="clearRuleRequestId"
              >
                <ElOption
                  v-for="item in PRICING_ENABLED_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="版本号" v-if="ruleDialogMode === 'edit'">
              {{ ruleForm.version ?? '-' }}
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="生效开始">
              <ElDatePicker
                v-model="ruleForm.effectiveStartTime"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="请选择生效开始时间"
                class="w-[100%]"
                @change="clearRuleRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="生效结束">
              <ElDatePicker
                v-model="ruleForm.effectiveEndTime"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="请选择生效结束时间"
                class="w-[100%]"
                @change="clearRuleRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="24">
            <ElFormItem label="条件 JSON" prop="conditionJson">
              <div class="condition-editor">
                <div class="condition-examples">
                  <ElButton
                    v-for="item in CONDITION_JSON_EXAMPLES"
                    :key="item.label"
                    size="small"
                    @click="applyConditionExample(item.value)"
                  >
                    {{ item.label }}
                  </ElButton>
                </div>
                <ElInput
                  v-model="ruleForm.conditionJson"
                  type="textarea"
                  :rows="5"
                  maxlength="4096"
                  show-word-limit
                  placeholder='例如 {"field":"distanceMeters","op":"GT","value":1000}'
                  @input="clearRuleRequestId"
                />
              </div>
            </ElFormItem>
          </ElCol>
          <ElCol :span="24">
            <ElFormItem label="规则说明" prop="description">
              <ElInput
                v-model="ruleForm.description"
                type="textarea"
                :rows="3"
                maxlength="512"
                show-word-limit
                @input="clearRuleRequestId"
              />
            </ElFormItem>
          </ElCol>
        </ElRow>
      </ElForm>
      <template #footer>
        <ElButton :disabled="ruleSubmitting" @click="ruleDialogVisible = false">取消</ElButton>
        <ElButton
          type="primary"
          :loading="ruleSubmitting"
          :disabled="ruleSubmitting"
          @click="submitRule"
        >
          保存
        </ElButton>
      </template>
    </ElDialog>

    <ElDrawer v-model="detailVisible" title="定价规则详情" size="760px" destroy-on-close>
      <div v-loading="detailLoading" class="detail-wrap">
        <ElEmpty v-if="!currentDetail && !detailLoading" description="暂无规则详情" />
        <template v-if="currentDetail">
          <ElDescriptions :column="2" border>
            <ElDescriptionsItem label="ID">{{ currentDetail.id }}</ElDescriptionsItem>
            <ElDescriptionsItem label="规则编码">
              {{ formatNullableText(currentDetail.ruleCode) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="规则名称">
              {{ formatNullableText(currentDetail.ruleName) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="规则类型">
              {{ getPricingRuleTypeText(currentDetail.ruleType, currentDetail.ruleTypeName) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="优先级">{{
              currentDetail.priority ?? '-'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="计算方式">
              {{
                getPricingCalculationTypeText(
                  currentDetail.calculationType,
                  currentDetail.calculationTypeName
                )
              }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="计算值">
              {{ formatAmount(currentDetail.calculationValue, 4) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="金额限制">
              {{ formatAmount(currentDetail.minAmount) }} /
              {{ formatAmount(currentDetail.maxAmount) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="启用状态">
              <ElTag :type="getPricingEnabledTagType(currentDetail.enabled)">
                {{ getPricingEnabledText(currentDetail.enabled, currentDetail.enabledName) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="版本号">{{
              currentDetail.version ?? '-'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="生效开始">
              {{ formatTime(currentDetail.effectiveStartTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="生效结束">
              {{ formatTime(currentDetail.effectiveEndTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="创建时间">
              {{ formatTime(currentDetail.createTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="更新时间">
              {{ formatTime(currentDetail.updateTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="条件 JSON" :span="2">
              <pre class="json-block">{{ currentDetail.conditionJson || '无条件' }}</pre>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="规则说明" :span="2">
              {{ formatNullableText(currentDetail.description) }}
            </ElDescriptionsItem>
          </ElDescriptions>
        </template>
      </div>
      <template #footer>
        <div class="drawer-footer">
          <ElButton @click="detailVisible = false">关闭</ElButton>
        </div>
      </template>
    </ElDrawer>

    <ElDialog
      v-model="simulationDialogVisible"
      title="模拟计价"
      width="760px"
      destroy-on-close
      @closed="resetSimulationForm"
    >
      <ElForm
        ref="simulationFormRef"
        :model="simulationForm"
        :rules="simulationRules"
        label-width="130px"
        class="dialog-form"
      >
        <ElRow :gutter="16">
          <ElCol :span="12">
            <ElFormItem label="分类 ID" prop="categoryId">
              <ElInputNumber
                v-model="simulationForm.categoryId"
                :min="1"
                :precision="0"
                class="w-[100%]"
                @change="clearSimulationRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="取件地点 ID">
              <ElInputNumber
                v-model="simulationForm.pickupLocationId"
                :min="1"
                :precision="0"
                class="w-[100%]"
                @change="clearSimulationRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="送达地点 ID" prop="deliveryLocationId">
              <ElInputNumber
                v-model="simulationForm.deliveryLocationId"
                :min="1"
                :precision="0"
                class="w-[100%]"
                @change="clearSimulationRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="12">
            <ElFormItem label="重量 kg" prop="weightKg">
              <ElInputNumber
                v-model="simulationForm.weightKg"
                :min="0"
                :precision="2"
                :step="0.5"
                class="w-[100%]"
                @change="clearSimulationRequestId"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :span="24">
            <ElFormItem label="期望送达时间">
              <ElDatePicker
                v-model="simulationForm.expectDeliveryTime"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="请选择期望送达时间"
                class="w-[100%]"
                @change="clearSimulationRequestId"
              />
            </ElFormItem>
          </ElCol>
        </ElRow>
      </ElForm>

      <ElDescriptions
        v-if="simulationResult"
        title="计价结果"
        :column="2"
        border
        class="simulation-result"
      >
        <ElDescriptionsItem label="分类 ID">
          {{ simulationResult.categoryId ?? '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="取件地点 ID">
          {{ simulationResult.pickupLocationId ?? '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="送达地点 ID">
          {{ simulationResult.deliveryLocationId ?? '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="距离">
          {{ simulationResult.distanceMeters ?? '-' }} 米
        </ElDescriptionsItem>
        <ElDescriptionsItem label="重量">
          {{ formatAmount(simulationResult.weightKg) }} kg
        </ElDescriptionsItem>
        <ElDescriptionsItem label="币种">
          {{ simulationResult.currency || 'CNY' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="基础金额">
          {{ formatAmount(simulationResult.baseAmount) }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="总金额">
          <span class="total-amount">{{ formatAmount(simulationResult.totalAmount) }}</span>
        </ElDescriptionsItem>
        <ElDescriptionsItem label="规则版本" :span="2">
          {{ formatNullableText(simulationResult.ruleVersion) }}
        </ElDescriptionsItem>
      </ElDescriptions>

      <ElTable
        v-if="simulationResult"
        :data="simulationResult.components || []"
        border
        class="component-table"
      >
        <ElTableColumn prop="componentTypeName" label="组成类型" min-width="120" />
        <ElTableColumn prop="ruleCode" label="规则编码" min-width="160" />
        <ElTableColumn prop="amount" label="金额" width="120">
          <template #default="{ row }">{{ formatAmount(row.amount) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="description" label="说明" min-width="180" show-overflow-tooltip />
        <ElTableColumn prop="sortNo" label="排序" width="90" />
      </ElTable>

      <template #footer>
        <ElButton :disabled="simulationSubmitting" @click="simulationDialogVisible = false">
          关闭
        </ElButton>
        <ElButton
          type="primary"
          :loading="simulationSubmitting"
          :disabled="simulationSubmitting"
          @click="submitSimulation"
        >
          开始模拟
        </ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.admin-pricing-page {
  padding: 16px;
}

.query-card,
.section-card {
  margin-bottom: 16px;
}

.query-form :deep(.el-form-item) {
  margin-bottom: 0;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.card-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.card-subtitle {
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.dialog-form {
  margin-top: 4px;
}

.condition-editor {
  width: 100%;
}

.condition-examples {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}

.detail-wrap {
  min-height: 240px;
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
}

.json-block {
  max-height: 220px;
  padding: 10px;
  margin: 0;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-all;
  background: var(--el-fill-color-light);
  border-radius: 4px;
}

.simulation-result,
.component-table {
  margin-top: 16px;
}

.total-amount {
  color: var(--el-color-danger);
  font-weight: 700;
}
</style>
