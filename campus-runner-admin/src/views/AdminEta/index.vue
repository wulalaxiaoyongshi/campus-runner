<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { getEtaConfig, getEtaModelMetrics, startEtaBacktest, updateEtaConfig } from '@/api/adminEta'
import type {
  EtaBacktestJobVO,
  EtaConfigVO,
  EtaModelMetricQueryParams,
  EtaModelMetricVO
} from '@/api/adminEta/types'
import {
  ETA_ENABLED_OPTIONS,
  ETA_MODEL_MODE_OPTIONS,
  getEtaBacktestStatusTagType,
  getEtaBacktestStatusText,
  getEtaEnabledTagType,
  getEtaEnabledText
} from '@/constants/adminEta'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const configLoading = ref(false)
const configSubmitting = ref(false)
const metricLoading = ref(false)
const backtestSubmitting = ref(false)

const configFormRef = ref<FormInstance>()
const backtestFormRef = ref<FormInstance>()

const currentConfig = ref<EtaConfigVO | null>(null)
const latestBacktestJob = ref<EtaBacktestJobVO | null>(null)
const metricRecords = ref<EtaModelMetricVO[]>([])
const metricTotal = ref(0)
const metricModelVersion = ref('')
const metricTimeRange = ref<[string, string] | []>([])
const backtestTimeRange = ref<[string, string] | []>([])

const hasConfigQueryPermission = computed(() => hasPermission('eta:config:query'))
const hasConfigUpdatePermission = computed(() => hasPermission('eta:config:update'))
const hasModelQueryPermission = computed(() => hasPermission('eta:model:query'))
const hasBacktestPermission = computed(() => hasPermission('eta:model:backtest'))
const hasAnyPermission = computed(
  () =>
    hasConfigQueryPermission.value ||
    hasConfigUpdatePermission.value ||
    hasModelQueryPermission.value ||
    hasBacktestPermission.value ||
    hasPermission('eta:manage')
)

const configForm = reactive({
  enabled: 1,
  recalculateIntervalSeconds: 60,
  locationChangeThresholdMeters: 100,
  fallbackPickupMinutes: 15,
  fallbackDeliveryMinutesPerKm: 12,
  modelMode: 'RULE',
  activeModelVersion: '',
  version: undefined as number | undefined
})

const backtestForm = reactive({
  modelVersion: '',
  sampleLimit: 1000
})

const metricQuery = reactive<EtaModelMetricQueryParams>({
  modelVersion: '',
  beginTime: undefined,
  endTime: undefined,
  limit: 20
})

const hasVersion = (version: unknown) => {
  return version !== undefined && version !== null && version !== ''
}

const generateRequestId = (prefix: string) => {
  return `${prefix}-${createRequestId()}`
}

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const formatNullableText = (value?: string | number | null) => {
  return value === undefined || value === null || value === '' ? '-' : String(value)
}

const formatNumber = (value?: string | number | null, digits = 2) => {
  if (value === undefined || value === null || value === '') {
    return '-'
  }

  const numberValue = Number(value)
  return Number.isNaN(numberValue) ? String(value) : numberValue.toFixed(digits)
}

const formatPercent = (value?: string | number | null) => {
  if (value === undefined || value === null || value === '') {
    return '-'
  }

  const numberValue = Number(value)
  return Number.isNaN(numberValue) ? String(value) : `${(numberValue * 100).toFixed(2)}%`
}

const validateBacktestRange = (
  _rule: unknown,
  _value: unknown,
  callback: (error?: Error) => void
) => {
  if (!Array.isArray(backtestTimeRange.value) || backtestTimeRange.value.length !== 2) {
    callback(new Error('请选择回测时间范围'))
    return
  }

  const [startTime, endTime] = backtestTimeRange.value
  if (
    new Date(startTime.replace(/-/g, '/')).getTime() >=
    new Date(endTime.replace(/-/g, '/')).getTime()
  ) {
    callback(new Error('回测开始时间必须早于结束时间'))
    return
  }

  callback()
}

const configRules: FormRules = {
  enabled: [{ required: true, message: '请选择启用状态', trigger: 'change' }],
  recalculateIntervalSeconds: [
    { required: true, message: '请输入重算间隔', trigger: 'blur' },
    { type: 'number', min: 10, max: 3600, message: '重算间隔范围为 10-3600 秒', trigger: 'blur' }
  ],
  locationChangeThresholdMeters: [
    { required: true, message: '请输入位置变化阈值', trigger: 'blur' },
    {
      type: 'number',
      min: 10,
      max: 5000,
      message: '位置变化阈值范围为 10-5000 米',
      trigger: 'blur'
    }
  ],
  fallbackPickupMinutes: [
    { required: true, message: '请输入兜底取件分钟数', trigger: 'blur' },
    { type: 'number', min: 0, max: 180, message: '兜底取件分钟数范围为 0-180', trigger: 'blur' }
  ],
  fallbackDeliveryMinutesPerKm: [
    { required: true, message: '请输入兜底每公里分钟数', trigger: 'blur' },
    { type: 'number', min: 0.01, message: '兜底每公里分钟数必须大于 0', trigger: 'blur' }
  ],
  modelMode: [{ required: true, message: '请选择模型模式', trigger: 'change' }],
  activeModelVersion: [
    { required: true, message: '请输入当前模型版本', trigger: 'blur' },
    { max: 64, message: '模型版本最多 64 个字符', trigger: 'blur' }
  ]
}

const backtestRules: FormRules = {
  modelVersion: [
    { required: true, message: '请输入模型版本', trigger: 'blur' },
    { max: 64, message: '模型版本最多 64 个字符', trigger: 'blur' }
  ],
  sampleLimit: [
    { required: true, message: '请输入样本数量', trigger: 'blur' },
    { type: 'number', min: 1, max: 10000, message: '样本数量范围为 1-10000', trigger: 'blur' }
  ],
  timeRange: [{ validator: validateBacktestRange, trigger: 'change' }]
}

const fillConfigForm = (config: EtaConfigVO) => {
  configForm.enabled = config.enabled ?? 1
  configForm.recalculateIntervalSeconds = config.recalculateIntervalSeconds ?? 60
  configForm.locationChangeThresholdMeters = config.locationChangeThresholdMeters ?? 100
  configForm.fallbackPickupMinutes = config.fallbackPickupMinutes ?? 15
  configForm.fallbackDeliveryMinutesPerKm = Number(config.fallbackDeliveryMinutesPerKm ?? 12)
  configForm.modelMode = config.modelMode || 'RULE'
  configForm.activeModelVersion = config.activeModelVersion || ''
  configForm.version = config.version
}

const loadConfig = async () => {
  if (!hasConfigQueryPermission.value) {
    return
  }

  configLoading.value = true

  try {
    const res = await getEtaConfig()
    currentConfig.value = res.data || null
    if (currentConfig.value) {
      fillConfigForm(currentConfig.value)
      if (!backtestForm.modelVersion) {
        backtestForm.modelVersion = currentConfig.value.activeModelVersion || ''
      }
      if (!metricQuery.modelVersion) {
        metricQuery.modelVersion = currentConfig.value.activeModelVersion || ''
      }
    }
  } finally {
    configLoading.value = false
  }
}

const submitConfig = async () => {
  if (!hasConfigUpdatePermission.value) {
    ElMessage.error('无修改 ETA 配置权限')
    return
  }

  const valid = await configFormRef.value?.validate()
  if (!valid) return

  if (!hasVersion(configForm.version)) {
    ElMessage.error('缺少配置版本号，请刷新后重试')
    return
  }

  configSubmitting.value = true

  try {
    await updateEtaConfig({
      requestId: generateRequestId('eta-config'),
      enabled: Number(configForm.enabled),
      recalculateIntervalSeconds: Number(configForm.recalculateIntervalSeconds),
      locationChangeThresholdMeters: Number(configForm.locationChangeThresholdMeters),
      fallbackPickupMinutes: Number(configForm.fallbackPickupMinutes),
      fallbackDeliveryMinutesPerKm: Number(configForm.fallbackDeliveryMinutesPerKm).toFixed(2),
      modelMode: configForm.modelMode,
      activeModelVersion: configForm.activeModelVersion.trim(),
      version: Number(configForm.version)
    })
    ElMessage.success('ETA 配置保存成功')
    await loadConfig()
  } catch (error: any) {
    if (error?.code === 65002 || String(error?.message || '').includes('变化')) {
      ElMessage.error('配置已被修改，请刷新后重试')
    }
    await loadConfig()
  } finally {
    configSubmitting.value = false
  }
}

const syncMetricRangeToQuery = () => {
  if (Array.isArray(metricTimeRange.value) && metricTimeRange.value.length === 2) {
    metricQuery.beginTime = metricTimeRange.value[0]
    metricQuery.endTime = metricTimeRange.value[1]
  } else {
    metricQuery.beginTime = undefined
    metricQuery.endTime = undefined
  }
}

const loadMetrics = async () => {
  if (!hasModelQueryPermission.value) {
    return
  }

  syncMetricRangeToQuery()
  metricLoading.value = true

  try {
    const res = await getEtaModelMetrics({
      modelVersion: metricQuery.modelVersion?.trim() || undefined,
      beginTime: metricQuery.beginTime,
      endTime: metricQuery.endTime,
      limit: metricQuery.limit
    })
    metricModelVersion.value = res.data?.modelVersion || ''
    metricTotal.value = res.data?.total || 0
    metricRecords.value = Array.isArray(res.data?.records) ? res.data.records : []
  } finally {
    metricLoading.value = false
  }
}

const resetMetricQuery = () => {
  metricQuery.modelVersion = currentConfig.value?.activeModelVersion || ''
  metricQuery.beginTime = undefined
  metricQuery.endTime = undefined
  metricQuery.limit = 20
  metricTimeRange.value = []
  loadMetrics()
}

const startBacktest = async () => {
  if (!hasBacktestPermission.value) {
    ElMessage.error('无启动 ETA 回测权限')
    return
  }

  const valid = await backtestFormRef.value?.validate()
  if (!valid) return

  const [startTime, endTime] = backtestTimeRange.value as [string, string]
  backtestSubmitting.value = true

  try {
    const res = await startEtaBacktest({
      requestId: generateRequestId('eta-backtest'),
      modelVersion: backtestForm.modelVersion.trim(),
      startTime,
      endTime,
      sampleLimit: Number(backtestForm.sampleLimit)
    })
    latestBacktestJob.value = res.data || null
    ElMessage.success('ETA 回测任务已提交')
  } finally {
    backtestSubmitting.value = false
  }
}

onMounted(async () => {
  await loadConfig()
  await loadMetrics()
})
</script>

<template>
  <div class="admin-eta-page">
    <ElResult
      v-if="!hasAnyPermission"
      icon="warning"
      title="无 ETA 管理权限"
      sub-title="请联系管理员开通权限"
    />

    <template v-else>
      <ElCard
        v-if="hasConfigQueryPermission || hasConfigUpdatePermission"
        shadow="never"
        class="eta-card"
      >
        <template #header>
          <div class="card-header">
            <div>
              <div class="card-title">ETA 配置</div>
              <div class="card-desc">控制订单 ETA 重算频率、兜底规则和当前模型版本</div>
            </div>
            <ElButton :loading="configLoading" @click="loadConfig">刷新配置</ElButton>
          </div>
        </template>

        <ElSkeleton :loading="configLoading && !currentConfig" animated :rows="5">
          <ElForm
            ref="configFormRef"
            :model="configForm"
            :rules="configRules"
            label-width="170px"
            class="eta-form"
          >
            <ElRow :gutter="18">
              <ElCol :span="8">
                <ElFormItem label="启用状态" prop="enabled">
                  <ElSelect v-model="configForm.enabled" class="full-width">
                    <ElOption
                      v-for="item in ETA_ENABLED_OPTIONS"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </ElSelect>
                </ElFormItem>
              </ElCol>
              <ElCol :span="8">
                <ElFormItem label="模型模式" prop="modelMode">
                  <ElSelect v-model="configForm.modelMode" class="full-width">
                    <ElOption
                      v-for="item in ETA_MODEL_MODE_OPTIONS"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </ElSelect>
                </ElFormItem>
              </ElCol>
              <ElCol :span="8">
                <ElFormItem label="当前模型版本" prop="activeModelVersion">
                  <ElInput v-model="configForm.activeModelVersion" maxlength="64" clearable />
                </ElFormItem>
              </ElCol>
              <ElCol :span="8">
                <ElFormItem label="重算间隔（秒）" prop="recalculateIntervalSeconds">
                  <ElInputNumber
                    v-model="configForm.recalculateIntervalSeconds"
                    :min="10"
                    :max="3600"
                    class="full-width"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :span="8">
                <ElFormItem label="位置阈值（米）" prop="locationChangeThresholdMeters">
                  <ElInputNumber
                    v-model="configForm.locationChangeThresholdMeters"
                    :min="10"
                    :max="5000"
                    class="full-width"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :span="8">
                <ElFormItem label="兜底取件分钟" prop="fallbackPickupMinutes">
                  <ElInputNumber
                    v-model="configForm.fallbackPickupMinutes"
                    :min="0"
                    :max="180"
                    class="full-width"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :span="8">
                <ElFormItem label="每公里配送分钟" prop="fallbackDeliveryMinutesPerKm">
                  <ElInputNumber
                    v-model="configForm.fallbackDeliveryMinutesPerKm"
                    :min="0.01"
                    :precision="2"
                    :step="0.1"
                    class="full-width"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :span="8">
                <ElFormItem label="版本号">
                  <ElInput :model-value="formatNullableText(configForm.version)" disabled />
                </ElFormItem>
              </ElCol>
            </ElRow>

            <div class="form-actions">
              <ElTag :type="getEtaEnabledTagType(currentConfig?.enabled)">
                {{ getEtaEnabledText(currentConfig?.enabled, currentConfig?.enabledName) }}
              </ElTag>
              <span class="muted-text">更新时间：{{ formatTime(currentConfig?.updateTime) }}</span>
              <ElButton
                v-if="hasConfigUpdatePermission"
                type="primary"
                :loading="configSubmitting"
                @click="submitConfig"
              >
                保存配置
              </ElButton>
            </div>
          </ElForm>
        </ElSkeleton>
      </ElCard>

      <ElRow :gutter="18" class="eta-grid">
        <ElCol :span="9">
          <ElCard v-if="hasBacktestPermission" shadow="never" class="eta-card">
            <template #header>
              <div class="card-header">
                <div>
                  <div class="card-title">ETA 回测任务</div>
                  <div class="card-desc">提交后异步执行，请稍后刷新模型指标</div>
                </div>
              </div>
            </template>

            <ElForm
              ref="backtestFormRef"
              :model="backtestForm"
              :rules="backtestRules"
              label-width="120px"
            >
              <ElFormItem label="模型版本" prop="modelVersion">
                <ElInput v-model="backtestForm.modelVersion" maxlength="64" clearable />
              </ElFormItem>
              <ElFormItem label="回测时间" prop="timeRange">
                <ElDatePicker
                  v-model="backtestTimeRange"
                  type="datetimerange"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  start-placeholder="开始时间"
                  end-placeholder="结束时间"
                  class="full-width"
                />
              </ElFormItem>
              <ElFormItem label="样本数量" prop="sampleLimit">
                <ElInputNumber
                  v-model="backtestForm.sampleLimit"
                  :min="1"
                  :max="10000"
                  class="full-width"
                />
              </ElFormItem>
              <ElButton type="primary" :loading="backtestSubmitting" @click="startBacktest">
                启动回测
              </ElButton>
            </ElForm>

            <ElAlert
              class="async-alert"
              type="info"
              :closable="false"
              show-icon
              title="回测为异步任务，接口返回仅表示任务已提交。"
            />

            <ElDescriptions v-if="latestBacktestJob" class="job-result" :column="1" border>
              <ElDescriptionsItem label="任务编号">{{
                latestBacktestJob.jobNo || '-'
              }}</ElDescriptionsItem>
              <ElDescriptionsItem label="模型版本">{{
                latestBacktestJob.modelVersion || '-'
              }}</ElDescriptionsItem>
              <ElDescriptionsItem label="状态">
                <ElTag :type="getEtaBacktestStatusTagType(latestBacktestJob.jobStatus)">
                  {{
                    getEtaBacktestStatusText(
                      latestBacktestJob.jobStatus,
                      latestBacktestJob.jobStatusName
                    )
                  }}
                </ElTag>
              </ElDescriptionsItem>
              <ElDescriptionsItem label="提交时间">{{
                formatTime(latestBacktestJob.createTime)
              }}</ElDescriptionsItem>
            </ElDescriptions>
          </ElCard>
        </ElCol>

        <ElCol :span="15">
          <ElCard v-if="hasModelQueryPermission" shadow="never" class="eta-card">
            <template #header>
              <div class="card-header">
                <div>
                  <div class="card-title">ETA 模型指标</div>
                  <div class="card-desc"
                    >当前查询模型：{{ metricModelVersion || '-' }}，共 {{ metricTotal }} 条</div
                  >
                </div>
                <ElButton type="primary" plain :loading="metricLoading" @click="loadMetrics"
                  >刷新指标</ElButton
                >
              </div>
            </template>

            <ElForm :model="metricQuery" inline class="query-form">
              <ElFormItem label="模型版本">
                <ElInput v-model="metricQuery.modelVersion" clearable placeholder="默认当前模型" />
              </ElFormItem>
              <ElFormItem label="统计时间">
                <ElDatePicker
                  v-model="metricTimeRange"
                  type="datetimerange"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  start-placeholder="开始时间"
                  end-placeholder="结束时间"
                />
              </ElFormItem>
              <ElFormItem label="返回条数">
                <ElInputNumber v-model="metricQuery.limit" :min="1" :max="100" />
              </ElFormItem>
              <ElFormItem>
                <ElButton type="primary" :loading="metricLoading" @click="loadMetrics"
                  >查询</ElButton
                >
                <ElButton @click="resetMetricQuery">重置</ElButton>
              </ElFormItem>
            </ElForm>

            <ElTable v-loading="metricLoading" :data="metricRecords" border stripe>
              <ElTableColumn
                prop="modelVersion"
                label="模型版本"
                min-width="150"
                show-overflow-tooltip
              />
              <ElTableColumn prop="sampleCount" label="样本数" width="100" />
              <ElTableColumn label="MAE" width="90">
                <template #default="{ row }">{{ formatNumber(row.maeMinutes) }}</template>
              </ElTableColumn>
              <ElTableColumn label="RMSE" width="90">
                <template #default="{ row }">{{ formatNumber(row.rmseMinutes) }}</template>
              </ElTableColumn>
              <ElTableColumn label="10分钟准确率" width="130">
                <template #default="{ row }">{{ formatPercent(row.within10MinutesRate) }}</template>
              </ElTableColumn>
              <ElTableColumn label="P50误差" width="100">
                <template #default="{ row }">{{ formatNumber(row.p50ErrorMinutes) }}</template>
              </ElTableColumn>
              <ElTableColumn label="P90误差" width="100">
                <template #default="{ row }">{{ formatNumber(row.p90ErrorMinutes) }}</template>
              </ElTableColumn>
              <ElTableColumn label="统计周期" min-width="230">
                <template #default="{ row }">
                  {{ formatTime(row.periodStart) }} 至 {{ formatTime(row.periodEnd) }}
                </template>
              </ElTableColumn>
              <ElTableColumn label="创建时间" width="170">
                <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
              </ElTableColumn>
            </ElTable>
          </ElCard>
        </ElCol>
      </ElRow>
    </template>
  </div>
</template>

<style scoped>
.admin-eta-page {
  padding: 20px;
}

.eta-card {
  margin-bottom: 18px;
}

.eta-grid {
  align-items: stretch;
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

.card-desc,
.muted-text {
  margin-top: 4px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.full-width {
  width: 100%;
}

.form-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
}

.query-form {
  margin-bottom: 12px;
}

.async-alert,
.job-result {
  margin-top: 16px;
}
</style>
