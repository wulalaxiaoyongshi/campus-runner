<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  cancelOrderTimeoutTask,
  compensationScanOrderTimeoutTasks,
  getOrderTimeoutTaskDetail,
  listOrderTimeoutRules,
  pageOrderTimeoutTasks,
  retryOrderTimeoutTask,
  updateOrderTimeoutRule
} from '@/api/adminOrderTimeout'
import type {
  OrderTimeoutRuleVO,
  OrderTimeoutTaskDetailVO,
  OrderTimeoutTaskPageQueryParams,
  OrderTimeoutTaskPageVO,
  TimeoutCompensationScanResultVO
} from '@/api/adminOrderTimeout/types'
import {
  ORDER_TIMEOUT_ACTION_OPTIONS,
  ORDER_TIMEOUT_RULE_STATUS_OPTIONS,
  ORDER_TIMEOUT_TASK_STATUS_OPTIONS,
  canCancelTimeoutTask,
  canRetryTimeoutTask,
  formatNullableText,
  getOutboxStatusTagType,
  getOutboxStatusText,
  getRuleStatusTagType,
  getRuleStatusText,
  getTaskStatusTagType,
  getTaskStatusText,
  getTimeoutActionText
} from '@/constants/adminOrderTimeout'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const ruleLoading = ref(false)
const taskLoading = ref(false)
const detailLoading = ref(false)
const ruleList = ref<OrderTimeoutRuleVO[]>([])
const taskList = ref<OrderTimeoutTaskPageVO[]>([])
const total = ref(0)
const timeoutTimeRange = ref<[string, string] | []>([])

const detailVisible = ref(false)
const currentDetail = ref<OrderTimeoutTaskDetailVO | null>(null)

const ruleDialogVisible = ref(false)
const ruleSubmitting = ref(false)
const currentRule = ref<OrderTimeoutRuleVO | null>(null)
const ruleFormRef = ref<FormInstance>()

const scanDialogVisible = ref(false)
const scanSubmitting = ref(false)
const scanTimeRange = ref<[string, string] | []>([])
const scanResult = ref<TimeoutCompensationScanResultVO | null>(null)
const scanFormRef = ref<FormInstance>()

const retryDialogVisible = ref(false)
const retrySubmitting = ref(false)
const retryFormRef = ref<FormInstance>()

const cancelDialogVisible = ref(false)
const cancelSubmitting = ref(false)
const cancelFormRef = ref<FormInstance>()
const currentTask = ref<OrderTimeoutTaskPageVO | OrderTimeoutTaskDetailVO | null>(null)

const queryParams = reactive<OrderTimeoutTaskPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  taskNo: '',
  ruleCode: '',
  orderNo: '',
  userId: undefined,
  taskStatus: undefined,
  timeoutAction: undefined,
  onlyUnfinished: undefined,
  beginTime: undefined,
  endTime: undefined
})

const ruleForm = reactive({
  requestId: '',
  timeoutMinutes: 1,
  timeoutAction: 1,
  ruleStatus: 1,
  maxRetryCount: 5,
  mqTopic: '',
  mqTag: '',
  remark: ''
})

const scanForm = reactive({
  requestId: '',
  beginTime: '',
  endTime: '',
  limit: 100,
  remark: ''
})

const retryForm = reactive({
  requestId: '',
  remark: ''
})

const cancelForm = reactive({
  requestId: '',
  cancelReason: ''
})

const ruleRules: FormRules = {
  timeoutMinutes: [
    { required: true, message: '请输入超时时间', trigger: 'blur' },
    { type: 'number', min: 1, max: 1440, message: '超时时间范围为 1-1440 分钟', trigger: 'blur' }
  ],
  timeoutAction: [{ required: true, message: '请选择超时动作', trigger: 'change' }],
  ruleStatus: [{ required: true, message: '请选择规则状态', trigger: 'change' }],
  maxRetryCount: [
    { required: true, message: '请输入最大重试次数', trigger: 'blur' },
    { type: 'number', min: 0, max: 20, message: '最大重试次数范围为 0-20', trigger: 'blur' }
  ],
  mqTopic: [{ max: 128, message: 'Topic 最多 128 个字符', trigger: 'blur' }],
  mqTag: [{ max: 128, message: 'Tag 最多 128 个字符', trigger: 'blur' }],
  remark: [{ max: 255, message: '备注最多 255 个字符', trigger: 'blur' }]
}

const scanRules: FormRules = {
  limit: [{ type: 'number', min: 1, max: 500, message: '扫描上限范围为 1-500', trigger: 'blur' }],
  remark: [{ max: 500, message: '备注最多 500 个字符', trigger: 'blur' }]
}

const retryRules: FormRules = {
  remark: [{ max: 500, message: '重试备注最多 500 个字符', trigger: 'blur' }]
}

const cancelRules: FormRules = {
  cancelReason: [
    { required: true, message: '请输入取消原因', trigger: 'blur' },
    { max: 500, message: '取消原因最多 500 个字符', trigger: 'blur' }
  ]
}

const hasRuleQueryPermission = computed(() => hasPermission('order-timeout:rule:query'))
const hasRuleUpdatePermission = computed(() => hasPermission('order-timeout:rule:update'))
const hasTaskQueryPermission = computed(() => hasPermission('order-timeout:task:query'))
const hasTaskScanPermission = computed(() => hasPermission('order-timeout:task:scan'))
const hasTaskRetryPermission = computed(() => hasPermission('order-timeout:task:retry'))
const hasTaskCancelPermission = computed(() => hasPermission('order-timeout:task:cancel'))
const hasAnyPermission = computed(
  () => hasRuleQueryPermission.value || hasTaskQueryPermission.value
)

const detailTitle = computed(() => {
  const taskNo = currentDetail.value?.taskNo || currentTask.value?.taskNo
  return taskNo ? `任务详情 - ${taskNo}` : '任务详情'
})

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const formatRetryCount = (retryCount?: number | null, maxRetryCount?: number | null) => {
  return `${retryCount ?? 0} / ${maxRetryCount ?? 0}`
}

const formatTaskIds = (taskIds?: number[]) => {
  if (!taskIds?.length) {
    return '-'
  }

  return taskIds.join('、')
}

// 每个弹窗独立保存 requestId；失败重试复用，成功或主动关闭清除。
const generateRequestId = (prefix: string) => {
  return `${prefix}-${createRequestId()}`
}

const clearRuleRequestId = () => {
  if (ruleDialogVisible.value && !ruleSubmitting.value) {
    ruleForm.requestId = ''
  }
}

const clearScanRequestId = () => {
  if (scanDialogVisible.value && !scanSubmitting.value) {
    scanForm.requestId = ''
    scanResult.value = null
  }
}

const clearRetryRequestId = () => {
  if (retryDialogVisible.value && !retrySubmitting.value) {
    retryForm.requestId = ''
  }
}

const clearCancelRequestId = () => {
  if (cancelDialogVisible.value && !cancelSubmitting.value) {
    cancelForm.requestId = ''
  }
}

const syncTimeoutRangeToQuery = () => {
  if (Array.isArray(timeoutTimeRange.value) && timeoutTimeRange.value.length === 2) {
    queryParams.beginTime = timeoutTimeRange.value[0]
    queryParams.endTime = timeoutTimeRange.value[1]
  } else {
    queryParams.beginTime = undefined
    queryParams.endTime = undefined
  }
}

const buildTaskQuery = (): OrderTimeoutTaskPageQueryParams => {
  syncTimeoutRangeToQuery()

  return {
    pageNo: queryParams.pageNo,
    pageSize: queryParams.pageSize,
    taskNo: queryParams.taskNo || undefined,
    ruleCode: queryParams.ruleCode || undefined,
    orderNo: queryParams.orderNo || undefined,
    userId: queryParams.userId,
    taskStatus: queryParams.taskStatus,
    timeoutAction: queryParams.timeoutAction,
    onlyUnfinished: queryParams.onlyUnfinished,
    beginTime: queryParams.beginTime,
    endTime: queryParams.endTime
  }
}

const loadRules = async () => {
  if (!hasRuleQueryPermission.value) {
    return
  }

  ruleLoading.value = true

  try {
    const res = await listOrderTimeoutRules()
    ruleList.value = res.data || []
  } finally {
    ruleLoading.value = false
  }
}

const loadTasks = async () => {
  if (!hasTaskQueryPermission.value) {
    return
  }

  taskLoading.value = true

  try {
    const res = await pageOrderTimeoutTasks(buildTaskQuery())
    taskList.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    taskLoading.value = false
  }
}

const loadPageData = async () => {
  await Promise.all([loadRules(), loadTasks()])
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadTasks()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.taskNo = ''
  queryParams.ruleCode = ''
  queryParams.orderNo = ''
  queryParams.userId = undefined
  queryParams.taskStatus = undefined
  queryParams.timeoutAction = undefined
  queryParams.onlyUnfinished = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  timeoutTimeRange.value = []
  loadTasks()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadTasks()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadTasks()
}

const loadTaskDetail = async (taskId: number) => {
  detailLoading.value = true

  try {
    const res = await getOrderTimeoutTaskDetail(taskId)
    currentDetail.value = res.data || null
  } finally {
    detailLoading.value = false
  }
}

const openDetail = async (row: OrderTimeoutTaskPageVO) => {
  if (!hasTaskQueryPermission.value) {
    ElMessage.error('无任务详情权限')
    return
  }

  currentTask.value = row
  currentDetail.value = null
  detailVisible.value = true
  await loadTaskDetail(row.taskId)
}

const refreshDetail = async () => {
  const taskId = currentDetail.value?.taskId || currentTask.value?.taskId

  if (taskId) {
    await loadTaskDetail(taskId)
  }
}

const refreshAfterTaskOperation = async () => {
  await loadTasks()

  if (detailVisible.value) {
    await refreshDetail()
  }
}

const openRuleDialog = (row: OrderTimeoutRuleVO) => {
  currentRule.value = row
  ruleForm.requestId = generateRequestId('rule')
  ruleForm.timeoutMinutes = row.timeoutMinutes ?? 1
  ruleForm.timeoutAction = row.timeoutAction ?? 1
  ruleForm.ruleStatus = row.ruleStatus ?? 1
  ruleForm.maxRetryCount = row.maxRetryCount ?? 5
  ruleForm.mqTopic = row.mqTopic || ''
  ruleForm.mqTag = row.mqTag || ''
  ruleForm.remark = row.remark || ''
  ruleDialogVisible.value = true
}

const resetRuleForm = () => {
  ruleForm.requestId = ''
  ruleForm.remark = ''
  currentRule.value = null
  ruleFormRef.value?.clearValidate()
}

const submitRule = async () => {
  const valid = await ruleFormRef.value?.validate()

  if (!valid || !currentRule.value?.ruleCode) {
    return
  }

  if (!ruleForm.requestId) {
    ruleForm.requestId = generateRequestId('rule')
  }

  try {
    await ElMessageBox.confirm(
      '保存后新的超时规则会影响后续生成的超时任务，请确认配置正确。',
      '修改规则',
      {
        confirmButtonText: '保存',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch (error) {
    return
  }

  ruleSubmitting.value = true

  try {
    await updateOrderTimeoutRule(currentRule.value.ruleCode, {
      requestId: ruleForm.requestId,
      timeoutMinutes: ruleForm.timeoutMinutes,
      timeoutAction: ruleForm.timeoutAction,
      ruleStatus: ruleForm.ruleStatus,
      maxRetryCount: ruleForm.maxRetryCount,
      mqTopic: ruleForm.mqTopic || undefined,
      mqTag: ruleForm.mqTag || undefined,
      remark: ruleForm.remark || undefined
    })
    ElMessage.success('规则保存成功')
    ruleForm.requestId = ''
    ruleDialogVisible.value = false
    await loadRules()
  } finally {
    ruleSubmitting.value = false
  }
}

const openScanDialog = () => {
  scanForm.requestId = generateRequestId('scan')
  scanForm.beginTime = ''
  scanForm.endTime = ''
  scanForm.limit = 100
  scanForm.remark = ''
  scanTimeRange.value = []
  scanResult.value = null
  scanDialogVisible.value = true
}

const resetScanForm = () => {
  scanForm.requestId = ''
  scanForm.remark = ''
  scanTimeRange.value = []
  scanResult.value = null
  scanFormRef.value?.clearValidate()
}

const syncScanTimeRange = () => {
  if (Array.isArray(scanTimeRange.value) && scanTimeRange.value.length === 2) {
    scanForm.beginTime = scanTimeRange.value[0]
    scanForm.endTime = scanTimeRange.value[1]
  } else {
    scanForm.beginTime = ''
    scanForm.endTime = ''
  }
}

const submitScan = async () => {
  const valid = await scanFormRef.value?.validate()

  if (!valid) {
    return
  }

  syncScanTimeRange()

  if (!scanForm.requestId) {
    scanForm.requestId = generateRequestId('scan')
  }

  try {
    await ElMessageBox.confirm(
      '补偿扫描会重新检查指定窗口内的超时任务并尝试补发消息。',
      '执行补偿扫描',
      {
        confirmButtonText: '开始扫描',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch (error) {
    return
  }

  scanSubmitting.value = true

  try {
    const res = await compensationScanOrderTimeoutTasks({
      requestId: scanForm.requestId,
      beginTime: scanForm.beginTime || undefined,
      endTime: scanForm.endTime || undefined,
      limit: scanForm.limit,
      remark: scanForm.remark || undefined
    })
    scanResult.value = res.data || null
    ElMessage.success(res.data?.message || '补偿扫描完成')
    scanForm.requestId = ''
    await loadTasks()
  } finally {
    scanSubmitting.value = false
  }
}

const openRetryDialog = (row: OrderTimeoutTaskPageVO | OrderTimeoutTaskDetailVO) => {
  if (!hasTaskRetryPermission.value || !canRetryTimeoutTask(row.taskStatus)) {
    ElMessage.warning('当前任务状态不允许重试')
    return
  }

  currentTask.value = row
  retryForm.requestId = generateRequestId('retry')
  retryForm.remark = ''
  retryDialogVisible.value = true
}

const resetRetryForm = () => {
  retryForm.requestId = ''
  retryForm.remark = ''
  retryFormRef.value?.clearValidate()
}

const submitRetry = async () => {
  const valid = await retryFormRef.value?.validate()

  if (!valid || !currentTask.value?.taskId) {
    return
  }

  if (!retryForm.requestId) {
    retryForm.requestId = generateRequestId('retry')
  }

  try {
    await ElMessageBox.confirm(
      '将重新发布或处理该失败任务，请确认当前业务状态允许重试。',
      '重试超时任务',
      {
        confirmButtonText: '确认重试',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch (error) {
    return
  }

  retrySubmitting.value = true

  try {
    const res = await retryOrderTimeoutTask(currentTask.value.taskId, {
      requestId: retryForm.requestId,
      remark: retryForm.remark || undefined
    })
    ElMessage.success(res.data?.message || '任务重试成功')
    retryForm.requestId = ''
    retryDialogVisible.value = false
    await refreshAfterTaskOperation()
  } finally {
    retrySubmitting.value = false
  }
}

const openCancelDialog = (row: OrderTimeoutTaskPageVO | OrderTimeoutTaskDetailVO) => {
  if (!hasTaskCancelPermission.value || !canCancelTimeoutTask(row.taskStatus)) {
    ElMessage.warning('当前任务状态不允许取消')
    return
  }

  currentTask.value = row
  cancelForm.requestId = generateRequestId('cancel')
  cancelForm.cancelReason = ''
  cancelDialogVisible.value = true
}

const resetCancelForm = () => {
  cancelForm.requestId = ''
  cancelForm.cancelReason = ''
  cancelFormRef.value?.clearValidate()
}

const submitCancel = async () => {
  const valid = await cancelFormRef.value?.validate()

  if (!valid || !currentTask.value?.taskId) {
    return
  }

  if (!cancelForm.requestId) {
    cancelForm.requestId = generateRequestId('cancel')
  }

  try {
    await ElMessageBox.confirm(
      '取消后该超时任务不会继续自动处理，请确认订单当前状态无需超时动作。',
      '取消超时任务',
      {
        confirmButtonText: '确认取消',
        cancelButtonText: '返回',
        type: 'warning'
      }
    )
  } catch (error) {
    return
  }

  cancelSubmitting.value = true

  try {
    const res = await cancelOrderTimeoutTask(currentTask.value.taskId, {
      requestId: cancelForm.requestId,
      cancelReason: cancelForm.cancelReason
    })
    ElMessage.success(res.data?.message || '任务取消成功')
    cancelForm.requestId = ''
    cancelDialogVisible.value = false
    await refreshAfterTaskOperation()
  } finally {
    cancelSubmitting.value = false
  }
}

const canShowRetry = (row: OrderTimeoutTaskPageVO | OrderTimeoutTaskDetailVO) => {
  return hasTaskRetryPermission.value && canRetryTimeoutTask(row.taskStatus)
}

const canShowCancel = (row: OrderTimeoutTaskPageVO | OrderTimeoutTaskDetailVO) => {
  return hasTaskCancelPermission.value && canCancelTimeoutTask(row.taskStatus)
}

onMounted(() => {
  loadPageData()
})
</script>

<template>
  <div class="admin-order-timeout-page">
    <template v-if="hasAnyPermission">
      <ElCard v-if="hasRuleQueryPermission" shadow="never" class="section-card">
        <template #header>
          <div class="card-header">
            <div>
              <div class="card-title">订单超时规则</div>
              <div class="card-subtitle">规则配置会影响后续超时任务生成和处理动作</div>
            </div>
            <ElButton :loading="ruleLoading" @click="loadRules">刷新</ElButton>
          </div>
        </template>

        <ElTable v-loading="ruleLoading" :data="ruleList" border row-key="id">
          <ElTableColumn prop="ruleCode" label="规则编码" min-width="190" fixed="left" />
          <ElTableColumn prop="ruleName" label="规则名称" min-width="160" />
          <ElTableColumn prop="triggerOrderStatus" label="触发订单状态" width="140">
            <template #default="{ row }">
              {{ formatNullableText(row.triggerOrderStatusText || row.triggerOrderStatus) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="triggerPayStatus" label="触发支付状态" width="140">
            <template #default="{ row }">
              {{ formatNullableText(row.triggerPayStatusText || row.triggerPayStatus) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="triggerFundStatus" label="触发资金状态" width="140">
            <template #default="{ row }">
              {{ formatNullableText(row.triggerFundStatusText || row.triggerFundStatus) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="timeoutMinutes" label="超时分钟" width="100" />
          <ElTableColumn prop="timeoutAction" label="超时动作" width="140">
            <template #default="{ row }">
              {{ getTimeoutActionText(row.timeoutAction, row.timeoutActionText) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="ruleStatus" label="规则状态" width="100">
            <template #default="{ row }">
              <ElTag :type="getRuleStatusTagType(row.ruleStatus)">
                {{ getRuleStatusText(row.ruleStatus, row.ruleStatusText) }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn prop="mqTopic" label="Topic" min-width="190" show-overflow-tooltip>
            <template #default="{ row }">
              {{ formatNullableText(row.mqTopic) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="mqTag" label="Tag" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">
              {{ formatNullableText(row.mqTag) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="maxRetryCount" label="最大重试" width="100" />
          <ElTableColumn prop="updateTime" label="更新时间" width="180">
            <template #default="{ row }">
              {{ formatTime(row.updateTime) }}
            </template>
          </ElTableColumn>
          <ElTableColumn v-if="hasRuleUpdatePermission" label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openRuleDialog(row)">修改规则</ElButton>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElCard>

      <ElCard v-if="hasTaskQueryPermission" shadow="never" class="section-card">
        <template #header>
          <div class="card-header">
            <div>
              <div class="card-title">订单超时任务</div>
              <div class="card-subtitle">支持按任务、订单、状态和超时时间窗口查询</div>
            </div>
            <div class="header-actions">
              <ElButton
                v-if="hasTaskScanPermission"
                type="warning"
                :disabled="taskLoading"
                @click="openScanDialog"
              >
                补偿扫描
              </ElButton>
              <ElButton :loading="taskLoading" @click="loadTasks">刷新</ElButton>
            </div>
          </div>
        </template>

        <ElCard shadow="never" class="query-card">
          <ElForm :model="queryParams" label-width="90px">
            <ElRow :gutter="16">
              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="任务编号">
                  <ElInput
                    v-model="queryParams.taskNo"
                    clearable
                    placeholder="请输入任务编号"
                    @keyup.enter="handleSearch"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="规则编码">
                  <ElInput
                    v-model="queryParams.ruleCode"
                    clearable
                    placeholder="如 WAIT_PAY_AUTO_CLOSE"
                    @keyup.enter="handleSearch"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="订单编号">
                  <ElInput
                    v-model="queryParams.orderNo"
                    clearable
                    placeholder="请输入订单编号"
                    @keyup.enter="handleSearch"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="用户ID">
                  <ElInputNumber
                    v-model="queryParams.userId"
                    :min="1"
                    :controls="false"
                    class="w-[100%]"
                    placeholder="请输入用户ID"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="任务状态">
                  <ElSelect
                    v-model="queryParams.taskStatus"
                    clearable
                    placeholder="请选择状态"
                    class="w-[100%]"
                  >
                    <ElOption
                      v-for="item in ORDER_TIMEOUT_TASK_STATUS_OPTIONS"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </ElSelect>
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="超时动作">
                  <ElSelect
                    v-model="queryParams.timeoutAction"
                    clearable
                    placeholder="请选择动作"
                    class="w-[100%]"
                  >
                    <ElOption
                      v-for="item in ORDER_TIMEOUT_ACTION_OPTIONS"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </ElSelect>
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="未完成">
                  <ElSelect
                    v-model="queryParams.onlyUnfinished"
                    clearable
                    placeholder="是否只看未完成"
                    class="w-[100%]"
                  >
                    <ElOption label="只看未完成" :value="true" />
                    <ElOption label="全部任务" :value="false" />
                  </ElSelect>
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="24" :md="16" :lg="12">
                <ElFormItem label="超时时间">
                  <ElDatePicker
                    v-model="timeoutTimeRange"
                    type="datetimerange"
                    range-separator="至"
                    start-placeholder="开始时间"
                    end-placeholder="结束时间"
                    value-format="YYYY-MM-DD HH:mm:ss"
                    class="w-[100%]"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="24" :md="24" :lg="12">
                <ElFormItem label-width="0">
                  <ElButton type="primary" :loading="taskLoading" @click="handleSearch">
                    查询
                  </ElButton>
                  <ElButton @click="handleReset">重置</ElButton>
                </ElFormItem>
              </ElCol>
            </ElRow>
          </ElForm>
        </ElCard>

        <ElTable v-loading="taskLoading" :data="taskList" border row-key="taskId">
          <ElTableColumn prop="taskNo" label="任务编号" min-width="190" fixed="left" />
          <ElTableColumn prop="orderNo" label="订单编号" min-width="170" />
          <ElTableColumn prop="ruleCode" label="规则编码" min-width="180" />
          <ElTableColumn prop="timeoutMinutes" label="超时分钟" width="100" />
          <ElTableColumn prop="timeoutTime" label="超时时间" width="180">
            <template #default="{ row }">
              {{ formatTime(row.timeoutTime) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="timeoutAction" label="超时动作" width="140">
            <template #default="{ row }">
              {{ getTimeoutActionText(row.timeoutAction, row.timeoutActionText) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="taskStatus" label="任务状态" width="110">
            <template #default="{ row }">
              <ElTag :type="getTaskStatusTagType(row.taskStatus)">
                {{ getTaskStatusText(row.taskStatus, row.taskStatusText) }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn
            prop="processResult"
            label="处理结果"
            min-width="160"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              {{ formatNullableText(row.processResult) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="failReason" label="失败原因" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">
              {{ formatNullableText(row.failReason) }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="重试次数" width="110">
            <template #default="{ row }">
              {{ formatRetryCount(row.retryCount, row.maxRetryCount) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="nextRetryTime" label="下次重试" width="180">
            <template #default="{ row }">
              {{ formatTime(row.nextRetryTime) }}
            </template>
          </ElTableColumn>
          <ElTableColumn
            prop="rocketmqMessageId"
            label="RocketMQ MessageId"
            min-width="210"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              {{ formatNullableText(row.rocketmqMessageId) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="createTime" label="创建时间" width="180">
            <template #default="{ row }">
              {{ formatTime(row.createTime) }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="操作" width="210" fixed="right">
            <template #default="{ row }">
              <ElButton link type="primary" @click.stop="openDetail(row)">详情</ElButton>
              <ElButton
                v-if="canShowRetry(row)"
                link
                type="warning"
                @click.stop="openRetryDialog(row)"
              >
                重试
              </ElButton>
              <ElButton
                v-if="canShowCancel(row)"
                link
                type="danger"
                @click.stop="openCancelDialog(row)"
              >
                取消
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

    <ElResult v-else icon="warning" title="无订单超时管理权限" sub-title="请联系管理员开通权限" />

    <ElDrawer v-model="detailVisible" :title="detailTitle" size="860px" destroy-on-close>
      <div v-loading="detailLoading" class="detail-wrap">
        <ElEmpty v-if="!currentDetail && !detailLoading" description="暂无任务详情" />

        <template v-if="currentDetail">
          <ElDescriptions title="任务基础信息" :column="2" border>
            <ElDescriptionsItem label="任务编号">
              {{ formatNullableText(currentDetail.taskNo) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="任务状态">
              <ElTag :type="getTaskStatusTagType(currentDetail.taskStatus)">
                {{ getTaskStatusText(currentDetail.taskStatus, currentDetail.taskStatusText) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="订单编号">
              {{ formatNullableText(currentDetail.orderNo) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="规则编码">
              {{ formatNullableText(currentDetail.ruleCode) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="用户ID">
              {{ currentDetail.userId ?? '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="跑腿员ID">
              {{ currentDetail.runnerId ?? '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="超时时间">
              {{ formatTime(currentDetail.timeoutTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="超时动作">
              {{
                getTimeoutActionText(currentDetail.timeoutAction, currentDetail.timeoutActionText)
              }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="重试次数">
              {{ formatRetryCount(currentDetail.retryCount, currentDetail.maxRetryCount) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="下次重试">
              {{ formatTime(currentDetail.nextRetryTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="版本号">
              {{ currentDetail.version ?? '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="创建时间">
              {{ formatTime(currentDetail.createTime) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElDescriptions title="原始订单状态" :column="3" border class="section-block">
            <ElDescriptionsItem label="订单状态">
              {{
                formatNullableText(
                  currentDetail.originOrderStatusText || currentDetail.originOrderStatus
                )
              }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="支付状态">
              {{
                formatNullableText(
                  currentDetail.originPayStatusText || currentDetail.originPayStatus
                )
              }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="资金状态">
              {{
                formatNullableText(
                  currentDetail.originFundStatusText || currentDetail.originFundStatus
                )
              }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElDescriptions title="处理结果" :column="2" border class="section-block">
            <ElDescriptionsItem label="处理时间">
              {{ formatTime(currentDetail.processTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="取消时间">
              {{ formatTime(currentDetail.cancelTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="处理结果" :span="2">
              {{ formatNullableText(currentDetail.processResult) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="失败原因" :span="2">
              {{ formatNullableText(currentDetail.failReason) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="取消原因" :span="2">
              {{ formatNullableText(currentDetail.cancelReason) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElDescriptions title="RocketMQ 信息" :column="2" border class="section-block">
            <ElDescriptionsItem label="Topic">
              {{ formatNullableText(currentDetail.rocketmqTopic) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="Tag">
              {{ formatNullableText(currentDetail.rocketmqTag) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="MessageId" :span="2">
              {{ formatNullableText(currentDetail.rocketmqMessageId) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="Outbox ID">
              {{ currentDetail.outboxEventId ?? '-' }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElCard shadow="never" class="section-block">
            <template #header>
              <div class="card-header">
                <span>关联 Outbox 事件</span>
              </div>
            </template>

            <ElEmpty v-if="!currentDetail.outboxEvent" description="暂无关联 Outbox 事件" />
            <ElDescriptions v-else :column="2" border>
              <ElDescriptionsItem label="事件编号">
                {{ formatNullableText(currentDetail.outboxEvent.eventNo) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="事件状态">
                <ElTag :type="getOutboxStatusTagType(currentDetail.outboxEvent.eventStatus)">
                  {{
                    getOutboxStatusText(
                      currentDetail.outboxEvent.eventStatus,
                      currentDetail.outboxEvent.eventStatusText
                    )
                  }}
                </ElTag>
              </ElDescriptionsItem>
              <ElDescriptionsItem label="事件类型">
                {{ formatNullableText(currentDetail.outboxEvent.eventType) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="聚合编号">
                {{ formatNullableText(currentDetail.outboxEvent.aggregateNo) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="Topic">
                {{ formatNullableText(currentDetail.outboxEvent.mqTopic) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="Tag">
                {{ formatNullableText(currentDetail.outboxEvent.mqTag) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="Keys">
                {{ formatNullableText(currentDetail.outboxEvent.mqKeys) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="MessageId">
                {{ formatNullableText(currentDetail.outboxEvent.rocketmqMessageId) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="计划时间">
                {{ formatTime(currentDetail.outboxEvent.scheduledTime) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="发布时间">
                {{ formatTime(currentDetail.outboxEvent.publishedTime) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="重试次数">
                {{
                  formatRetryCount(
                    currentDetail.outboxEvent.retryCount,
                    currentDetail.outboxEvent.maxRetryCount
                  )
                }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="下次重试">
                {{ formatTime(currentDetail.outboxEvent.nextRetryTime) }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="失败原因" :span="2">
                {{ formatNullableText(currentDetail.outboxEvent.failReason) }}
              </ElDescriptionsItem>
            </ElDescriptions>
          </ElCard>
        </template>
      </div>

      <template #footer>
        <div class="drawer-footer">
          <ElButton @click="detailVisible = false">关闭</ElButton>
          <ElButton :loading="detailLoading" @click="refreshDetail">刷新</ElButton>
          <ElButton
            v-if="currentDetail && canShowRetry(currentDetail)"
            type="warning"
            @click="openRetryDialog(currentDetail)"
          >
            重试任务
          </ElButton>
          <ElButton
            v-if="currentDetail && canShowCancel(currentDetail)"
            type="danger"
            @click="openCancelDialog(currentDetail)"
          >
            取消任务
          </ElButton>
        </div>
      </template>
    </ElDrawer>

    <ElDialog
      v-model="ruleDialogVisible"
      title="修改超时规则"
      width="620px"
      destroy-on-close
      @closed="resetRuleForm"
    >
      <ElForm
        ref="ruleFormRef"
        :model="ruleForm"
        :rules="ruleRules"
        label-width="110px"
        class="dialog-form"
      >
        <ElFormItem label="规则编码">
          {{ formatNullableText(currentRule?.ruleCode) }}
        </ElFormItem>
        <ElFormItem label="超时分钟" prop="timeoutMinutes">
          <ElInputNumber
            v-model="ruleForm.timeoutMinutes"
            :min="1"
            :max="1440"
            class="w-[100%]"
            @change="clearRuleRequestId"
          />
        </ElFormItem>
        <ElFormItem label="超时动作" prop="timeoutAction">
          <ElSelect
            v-model="ruleForm.timeoutAction"
            class="w-[100%]"
            placeholder="请选择超时动作"
            @change="clearRuleRequestId"
          >
            <ElOption
              v-for="item in ORDER_TIMEOUT_ACTION_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="规则状态" prop="ruleStatus">
          <ElSelect
            v-model="ruleForm.ruleStatus"
            class="w-[100%]"
            placeholder="请选择规则状态"
            @change="clearRuleRequestId"
          >
            <ElOption
              v-for="item in ORDER_TIMEOUT_RULE_STATUS_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="最大重试" prop="maxRetryCount">
          <ElInputNumber
            v-model="ruleForm.maxRetryCount"
            :min="0"
            :max="20"
            class="w-[100%]"
            @change="clearRuleRequestId"
          />
        </ElFormItem>
        <ElFormItem label="MQ Topic" prop="mqTopic">
          <ElInput
            v-model="ruleForm.mqTopic"
            maxlength="128"
            clearable
            @input="clearRuleRequestId"
          />
        </ElFormItem>
        <ElFormItem label="MQ Tag" prop="mqTag">
          <ElInput v-model="ruleForm.mqTag" maxlength="128" clearable @input="clearRuleRequestId" />
        </ElFormItem>
        <ElFormItem label="备注" prop="remark">
          <ElInput
            v-model="ruleForm.remark"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            @input="clearRuleRequestId"
          />
        </ElFormItem>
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

    <ElDialog
      v-model="scanDialogVisible"
      title="补偿扫描"
      width="620px"
      destroy-on-close
      @closed="resetScanForm"
    >
      <ElAlert
        title="时间范围为空时，后端会按默认扫描窗口处理。"
        type="info"
        show-icon
        :closable="false"
      />
      <ElForm
        ref="scanFormRef"
        :model="scanForm"
        :rules="scanRules"
        label-width="100px"
        class="dialog-form"
      >
        <ElFormItem label="扫描时间">
          <ElDatePicker
            v-model="scanTimeRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            class="w-[100%]"
            @change="clearScanRequestId"
          />
        </ElFormItem>
        <ElFormItem label="扫描上限" prop="limit">
          <ElInputNumber
            v-model="scanForm.limit"
            :min="1"
            :max="500"
            class="w-[100%]"
            @change="clearScanRequestId"
          />
        </ElFormItem>
        <ElFormItem label="备注" prop="remark">
          <ElInput
            v-model="scanForm.remark"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            @input="clearScanRequestId"
          />
        </ElFormItem>
      </ElForm>

      <ElDescriptions v-if="scanResult" title="扫描结果" :column="2" border class="scan-result">
        <ElDescriptionsItem label="扫描开始">
          {{ formatTime(scanResult.beginTime) }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="扫描结束">
          {{ formatTime(scanResult.endTime) }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="扫描数量">
          {{ scanResult.scannedCount ?? 0 }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="补发数量">
          {{ scanResult.republishedCount ?? 0 }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="跳过数量">
          {{ scanResult.skippedCount ?? 0 }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="失败数量">
          {{ scanResult.failedCount ?? 0 }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="任务ID" :span="2">
          {{ formatTaskIds(scanResult.taskIds) }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="结果说明" :span="2">
          {{ formatNullableText(scanResult.message) }}
        </ElDescriptionsItem>
      </ElDescriptions>

      <template #footer>
        <ElButton :disabled="scanSubmitting" @click="scanDialogVisible = false">关闭</ElButton>
        <ElButton
          type="warning"
          :loading="scanSubmitting"
          :disabled="scanSubmitting"
          @click="submitScan"
        >
          执行扫描
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog
      v-model="retryDialogVisible"
      title="重试超时任务"
      width="540px"
      destroy-on-close
      @closed="resetRetryForm"
    >
      <ElAlert
        title="重试失败或死信任务前，请确认订单当前业务状态仍需要执行超时处理。"
        type="warning"
        show-icon
        :closable="false"
      />
      <ElForm
        ref="retryFormRef"
        :model="retryForm"
        :rules="retryRules"
        label-width="90px"
        class="dialog-form"
      >
        <ElFormItem label="任务编号">
          {{ formatNullableText(currentTask?.taskNo) }}
        </ElFormItem>
        <ElFormItem label="重试备注" prop="remark">
          <ElInput
            v-model="retryForm.remark"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            @input="clearRetryRequestId"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="retrySubmitting" @click="retryDialogVisible = false">取消</ElButton>
        <ElButton
          type="warning"
          :loading="retrySubmitting"
          :disabled="retrySubmitting"
          @click="submitRetry"
        >
          确认重试
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog
      v-model="cancelDialogVisible"
      title="取消超时任务"
      width="540px"
      destroy-on-close
      @closed="resetCancelForm"
    >
      <ElAlert
        title="取消后该任务不会继续自动处理，请填写清晰原因。"
        type="warning"
        show-icon
        :closable="false"
      />
      <ElForm
        ref="cancelFormRef"
        :model="cancelForm"
        :rules="cancelRules"
        label-width="90px"
        class="dialog-form"
      >
        <ElFormItem label="任务编号">
          {{ formatNullableText(currentTask?.taskNo) }}
        </ElFormItem>
        <ElFormItem label="取消原因" prop="cancelReason">
          <ElInput
            v-model="cancelForm.cancelReason"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            @input="clearCancelRequestId"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="cancelSubmitting" @click="cancelDialogVisible = false">返回</ElButton>
        <ElButton
          type="danger"
          :loading="cancelSubmitting"
          :disabled="cancelSubmitting"
          @click="submitCancel"
        >
          确认取消
        </ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.admin-order-timeout-page {
  padding: 16px;
}

.section-card {
  margin-bottom: 16px;
}

.query-card {
  margin-bottom: 16px;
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
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}

.detail-wrap {
  min-height: 240px;
}

.section-block {
  margin-top: 16px;
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.dialog-form {
  margin-top: 16px;
}

.scan-result {
  margin-top: 16px;
}
</style>
