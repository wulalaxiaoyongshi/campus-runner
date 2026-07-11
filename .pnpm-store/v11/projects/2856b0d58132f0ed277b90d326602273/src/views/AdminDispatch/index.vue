<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  getDispatchCandidates,
  getDispatchConfig,
  getDispatchTaskDetail,
  getDispatchTasks,
  manualAssign,
  retryDispatchTask,
  startAutoDispatch,
  updateDispatchConfig
} from '@/api/adminDispatch'
import type {
  DispatchCandidateListVO,
  DispatchConfigVO,
  DispatchTaskCandidateVO,
  DispatchTaskPageQueryDTO,
  DispatchTaskVO
} from '@/api/adminDispatch/types'
import {
  DISPATCH_MODEL_MODE_OPTIONS,
  DISPATCH_TASK_STATUS_OPTIONS,
  DISPATCH_TYPE_OPTIONS,
  getDispatchCandidateStatusTagType,
  getDispatchCandidateStatusText,
  getDispatchModelModeText,
  getDispatchSwitchTagType,
  getDispatchSwitchText,
  getDispatchTaskStatusTagType,
  getDispatchTaskStatusText,
  getDispatchTypeText
} from '@/constants/adminDispatch'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const configLoading = ref(false)
const configSubmitting = ref(false)
const candidateLoading = ref(false)
const autoSubmitting = ref(false)
const manualSubmitting = ref(false)
const taskLoading = ref(false)
const taskDetailLoading = ref(false)
const retrySubmitting = ref(false)

const configFormRef = ref<FormInstance>()
const autoFormRef = ref<FormInstance>()
const manualFormRef = ref<FormInstance>()
const retryFormRef = ref<FormInstance>()

const currentConfig = ref<DispatchConfigVO | null>(null)
const candidateResult = ref<DispatchCandidateListVO | null>(null)
const candidateList = ref<DispatchTaskCandidateVO[]>([])
const taskList = ref<DispatchTaskVO[]>([])
const taskTotal = ref(0)
const taskDetailVisible = ref(false)
const taskDetail = ref<{ task?: DispatchTaskVO; candidates?: DispatchTaskCandidateVO[] } | null>(
  null
)

const autoDialogVisible = ref(false)
const manualDialogVisible = ref(false)
const retryDialogVisible = ref(false)
const selectedCandidate = ref<DispatchTaskCandidateVO | null>(null)
const selectedTask = ref<DispatchTaskVO | null>(null)
const taskTimeRange = ref<[string, string] | []>([])

const hasConfigQueryPermission = computed(() => hasPermission('dispatch:config:query'))
const hasConfigUpdatePermission = computed(() => hasPermission('dispatch:config:update'))
const hasAutoPermission = computed(() => hasPermission('dispatch:order:auto'))
const hasCandidatePermission = computed(() => hasPermission('dispatch:candidate:query'))
const hasManualAssignPermission = computed(() => hasPermission('dispatch:manual-assign'))
const hasTaskQueryPermission = computed(() => hasPermission('dispatch:task:query'))
const hasTaskRetryPermission = computed(() => hasPermission('dispatch:task:retry'))
const hasManagePermission = computed(() => hasPermission('dispatch:manage'))
const hasAnyPermission = computed(
  () =>
    hasManagePermission.value ||
    hasConfigQueryPermission.value ||
    hasCandidatePermission.value ||
    hasTaskQueryPermission.value
)

const configForm = reactive({
  enabled: 0,
  autoDispatchEnabled: 0,
  recommendEnabled: 0,
  maxCandidateCount: 10,
  maxDispatchDistanceMeters: 3000,
  dispatchTimeoutSeconds: 60,
  recommendCacheSeconds: 60,
  distanceWeight: 0.4,
  ratingWeight: 0.2,
  creditWeight: 0.2,
  activityWeight: 0.2,
  modelMode: 'RULE',
  activeModelVersion: '',
  version: undefined as number | undefined
})

const operationForm = reactive({
  orderId: undefined as number | undefined,
  limit: 10,
  refresh: true
})

const autoForm = reactive({
  remark: '后台测试自动派单'
})

const manualForm = reactive({
  assignReason: '后台人工派单'
})

const retryForm = reactive({
  retryReason: '后台重试失败派单任务'
})

const taskQuery = reactive<DispatchTaskPageQueryDTO>({
  pageNo: 1,
  pageSize: 10,
  taskNo: '',
  orderNo: '',
  orderId: undefined,
  dispatchType: undefined,
  taskStatus: undefined,
  selectedRunnerId: undefined,
  beginTime: undefined,
  endTime: undefined
})

const weightTotal = computed(() => {
  return (
    Number(configForm.distanceWeight || 0) +
    Number(configForm.ratingWeight || 0) +
    Number(configForm.creditWeight || 0) +
    Number(configForm.activityWeight || 0)
  )
})

const weightTotalText = computed(() => weightTotal.value.toFixed(4))
const weightWarning = computed(() => Math.abs(weightTotal.value - 1) > 0.0001)

const generateRequestId = (prefix: string) => `${prefix}-${createRequestId()}`

const hasVersion = (version: unknown) => {
  return version !== undefined && version !== null && version !== ''
}

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const formatNullableText = (value?: string | number | null) => {
  return value === undefined || value === null || value === '' ? '-' : String(value)
}

const formatNumber = (value?: string | number | null, digits = 2) => {
  if (value === undefined || value === null || value === '') return '-'
  const numberValue = Number(value)
  return Number.isNaN(numberValue) ? String(value) : numberValue.toFixed(digits)
}

const formatDistance = (value?: string | number | null) => {
  if (value === undefined || value === null || value === '') return '-'
  const distance = Number(value)
  if (Number.isNaN(distance)) return String(value)
  if (distance < 1000) return `${distance.toFixed(0)} 米`
  return `${(distance / 1000).toFixed(2)} km`
}

const normalizeErrorMessage = (error: unknown) => {
  const errorLike = error as { code?: number; message?: string }
  const message = errorLike?.message || ''

  if (errorLike?.code === 10005 || message.includes('配置不存在')) {
    return '当前校区未初始化派单配置，请联系管理员初始化'
  }
  if (message.includes('版本') || message.includes('变化') || message.includes('已发生变化')) {
    return '配置已被其他管理员修改，请刷新后再保存'
  }
  if (message.includes('状态') && message.includes('派单')) {
    return '订单不是已支付待接单状态，不能派单'
  }
  if (message.includes('已分派') || message.includes('已被接走')) {
    return '订单已被接走或已分派'
  }
  if (message.includes('候选') || message.includes('跑腿员')) {
    return '暂无可用跑腿员，请检查跑腿员状态、距离范围或稍后重试'
  }

  return ''
}

const showFriendlyError = (error: unknown) => {
  const message = normalizeErrorMessage(error)
  if (message) ElMessage.warning(message)
}

const parseScoreDetail = (value?: string | null) => {
  if (!value) return '-'

  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch (error) {
    return value
  }
}

const configRules: FormRules = {
  maxCandidateCount: [
    { required: true, message: '请输入最大候选人数', trigger: 'blur' },
    { type: 'number', min: 1, max: 100, message: '候选人数范围为 1-100', trigger: 'blur' }
  ],
  maxDispatchDistanceMeters: [
    { required: true, message: '请输入最大派单距离', trigger: 'blur' },
    {
      type: 'number',
      min: 100,
      max: 20000,
      message: '派单距离范围为 100-20000 米',
      trigger: 'blur'
    }
  ],
  dispatchTimeoutSeconds: [
    { required: true, message: '请输入派单超时时间', trigger: 'blur' },
    { type: 'number', min: 10, max: 3600, message: '超时时间范围为 10-3600 秒', trigger: 'blur' }
  ],
  recommendCacheSeconds: [
    { required: true, message: '请输入推荐缓存时间', trigger: 'blur' },
    { type: 'number', min: 10, max: 3600, message: '缓存时间范围为 10-3600 秒', trigger: 'blur' }
  ],
  distanceWeight: [{ required: true, message: '请输入距离权重', trigger: 'blur' }],
  ratingWeight: [{ required: true, message: '请输入评分权重', trigger: 'blur' }],
  creditWeight: [{ required: true, message: '请输入信用权重', trigger: 'blur' }],
  activityWeight: [{ required: true, message: '请输入活跃权重', trigger: 'blur' }],
  modelMode: [{ required: true, message: '请选择模型模式', trigger: 'change' }],
  activeModelVersion: [
    { required: true, message: '请输入当前模型版本', trigger: 'blur' },
    { max: 64, message: '模型版本不能超过 64 个字符', trigger: 'blur' }
  ]
}

const operationRules: FormRules = {
  orderId: [{ required: true, message: '请输入订单 ID', trigger: 'blur' }],
  limit: [
    { required: true, message: '请输入候选人数', trigger: 'blur' },
    { type: 'number', min: 1, max: 100, message: '候选人数范围为 1-100', trigger: 'blur' }
  ]
}

const manualRules: FormRules = {
  assignReason: [{ max: 255, message: '分派原因不能超过 255 个字符', trigger: 'blur' }]
}

const autoRules: FormRules = {
  remark: [{ max: 255, message: '备注不能超过 255 个字符', trigger: 'blur' }]
}

const retryRules: FormRules = {
  retryReason: [{ max: 255, message: '重试原因不能超过 255 个字符', trigger: 'blur' }]
}

const fillConfigForm = (config: DispatchConfigVO) => {
  configForm.enabled = config.enabled ?? 0
  configForm.autoDispatchEnabled = config.autoDispatchEnabled ?? 0
  configForm.recommendEnabled = config.recommendEnabled ?? 0
  configForm.maxCandidateCount = config.maxCandidateCount ?? 10
  configForm.maxDispatchDistanceMeters = config.maxDispatchDistanceMeters ?? 3000
  configForm.dispatchTimeoutSeconds = config.dispatchTimeoutSeconds ?? 60
  configForm.recommendCacheSeconds = config.recommendCacheSeconds ?? 60
  configForm.distanceWeight = Number(config.distanceWeight ?? 0.4)
  configForm.ratingWeight = Number(config.ratingWeight ?? 0.2)
  configForm.creditWeight = Number(config.creditWeight ?? 0.2)
  configForm.activityWeight = Number(config.activityWeight ?? 0.2)
  configForm.modelMode = config.modelMode || 'RULE'
  configForm.activeModelVersion = config.activeModelVersion || ''
  configForm.version = config.version
}

const loadConfig = async () => {
  if (!hasConfigQueryPermission.value && !hasManagePermission.value) return

  configLoading.value = true

  try {
    const res = await getDispatchConfig()
    currentConfig.value = res.data || null
    if (currentConfig.value) fillConfigForm(currentConfig.value)
  } catch (error) {
    showFriendlyError(error)
  } finally {
    configLoading.value = false
  }
}

const submitConfig = async () => {
  if (!hasConfigUpdatePermission.value && !hasManagePermission.value) {
    ElMessage.error('无修改派单配置权限')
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
    await updateDispatchConfig({
      requestId: generateRequestId('dispatch-config'),
      enabled: Number(configForm.enabled),
      autoDispatchEnabled: Number(configForm.autoDispatchEnabled),
      recommendEnabled: Number(configForm.recommendEnabled),
      maxCandidateCount: Number(configForm.maxCandidateCount),
      maxDispatchDistanceMeters: Number(configForm.maxDispatchDistanceMeters),
      dispatchTimeoutSeconds: Number(configForm.dispatchTimeoutSeconds),
      recommendCacheSeconds: Number(configForm.recommendCacheSeconds),
      distanceWeight: Number(configForm.distanceWeight).toFixed(4),
      ratingWeight: Number(configForm.ratingWeight).toFixed(4),
      creditWeight: Number(configForm.creditWeight).toFixed(4),
      activityWeight: Number(configForm.activityWeight).toFixed(4),
      modelMode: configForm.modelMode,
      activeModelVersion: configForm.activeModelVersion.trim(),
      version: Number(configForm.version)
    })
    ElMessage.success('派单配置保存成功')
    await loadConfig()
  } catch (error) {
    showFriendlyError(error)
    await loadConfig()
  } finally {
    configSubmitting.value = false
  }
}

const validateOperationOrderId = () => {
  if (!operationForm.orderId || Number(operationForm.orderId) <= 0) {
    ElMessage.warning('请输入有效订单 ID')
    return false
  }
  return true
}

const calculateCandidates = async () => {
  if (!hasCandidatePermission.value && !hasManagePermission.value) {
    ElMessage.error('无计算候选跑腿员权限')
    return
  }

  if (!validateOperationOrderId()) return

  candidateLoading.value = true

  try {
    const res = await getDispatchCandidates(Number(operationForm.orderId), {
      limit: Number(operationForm.limit),
      refresh: Boolean(operationForm.refresh)
    })
    candidateResult.value = res.data || null
    candidateList.value = res.data?.candidates || []
    if (!candidateList.value.length) {
      ElMessage.warning('暂无可用跑腿员，请检查跑腿员状态、距离范围或稍后重试')
    }
  } catch (error) {
    showFriendlyError(error)
  } finally {
    candidateLoading.value = false
  }
}

const openAutoDialog = () => {
  if (!validateOperationOrderId()) return
  autoForm.remark = '后台测试自动派单'
  autoDialogVisible.value = true
}

const submitAutoDispatch = async () => {
  if (!hasAutoPermission.value && !hasManagePermission.value) {
    ElMessage.error('无启动自动派单权限')
    return
  }

  const valid = await autoFormRef.value?.validate()
  if (!valid || !validateOperationOrderId()) return

  await ElMessageBox.confirm('确认启动该订单的自动派单任务吗？', '启动自动派单', {
    type: 'warning',
    confirmButtonText: '确认启动',
    cancelButtonText: '取消'
  })

  autoSubmitting.value = true

  try {
    await startAutoDispatch(Number(operationForm.orderId), {
      requestId: generateRequestId('auto-dispatch'),
      remark: autoForm.remark.trim() || undefined
    })
    ElMessage.success('自动派单任务已提交，请在任务列表查看执行状态')
    autoDialogVisible.value = false
    await loadTasks()
    window.setTimeout(() => {
      loadTasks()
    }, 3000)
  } catch (error) {
    showFriendlyError(error)
  } finally {
    autoSubmitting.value = false
  }
}

const openManualDialog = (candidate: DispatchTaskCandidateVO) => {
  if (!validateOperationOrderId()) return
  selectedCandidate.value = candidate
  manualForm.assignReason = '后台人工派单'
  manualDialogVisible.value = true
}

const submitManualAssign = async () => {
  if (!hasManualAssignPermission.value && !hasManagePermission.value) {
    ElMessage.error('无人工派单权限')
    return
  }

  const valid = await manualFormRef.value?.validate()
  if (!valid || !validateOperationOrderId() || !selectedCandidate.value?.runnerId) return

  await ElMessageBox.confirm(
    `确认将订单 ${operationForm.orderId} 分派给跑腿员 ${selectedCandidate.value.runnerName || selectedCandidate.value.runnerId} 吗？`,
    '人工派单确认',
    {
      type: 'warning',
      confirmButtonText: '确认分派',
      cancelButtonText: '取消'
    }
  )

  manualSubmitting.value = true

  try {
    await manualAssign(Number(operationForm.orderId), {
      requestId: generateRequestId('manual-assign'),
      runnerId: Number(selectedCandidate.value.runnerId),
      assignReason: manualForm.assignReason.trim() || undefined
    })
    ElMessage.success('人工派单成功')
    manualDialogVisible.value = false
    await Promise.all([calculateCandidates(), loadTasks()])
  } catch (error) {
    showFriendlyError(error)
    await loadTasks()
  } finally {
    manualSubmitting.value = false
  }
}

const buildTaskQuery = (): DispatchTaskPageQueryDTO => {
  return {
    pageNo: taskQuery.pageNo,
    pageSize: taskQuery.pageSize,
    taskNo: taskQuery.taskNo || undefined,
    orderNo: taskQuery.orderNo || undefined,
    orderId: taskQuery.orderId || undefined,
    dispatchType: taskQuery.dispatchType || undefined,
    taskStatus: taskQuery.taskStatus,
    selectedRunnerId: taskQuery.selectedRunnerId || undefined,
    beginTime: taskQuery.beginTime,
    endTime: taskQuery.endTime
  }
}

const syncTaskRange = () => {
  if (Array.isArray(taskTimeRange.value) && taskTimeRange.value.length === 2) {
    taskQuery.beginTime = taskTimeRange.value[0]
    taskQuery.endTime = taskTimeRange.value[1]
  } else {
    taskQuery.beginTime = undefined
    taskQuery.endTime = undefined
  }
}

const loadTasks = async () => {
  if (!hasTaskQueryPermission.value && !hasManagePermission.value) return

  syncTaskRange()
  taskLoading.value = true

  try {
    const res = await getDispatchTasks(buildTaskQuery())
    taskList.value = res.data?.records || []
    taskTotal.value = res.data?.total || 0
  } finally {
    taskLoading.value = false
  }
}

const searchTasks = () => {
  taskQuery.pageNo = 1
  loadTasks()
}

const resetTaskQuery = () => {
  taskQuery.pageNo = 1
  taskQuery.pageSize = 10
  taskQuery.taskNo = ''
  taskQuery.orderNo = ''
  taskQuery.orderId = undefined
  taskQuery.dispatchType = undefined
  taskQuery.taskStatus = undefined
  taskQuery.selectedRunnerId = undefined
  taskTimeRange.value = []
  taskQuery.beginTime = undefined
  taskQuery.endTime = undefined
  loadTasks()
}

const handleTaskSizeChange = (size: number) => {
  taskQuery.pageSize = size
  taskQuery.pageNo = 1
  loadTasks()
}

const handleTaskPageChange = (page: number) => {
  taskQuery.pageNo = page
  loadTasks()
}

const openTaskDetail = async (taskId?: number) => {
  if (!taskId) return

  taskDetailVisible.value = true
  taskDetailLoading.value = true

  try {
    const res = await getDispatchTaskDetail(taskId)
    taskDetail.value = res.data || null
  } finally {
    taskDetailLoading.value = false
  }
}

const openRetryDialog = (task: DispatchTaskVO) => {
  selectedTask.value = task
  retryForm.retryReason = '后台重试失败派单任务'
  retryDialogVisible.value = true
}

const submitRetry = async () => {
  if (!hasTaskRetryPermission.value && !hasManagePermission.value) {
    ElMessage.error('无重试派单任务权限')
    return
  }

  const valid = await retryFormRef.value?.validate()
  if (!valid || !selectedTask.value?.id) return

  if (selectedTask.value.taskStatus !== 3) {
    ElMessage.warning('只有失败任务可以重试')
    return
  }

  await ElMessageBox.confirm('确认重试该失败派单任务吗？', '重试派单任务', {
    type: 'warning',
    confirmButtonText: '确认重试',
    cancelButtonText: '取消'
  })

  retrySubmitting.value = true

  try {
    await retryDispatchTask(Number(selectedTask.value.id), {
      requestId: generateRequestId('dispatch-retry'),
      retryReason: retryForm.retryReason.trim() || undefined
    })
    ElMessage.success('派单任务已提交重试')
    retryDialogVisible.value = false
    await loadTasks()
    if (taskDetailVisible.value && selectedTask.value.id) {
      await openTaskDetail(selectedTask.value.id)
    }
  } catch (error) {
    showFriendlyError(error)
  } finally {
    retrySubmitting.value = false
  }
}

onMounted(() => {
  loadConfig()
  loadTasks()
})
</script>

<template>
  <ContentWrap>
    <template v-if="hasAnyPermission">
      <ElTabs>
        <ElTabPane label="派单配置">
          <ElCard shadow="never" v-loading="configLoading">
            <template #header>
              <div class="dispatch-card-header">
                <span>智能派单配置</span>
                <div>
                  <ElButton :loading="configLoading" @click="loadConfig">刷新配置</ElButton>
                  <ElButton
                    v-if="hasConfigUpdatePermission || hasManagePermission"
                    type="primary"
                    :loading="configSubmitting"
                    @click="submitConfig"
                  >
                    保存配置
                  </ElButton>
                </div>
              </div>
            </template>

            <ElAlert
              v-if="weightWarning"
              type="warning"
              :closable="false"
              class="mb-16px"
              :title="`当前权重总和为 ${weightTotalText}，建议四项权重合计为 1.0000`"
            />

            <ElForm
              ref="configFormRef"
              :model="configForm"
              :rules="configRules"
              label-width="150px"
              class="dispatch-form"
            >
              <ElRow :gutter="16">
                <ElCol :span="8">
                  <ElFormItem label="智能派单总开关" prop="enabled">
                    <ElSwitch v-model="configForm.enabled" :active-value="1" :inactive-value="0" />
                  </ElFormItem>
                </ElCol>
                <ElCol :span="8">
                  <ElFormItem label="自动派单开关" prop="autoDispatchEnabled">
                    <ElSwitch
                      v-model="configForm.autoDispatchEnabled"
                      :active-value="1"
                      :inactive-value="0"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :span="8">
                  <ElFormItem label="订单推荐开关" prop="recommendEnabled">
                    <ElSwitch
                      v-model="configForm.recommendEnabled"
                      :active-value="1"
                      :inactive-value="0"
                    />
                  </ElFormItem>
                </ElCol>
              </ElRow>

              <ElRow :gutter="16">
                <ElCol :span="8">
                  <ElFormItem label="最大候选人数" prop="maxCandidateCount">
                    <ElInputNumber v-model="configForm.maxCandidateCount" :min="1" :max="100" />
                  </ElFormItem>
                </ElCol>
                <ElCol :span="8">
                  <ElFormItem label="最大派单距离" prop="maxDispatchDistanceMeters">
                    <ElInputNumber
                      v-model="configForm.maxDispatchDistanceMeters"
                      :min="100"
                      :max="20000"
                      :step="100"
                    />
                    <span class="form-unit">米</span>
                  </ElFormItem>
                </ElCol>
                <ElCol :span="8">
                  <ElFormItem label="派单超时时间" prop="dispatchTimeoutSeconds">
                    <ElInputNumber
                      v-model="configForm.dispatchTimeoutSeconds"
                      :min="10"
                      :max="3600"
                    />
                    <span class="form-unit">秒</span>
                  </ElFormItem>
                </ElCol>
              </ElRow>

              <ElRow :gutter="16">
                <ElCol :span="8">
                  <ElFormItem label="推荐缓存时间" prop="recommendCacheSeconds">
                    <ElInputNumber
                      v-model="configForm.recommendCacheSeconds"
                      :min="10"
                      :max="3600"
                    />
                    <span class="form-unit">秒</span>
                  </ElFormItem>
                </ElCol>
                <ElCol :span="8">
                  <ElFormItem label="模型模式" prop="modelMode">
                    <ElSelect v-model="configForm.modelMode" class="w-100%">
                      <ElOption
                        v-for="item in DISPATCH_MODEL_MODE_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :span="8">
                  <ElFormItem label="当前模型版本" prop="activeModelVersion">
                    <ElInput v-model="configForm.activeModelVersion" maxlength="64" />
                  </ElFormItem>
                </ElCol>
              </ElRow>

              <ElRow :gutter="16">
                <ElCol :span="6">
                  <ElFormItem label="距离权重" prop="distanceWeight">
                    <ElInputNumber
                      v-model="configForm.distanceWeight"
                      :min="0"
                      :precision="4"
                      :step="0.05"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :span="6">
                  <ElFormItem label="评分权重" prop="ratingWeight">
                    <ElInputNumber
                      v-model="configForm.ratingWeight"
                      :min="0"
                      :precision="4"
                      :step="0.05"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :span="6">
                  <ElFormItem label="信用权重" prop="creditWeight">
                    <ElInputNumber
                      v-model="configForm.creditWeight"
                      :min="0"
                      :precision="4"
                      :step="0.05"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :span="6">
                  <ElFormItem label="活跃权重" prop="activityWeight">
                    <ElInputNumber
                      v-model="configForm.activityWeight"
                      :min="0"
                      :precision="4"
                      :step="0.05"
                    />
                  </ElFormItem>
                </ElCol>
              </ElRow>
            </ElForm>

            <ElDescriptions :column="4" border class="mt-16px" v-if="currentConfig">
              <ElDescriptionsItem label="总开关">
                <ElTag :type="getDispatchSwitchTagType(currentConfig.enabled)">
                  {{ getDispatchSwitchText(currentConfig.enabled, currentConfig.enabledName) }}
                </ElTag>
              </ElDescriptionsItem>
              <ElDescriptionsItem label="自动派单">
                <ElTag :type="getDispatchSwitchTagType(currentConfig.autoDispatchEnabled)">
                  {{
                    getDispatchSwitchText(
                      currentConfig.autoDispatchEnabled,
                      currentConfig.autoDispatchEnabledName
                    )
                  }}
                </ElTag>
              </ElDescriptionsItem>
              <ElDescriptionsItem label="订单推荐">
                <ElTag :type="getDispatchSwitchTagType(currentConfig.recommendEnabled)">
                  {{
                    getDispatchSwitchText(
                      currentConfig.recommendEnabled,
                      currentConfig.recommendEnabledName
                    )
                  }}
                </ElTag>
              </ElDescriptionsItem>
              <ElDescriptionsItem label="模型模式">
                {{ getDispatchModelModeText(currentConfig.modelMode, currentConfig.modelModeName) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="版本号">
                {{ formatNullableText(currentConfig.version) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="更新时间">
                {{ formatTime(currentConfig.updateTime) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="学校/校区">
                {{ formatNullableText(currentConfig.schoolId) }} /
                {{ formatNullableText(currentConfig.campusId) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="创建时间">
                {{ formatTime(currentConfig.createTime) }}
              </ElDescriptionsItem>
            </ElDescriptions>
          </ElCard>
        </ElTabPane>

        <ElTabPane label="订单派单操作">
          <ElCard shadow="never">
            <ElForm :model="operationForm" :rules="operationRules" inline label-width="100px">
              <ElFormItem label="订单ID" prop="orderId">
                <ElInputNumber v-model="operationForm.orderId" :min="1" :precision="0" />
              </ElFormItem>
              <ElFormItem label="候选人数" prop="limit">
                <ElInputNumber v-model="operationForm.limit" :min="1" :max="100" />
              </ElFormItem>
              <ElFormItem label="强制刷新">
                <ElSwitch v-model="operationForm.refresh" />
              </ElFormItem>
              <ElFormItem>
                <ElButton
                  v-if="hasCandidatePermission || hasManagePermission"
                  type="primary"
                  :loading="candidateLoading"
                  @click="calculateCandidates"
                >
                  计算候选跑腿员
                </ElButton>
                <ElButton
                  v-if="hasAutoPermission || hasManagePermission"
                  type="warning"
                  :loading="autoSubmitting"
                  @click="openAutoDialog"
                >
                  启动自动派单
                </ElButton>
              </ElFormItem>
            </ElForm>

            <ElAlert
              v-if="candidateResult"
              class="mb-16px"
              type="info"
              :closable="false"
              :title="`订单 ${candidateResult.orderNo || candidateResult.orderId || '-'}，候选 ${candidateResult.total || 0} 人，${candidateResult.fromCache ? '来自缓存' : '实时计算'}`"
            />

            <ElTable :data="candidateList" v-loading="candidateLoading" border>
              <ElTableColumn type="index" label="排名" width="70" />
              <ElTableColumn prop="runnerId" label="跑腿员ID" width="110" />
              <ElTableColumn prop="runnerName" label="跑腿员姓名" min-width="130" />
              <ElTableColumn prop="runnerPhone" label="手机号" min-width="140" />
              <ElTableColumn label="距离" width="120">
                <template #default="{ row }">{{ formatDistance(row.distanceMeters) }}</template>
              </ElTableColumn>
              <ElTableColumn label="距离分" width="100">
                <template #default="{ row }">{{ formatNumber(row.distanceScore, 2) }}</template>
              </ElTableColumn>
              <ElTableColumn label="评分分" width="100">
                <template #default="{ row }">{{ formatNumber(row.ratingScore, 2) }}</template>
              </ElTableColumn>
              <ElTableColumn label="信用分" width="100">
                <template #default="{ row }">{{ formatNumber(row.creditScore, 2) }}</template>
              </ElTableColumn>
              <ElTableColumn label="活跃分" width="100">
                <template #default="{ row }">{{ formatNumber(row.activityScore, 2) }}</template>
              </ElTableColumn>
              <ElTableColumn label="综合分" width="100">
                <template #default="{ row }">{{ formatNumber(row.totalScore, 2) }}</template>
              </ElTableColumn>
              <ElTableColumn label="状态" width="100">
                <template #default="{ row }">
                  <ElTag :type="getDispatchCandidateStatusTagType(row.candidateStatus)">
                    {{
                      getDispatchCandidateStatusText(row.candidateStatus, row.candidateStatusName)
                    }}
                  </ElTag>
                </template>
              </ElTableColumn>
              <ElTableColumn label="操作" width="120" fixed="right">
                <template #default="{ row }">
                  <ElButton
                    v-if="hasManualAssignPermission || hasManagePermission"
                    link
                    type="primary"
                    :disabled="manualSubmitting"
                    @click="openManualDialog(row)"
                  >
                    人工分派
                  </ElButton>
                </template>
              </ElTableColumn>
            </ElTable>
          </ElCard>
        </ElTabPane>

        <ElTabPane label="派单任务列表">
          <ElCard shadow="never">
            <ElForm :model="taskQuery" inline label-width="90px">
              <ElFormItem label="任务编号">
                <ElInput v-model="taskQuery.taskNo" clearable placeholder="taskNo" />
              </ElFormItem>
              <ElFormItem label="订单编号">
                <ElInput v-model="taskQuery.orderNo" clearable placeholder="orderNo" />
              </ElFormItem>
              <ElFormItem label="订单ID">
                <ElInputNumber v-model="taskQuery.orderId" :min="1" :precision="0" />
              </ElFormItem>
              <ElFormItem label="派单类型">
                <ElSelect v-model="taskQuery.dispatchType" clearable class="w-150px">
                  <ElOption
                    v-for="item in DISPATCH_TYPE_OPTIONS"
                    :key="item.value"
                    :label="item.label"
                    :value="item.value"
                  />
                </ElSelect>
              </ElFormItem>
              <ElFormItem label="任务状态">
                <ElSelect v-model="taskQuery.taskStatus" clearable class="w-140px">
                  <ElOption
                    v-for="item in DISPATCH_TASK_STATUS_OPTIONS"
                    :key="item.value"
                    :label="item.label"
                    :value="item.value"
                  />
                </ElSelect>
              </ElFormItem>
              <ElFormItem label="跑腿员ID">
                <ElInputNumber v-model="taskQuery.selectedRunnerId" :min="1" :precision="0" />
              </ElFormItem>
              <ElFormItem label="创建时间">
                <ElDatePicker
                  v-model="taskTimeRange"
                  type="datetimerange"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  start-placeholder="开始时间"
                  end-placeholder="结束时间"
                />
              </ElFormItem>
              <ElFormItem>
                <ElButton type="primary" :loading="taskLoading" @click="searchTasks">查询</ElButton>
                <ElButton @click="resetTaskQuery">重置</ElButton>
                <ElButton :loading="taskLoading" @click="loadTasks">刷新</ElButton>
              </ElFormItem>
            </ElForm>

            <ElTable :data="taskList" v-loading="taskLoading" border>
              <ElTableColumn prop="id" label="任务ID" width="90" />
              <ElTableColumn prop="taskNo" label="任务编号" min-width="180" />
              <ElTableColumn prop="orderId" label="订单ID" width="100" />
              <ElTableColumn prop="orderNo" label="订单编号" min-width="160" />
              <ElTableColumn label="派单类型" width="110">
                <template #default="{ row }">
                  {{ getDispatchTypeText(row.dispatchType, row.dispatchTypeName) }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="triggerSourceName" label="触发来源" width="110" />
              <ElTableColumn label="任务状态" width="110">
                <template #default="{ row }">
                  <ElTag :type="getDispatchTaskStatusTagType(row.taskStatus)">
                    {{ getDispatchTaskStatusText(row.taskStatus, row.taskStatusName) }}
                  </ElTag>
                </template>
              </ElTableColumn>
              <ElTableColumn label="选中跑腿员" min-width="150">
                <template #default="{ row }">
                  {{ row.selectedRunnerName || '-' }}
                  <span v-if="row.selectedRunnerId"> / {{ row.selectedRunnerId }}</span>
                </template>
              </ElTableColumn>
              <ElTableColumn label="选中分数" width="110">
                <template #default="{ row }">{{ formatNumber(row.selectedScore, 2) }}</template>
              </ElTableColumn>
              <ElTableColumn prop="candidateCount" label="候选人数" width="100" />
              <ElTableColumn label="失败原因" min-width="180" show-overflow-tooltip>
                <template #default="{ row }">{{ row.failReason || '-' }}</template>
              </ElTableColumn>
              <ElTableColumn label="开始时间" min-width="165">
                <template #default="{ row }">{{ formatTime(row.startedAt) }}</template>
              </ElTableColumn>
              <ElTableColumn label="完成时间" min-width="165">
                <template #default="{ row }">{{ formatTime(row.finishedAt) }}</template>
              </ElTableColumn>
              <ElTableColumn label="创建时间" min-width="165">
                <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
              </ElTableColumn>
              <ElTableColumn label="操作" width="140" fixed="right">
                <template #default="{ row }">
                  <ElButton link type="primary" @click="openTaskDetail(row.id)">详情</ElButton>
                  <ElButton
                    v-if="row.taskStatus === 3 && (hasTaskRetryPermission || hasManagePermission)"
                    link
                    type="danger"
                    :disabled="retrySubmitting"
                    @click="openRetryDialog(row)"
                  >
                    重试
                  </ElButton>
                </template>
              </ElTableColumn>
            </ElTable>

            <div class="dispatch-pagination">
              <ElPagination
                v-model:current-page="taskQuery.pageNo"
                v-model:page-size="taskQuery.pageSize"
                :page-sizes="[10, 20, 50, 100]"
                layout="total, sizes, prev, pager, next, jumper"
                :total="taskTotal"
                @size-change="handleTaskSizeChange"
                @current-change="handleTaskPageChange"
              />
            </div>
          </ElCard>
        </ElTabPane>
      </ElTabs>
    </template>

    <ElEmpty v-else description="暂无智能派单管理权限" />

    <ElDialog v-model="autoDialogVisible" title="启动自动派单" width="520px">
      <ElForm ref="autoFormRef" :model="autoForm" :rules="autoRules" label-width="90px">
        <ElAlert
          type="warning"
          :closable="false"
          class="mb-16px"
          :title="`即将为订单 ${operationForm.orderId || '-'} 启动自动派单任务`"
        />
        <ElFormItem label="备注" prop="remark">
          <ElInput v-model="autoForm.remark" type="textarea" maxlength="255" show-word-limit />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="autoDialogVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="autoSubmitting" @click="submitAutoDispatch">
          确认启动
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog v-model="manualDialogVisible" title="人工派单确认" width="560px">
      <ElDescriptions :column="2" border class="mb-16px">
        <ElDescriptionsItem label="订单ID">{{ operationForm.orderId || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="跑腿员ID">
          {{ selectedCandidate?.runnerId || '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="跑腿员姓名">
          {{ selectedCandidate?.runnerName || '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="综合分">
          {{ formatNumber(selectedCandidate?.totalScore, 2) }}
        </ElDescriptionsItem>
      </ElDescriptions>
      <ElForm ref="manualFormRef" :model="manualForm" :rules="manualRules" label-width="90px">
        <ElFormItem label="分派原因" prop="assignReason">
          <ElInput
            v-model="manualForm.assignReason"
            type="textarea"
            maxlength="255"
            show-word-limit
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="manualDialogVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="manualSubmitting" @click="submitManualAssign">
          确认分派
        </ElButton>
      </template>
    </ElDialog>

    <ElDrawer v-model="taskDetailVisible" title="派单任务详情" size="70%">
      <div v-loading="taskDetailLoading">
        <ElDescriptions v-if="taskDetail?.task" :column="3" border>
          <ElDescriptionsItem label="任务编号">{{ taskDetail.task.taskNo }}</ElDescriptionsItem>
          <ElDescriptionsItem label="订单编号">{{ taskDetail.task.orderNo }}</ElDescriptionsItem>
          <ElDescriptionsItem label="派单类型">
            {{
              getDispatchTypeText(taskDetail.task.dispatchType, taskDetail.task.dispatchTypeName)
            }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="任务状态">
            <ElTag :type="getDispatchTaskStatusTagType(taskDetail.task.taskStatus)">
              {{
                getDispatchTaskStatusText(
                  taskDetail.task.taskStatus,
                  taskDetail.task.taskStatusName
                )
              }}
            </ElTag>
          </ElDescriptionsItem>
          <ElDescriptionsItem label="触发来源">
            {{ taskDetail.task.triggerSourceName || taskDetail.task.triggerSource || '-' }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="选中跑腿员">
            {{ taskDetail.task.selectedRunnerName || '-' }}
            <span v-if="taskDetail.task.selectedRunnerId">
              / {{ taskDetail.task.selectedRunnerId }}
            </span>
          </ElDescriptionsItem>
          <ElDescriptionsItem label="候选人数">
            {{ formatNullableText(taskDetail.task.candidateCount) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="选中分数">
            {{ formatNumber(taskDetail.task.selectedScore, 2) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="失败原因">
            {{ taskDetail.task.failReason || '-' }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="开始时间">
            {{ formatTime(taskDetail.task.startedAt) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="完成时间">
            {{ formatTime(taskDetail.task.finishedAt) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="版本号">
            {{ formatNullableText(taskDetail.task.version) }}
          </ElDescriptionsItem>
        </ElDescriptions>

        <ElDivider content-position="left">候选跑腿员</ElDivider>
        <ElTable :data="taskDetail?.candidates || []" border>
          <ElTableColumn type="index" label="排名" width="70" />
          <ElTableColumn prop="runnerId" label="跑腿员ID" width="110" />
          <ElTableColumn prop="runnerName" label="跑腿员姓名" min-width="130" />
          <ElTableColumn label="距离" width="120">
            <template #default="{ row }">{{ formatDistance(row.distanceMeters) }}</template>
          </ElTableColumn>
          <ElTableColumn label="综合分" width="100">
            <template #default="{ row }">{{ formatNumber(row.totalScore, 2) }}</template>
          </ElTableColumn>
          <ElTableColumn label="状态" width="100">
            <template #default="{ row }">
              <ElTag :type="getDispatchCandidateStatusTagType(row.candidateStatus)">
                {{ getDispatchCandidateStatusText(row.candidateStatus, row.candidateStatusName) }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn label="评分明细" min-width="260">
            <template #default="{ row }">
              <pre class="score-json">{{ parseScoreDetail(row.scoreDetailJson) }}</pre>
            </template>
          </ElTableColumn>
          <ElTableColumn label="创建时间" min-width="165">
            <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
          </ElTableColumn>
        </ElTable>
      </div>
    </ElDrawer>

    <ElDialog v-model="retryDialogVisible" title="重试失败派单任务" width="520px">
      <ElAlert
        type="warning"
        :closable="false"
        class="mb-16px"
        :title="`仅失败任务允许重试，当前任务：${selectedTask?.taskNo || '-'}`"
      />
      <ElForm ref="retryFormRef" :model="retryForm" :rules="retryRules" label-width="90px">
        <ElFormItem label="重试原因" prop="retryReason">
          <ElInput
            v-model="retryForm.retryReason"
            type="textarea"
            maxlength="255"
            show-word-limit
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="retryDialogVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="retrySubmitting" @click="submitRetry">
          确认重试
        </ElButton>
      </template>
    </ElDialog>
  </ContentWrap>
</template>

<style scoped>
.dispatch-card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.dispatch-form :deep(.el-input-number) {
  width: 100%;
}

.form-unit {
  margin-left: 8px;
  color: var(--el-text-color-secondary);
}

.dispatch-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.score-json {
  max-height: 160px;
  margin: 0;
  overflow: auto;
  color: var(--el-text-color-regular);
  font-size: 12px;
  white-space: pre-wrap;
}
</style>
