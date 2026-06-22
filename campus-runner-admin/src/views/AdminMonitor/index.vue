<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  acknowledgeAdminMonitorAlertApi,
  getAdminMonitorAlertDetailApi,
  getAdminMonitorAlertPageApi,
  getAdminMonitorOverviewApi,
  resolveAdminMonitorAlertApi
} from '@/api/adminMonitor'
import type {
  AdminMonitorOverviewVO,
  BusinessAlertDetailVO,
  BusinessAlertPageQueryParams,
  BusinessAlertPageVO
} from '@/api/adminMonitor/types'
import {
  ALERT_BIZ_TYPE_OPTIONS,
  ALERT_LEVEL_OPTIONS,
  ALERT_STATUS_OPTIONS,
  ALERT_TYPE_OPTIONS,
  canAcknowledgeAlert,
  canResolveAlert,
  formatNullableText,
  getAlertLevelTagType,
  getAlertLevelText,
  getAlertStatusTagType,
  getAlertStatusText,
  getAlertTypeText
} from '@/constants/adminMonitor'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const overviewLoading = ref(false)
const alertLoading = ref(false)
const detailLoading = ref(false)
const alertLoadError = ref(false)
const overview = ref<AdminMonitorOverviewVO | null>(null)
const tableData = ref<BusinessAlertPageVO[]>([])
const total = ref(0)
const triggerTimeRange = ref<[string, string] | []>([])

const detailVisible = ref(false)
const currentDetail = ref<BusinessAlertDetailVO | null>(null)

const acknowledgeVisible = ref(false)
const resolveVisible = ref(false)
const acknowledgeSubmitting = ref(false)
const resolveSubmitting = ref(false)
const currentTarget = ref<BusinessAlertPageVO | BusinessAlertDetailVO | null>(null)
const acknowledgeFormRef = ref<FormInstance>()
const resolveFormRef = ref<FormInstance>()

const queryParams = reactive<BusinessAlertPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  alertStatus: undefined,
  alertLevel: undefined,
  alertType: undefined,
  bizType: '',
  bizNo: '',
  keyword: '',
  onlyUnresolved: undefined,
  beginTime: undefined,
  endTime: undefined
})

const acknowledgeForm = reactive({
  requestId: '',
  remark: ''
})

const resolveForm = reactive({
  requestId: '',
  resolveRemark: ''
})

const acknowledgeRules: FormRules = {
  remark: [{ max: 500, message: '确认备注最多 500 个字符', trigger: 'blur' }]
}

const resolveRules: FormRules = {
  resolveRemark: [
    { required: true, message: '请输入解决说明', trigger: 'blur' },
    { max: 500, message: '解决说明最多 500 个字符', trigger: 'blur' }
  ]
}

const hasOverviewPermission = computed(() => hasPermission('monitor:overview:query'))
const hasAlertQueryPermission = computed(() => hasPermission('monitor:alert:query'))
const hasAcknowledgePermission = computed(() => hasPermission('monitor:alert:acknowledge'))
const hasResolvePermission = computed(() => hasPermission('monitor:alert:resolve'))
const hasAnyMonitorPermission = computed(
  () => hasOverviewPermission.value || hasAlertQueryPermission.value
)

const overviewItems = computed(() => [
  { label: '告警总数', value: overview.value?.totalAlertCount, accent: 'primary' },
  { label: '未确认', value: overview.value?.newAlertCount, accent: 'danger', strong: true },
  {
    label: '未解决',
    value: overview.value?.unresolvedAlertCount,
    accent: 'warning',
    strong: true
  },
  { label: '今日新增', value: overview.value?.todayNewAlertCount, accent: 'primary' },
  { label: '严重告警', value: overview.value?.seriousAlertCount, accent: 'warning', strong: true },
  { label: '紧急告警', value: overview.value?.urgentAlertCount, accent: 'danger', strong: true },
  { label: '已确认', value: overview.value?.acknowledgedAlertCount, accent: 'info' },
  { label: '已解决', value: overview.value?.resolvedAlertCount, accent: 'success' },
  { label: '已忽略', value: overview.value?.ignoredAlertCount, accent: 'info' },
  { label: '订单超时', value: overview.value?.orderTimeoutAlertCount, accent: 'warning' },
  { label: '支付异常', value: overview.value?.paymentExceptionAlertCount, accent: 'danger' },
  { label: '提现异常', value: overview.value?.withdrawExceptionAlertCount, accent: 'danger' },
  { label: '投诉积压', value: overview.value?.complaintBacklogAlertCount, accent: 'warning' },
  { label: '幂等异常', value: overview.value?.idempotentExceptionAlertCount, accent: 'danger' },
  { label: '系统异常', value: overview.value?.systemExceptionAlertCount, accent: 'danger' },
  { label: 'AI异常', value: overview.value?.aiExceptionAlertCount, accent: 'warning' },
  { label: '风控异常', value: overview.value?.riskExceptionAlertCount, accent: 'danger' }
])

const detailTitle = computed(() => {
  const alertNo = currentDetail.value?.alertNo || currentTarget.value?.alertNo
  return alertNo ? `告警详情 - ${alertNo}` : '告警详情'
})

const formatCount = (value?: number | null) => {
  return value ?? 0
}

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const formatExtraJson = (value?: string | null) => {
  if (!value) {
    return '-'
  }

  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch (error) {
    return value
  }
}

const syncTimeRangeToQuery = () => {
  if (Array.isArray(triggerTimeRange.value) && triggerTimeRange.value.length === 2) {
    queryParams.beginTime = triggerTimeRange.value[0]
    queryParams.endTime = triggerTimeRange.value[1]
  } else {
    queryParams.beginTime = undefined
    queryParams.endTime = undefined
  }
}

const buildQueryParams = (): BusinessAlertPageQueryParams => {
  syncTimeRangeToQuery()

  return {
    pageNo: queryParams.pageNo,
    pageSize: queryParams.pageSize,
    alertStatus: queryParams.alertStatus,
    alertLevel: queryParams.alertLevel,
    alertType: queryParams.alertType,
    bizType: queryParams.bizType || undefined,
    bizNo: queryParams.bizNo || undefined,
    keyword: queryParams.keyword || undefined,
    onlyUnresolved: queryParams.onlyUnresolved,
    beginTime: queryParams.beginTime,
    endTime: queryParams.endTime
  }
}

const loadOverview = async () => {
  if (!hasOverviewPermission.value) {
    return
  }

  overviewLoading.value = true

  try {
    const res = await getAdminMonitorOverviewApi()
    overview.value = res.data || null
  } finally {
    overviewLoading.value = false
  }
}

const loadAlertPage = async () => {
  if (!hasAlertQueryPermission.value) {
    return
  }

  alertLoading.value = true
  alertLoadError.value = false

  try {
    const res = await getAdminMonitorAlertPageApi(buildQueryParams())
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (error) {
    alertLoadError.value = true
  } finally {
    alertLoading.value = false
  }
}

const loadPageData = async () => {
  await Promise.all([loadOverview(), loadAlertPage()])
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadAlertPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.alertStatus = undefined
  queryParams.alertLevel = undefined
  queryParams.alertType = undefined
  queryParams.bizType = ''
  queryParams.bizNo = ''
  queryParams.keyword = ''
  queryParams.onlyUnresolved = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  triggerTimeRange.value = []
  loadAlertPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadAlertPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadAlertPage()
}

const loadAlertDetail = async (alertId: number) => {
  detailLoading.value = true

  try {
    const res = await getAdminMonitorAlertDetailApi(alertId)
    currentDetail.value = res.data || null
  } finally {
    detailLoading.value = false
  }
}

const openDetail = async (row: BusinessAlertPageVO) => {
  if (!hasAlertQueryPermission.value) {
    ElMessage.error('无告警详情权限')
    return
  }

  currentTarget.value = row
  currentDetail.value = null
  detailVisible.value = true
  await loadAlertDetail(row.alertId)
}

const refreshDetail = async () => {
  const alertId = currentDetail.value?.alertId || currentTarget.value?.alertId

  if (alertId) {
    await loadAlertDetail(alertId)
  }
}

const refreshAfterHandle = async () => {
  await Promise.all([loadOverview(), loadAlertPage()])

  if (detailVisible.value) {
    await refreshDetail()
  }
}

const refreshAfterFailedHandle = async () => {
  try {
    await refreshAfterHandle()
  } catch (error) {
    // Keep the original business error from the request interceptor visible.
  }
}

const canShowAcknowledge = (row: BusinessAlertPageVO | BusinessAlertDetailVO) => {
  return hasAcknowledgePermission.value && canAcknowledgeAlert(row.alertStatus)
}

const canShowResolve = (row: BusinessAlertPageVO | BusinessAlertDetailVO) => {
  return hasResolvePermission.value && canResolveAlert(row.alertStatus)
}

const openAcknowledgeDialog = (row: BusinessAlertPageVO | BusinessAlertDetailVO) => {
  if (!canShowAcknowledge(row)) {
    ElMessage.warning('当前告警状态不允许确认')
    return
  }

  currentTarget.value = row
  acknowledgeForm.requestId = createRequestId()
  acknowledgeForm.remark = ''
  acknowledgeVisible.value = true
}

const openResolveDialog = (row: BusinessAlertPageVO | BusinessAlertDetailVO) => {
  if (!canShowResolve(row)) {
    ElMessage.warning('当前告警状态不允许解决')
    return
  }

  currentTarget.value = row
  resolveForm.requestId = createRequestId()
  resolveForm.resolveRemark = ''
  resolveVisible.value = true
}

const handleAcknowledgeInput = () => {
  if (acknowledgeVisible.value && !acknowledgeSubmitting.value) {
    acknowledgeForm.requestId = ''
  }
}

const handleResolveInput = () => {
  if (resolveVisible.value && !resolveSubmitting.value) {
    resolveForm.requestId = ''
  }
}

const resetAcknowledgeForm = () => {
  acknowledgeForm.requestId = ''
  acknowledgeForm.remark = ''
  acknowledgeFormRef.value?.clearValidate()
}

const resetResolveForm = () => {
  resolveForm.requestId = ''
  resolveForm.resolveRemark = ''
  resolveFormRef.value?.clearValidate()
}

const closeAcknowledgeDialog = () => {
  acknowledgeVisible.value = false
}

const closeResolveDialog = () => {
  resolveVisible.value = false
}

const submitAcknowledge = async () => {
  const valid = await acknowledgeFormRef.value?.validate()

  if (!valid || !currentTarget.value?.alertId) {
    return
  }

  if (!acknowledgeForm.requestId) {
    acknowledgeForm.requestId = createRequestId()
  }

  try {
    await ElMessageBox.confirm('确认后表示管理员已知晓该告警，后续仍可继续解决处理。', '确认告警', {
      confirmButtonText: '确认告警',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (error) {
    return
  }

  acknowledgeSubmitting.value = true

  try {
    const res = await acknowledgeAdminMonitorAlertApi(currentTarget.value.alertId, {
      requestId: acknowledgeForm.requestId,
      remark: acknowledgeForm.remark || undefined
    })
    ElMessage.success(res.data?.message || '告警确认成功')
    acknowledgeForm.requestId = ''
    acknowledgeVisible.value = false
    await refreshAfterHandle()
  } catch (error) {
    await refreshAfterFailedHandle()
  } finally {
    acknowledgeSubmitting.value = false
  }
}

const submitResolve = async () => {
  const valid = await resolveFormRef.value?.validate()

  if (!valid || !currentTarget.value?.alertId) {
    return
  }

  if (!resolveForm.requestId) {
    resolveForm.requestId = createRequestId()
  }

  try {
    await ElMessageBox.confirm('解决后该告警将进入已解决状态，请确认处理结论准确。', '解决告警', {
      confirmButtonText: '确认解决',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (error) {
    return
  }

  resolveSubmitting.value = true

  try {
    const res = await resolveAdminMonitorAlertApi(currentTarget.value.alertId, {
      requestId: resolveForm.requestId,
      resolveRemark: resolveForm.resolveRemark
    })
    ElMessage.success(res.data?.message || '告警解决成功')
    resolveForm.requestId = ''
    resolveVisible.value = false
    await refreshAfterHandle()
  } catch (error) {
    await refreshAfterFailedHandle()
  } finally {
    resolveSubmitting.value = false
  }
}

onMounted(() => {
  loadPageData()
})
</script>

<template>
  <div class="admin-monitor-page">
    <template v-if="hasAnyMonitorPermission">
      <ElCard v-if="hasOverviewPermission" shadow="never" class="overview-card">
        <template #header>
          <div class="card-header">
            <div>
              <div class="card-title">监控概览</div>
              <div class="card-subtitle">业务告警数量、等级和来源模块统计</div>
            </div>
            <ElButton :loading="overviewLoading" @click="loadOverview">刷新</ElButton>
          </div>
        </template>

        <ElSkeleton :loading="overviewLoading && !overview" animated>
          <template #template>
            <div class="overview-grid">
              <ElSkeletonItem v-for="item in 8" :key="item" variant="rect" class="skeleton-card" />
            </div>
          </template>
          <template #default>
            <div class="overview-grid">
              <div
                v-for="item in overviewItems"
                :key="item.label"
                class="overview-item"
                :class="[`is-${item.accent}`, { 'is-strong': item.strong }]"
              >
                <div class="overview-label">{{ item.label }}</div>
                <div class="overview-value">{{ formatCount(item.value) }}</div>
              </div>
            </div>
          </template>
        </ElSkeleton>
      </ElCard>

      <template v-if="hasAlertQueryPermission">
        <ElCard shadow="never" class="query-card">
          <ElForm :model="queryParams" label-width="90px">
            <ElRow :gutter="16">
              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="关键字">
                  <ElInput
                    v-model="queryParams.keyword"
                    clearable
                    placeholder="标题/内容/规则"
                    @keyup.enter="handleSearch"
                  />
                </ElFormItem>
              </ElCol>

              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="告警状态">
                  <ElSelect
                    v-model="queryParams.alertStatus"
                    clearable
                    placeholder="请选择状态"
                    class="w-[100%]"
                  >
                    <ElOption
                      v-for="item in ALERT_STATUS_OPTIONS"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </ElSelect>
                </ElFormItem>
              </ElCol>

              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="告警等级">
                  <ElSelect
                    v-model="queryParams.alertLevel"
                    clearable
                    placeholder="请选择等级"
                    class="w-[100%]"
                  >
                    <ElOption
                      v-for="item in ALERT_LEVEL_OPTIONS"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </ElSelect>
                </ElFormItem>
              </ElCol>

              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="告警类型">
                  <ElSelect
                    v-model="queryParams.alertType"
                    clearable
                    filterable
                    placeholder="请选择类型"
                    class="w-[100%]"
                  >
                    <ElOption
                      v-for="item in ALERT_TYPE_OPTIONS"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </ElSelect>
                </ElFormItem>
              </ElCol>

              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="业务类型">
                  <ElSelect
                    v-model="queryParams.bizType"
                    clearable
                    filterable
                    allow-create
                    default-first-option
                    placeholder="如 ORDER"
                    class="w-[100%]"
                  >
                    <ElOption
                      v-for="item in ALERT_BIZ_TYPE_OPTIONS"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </ElSelect>
                </ElFormItem>
              </ElCol>

              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="业务编号">
                  <ElInput
                    v-model="queryParams.bizNo"
                    clearable
                    placeholder="请输入业务编号"
                    @keyup.enter="handleSearch"
                  />
                </ElFormItem>
              </ElCol>

              <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                <ElFormItem label="未解决">
                  <ElSelect
                    v-model="queryParams.onlyUnresolved"
                    clearable
                    placeholder="是否只看未解决"
                    class="w-[100%]"
                  >
                    <ElOption label="只看未解决" :value="true" />
                    <ElOption label="全部告警" :value="false" />
                  </ElSelect>
                </ElFormItem>
              </ElCol>

              <ElCol :xs="24" :sm="24" :md="16" :lg="12">
                <ElFormItem label="触发时间">
                  <ElDatePicker
                    v-model="triggerTimeRange"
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
                  <ElButton type="primary" :loading="alertLoading" @click="handleSearch">
                    查询
                  </ElButton>
                  <ElButton @click="handleReset">重置</ElButton>
                </ElFormItem>
              </ElCol>
            </ElRow>
          </ElForm>
        </ElCard>

        <ElCard shadow="never">
          <template #header>
            <div class="card-header">
              <div>
                <div class="card-title">业务告警</div>
                <div class="card-subtitle">告警内容较长时可悬停查看完整文本</div>
              </div>
              <ElButton :loading="alertLoading" @click="loadAlertPage">刷新</ElButton>
            </div>
          </template>

          <ElAlert
            v-if="alertLoadError"
            class="table-alert"
            title="告警列表加载失败，请稍后重试"
            type="error"
            show-icon
            :closable="false"
          />

          <ElTable v-loading="alertLoading" :data="tableData" border row-key="alertId">
            <ElTableColumn prop="alertNo" label="告警编号" width="180" fixed="left" />
            <ElTableColumn prop="alertTitle" label="告警标题" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">
                {{ formatNullableText(row.alertTitle) }}
              </template>
            </ElTableColumn>
            <ElTableColumn
              prop="alertContent"
              label="告警内容"
              min-width="220"
              show-overflow-tooltip
            >
              <template #default="{ row }">
                {{ formatNullableText(row.alertContent) }}
              </template>
            </ElTableColumn>
            <ElTableColumn prop="alertType" label="类型" width="120">
              <template #default="{ row }">
                {{ getAlertTypeText(row.alertType, row.alertTypeText) }}
              </template>
            </ElTableColumn>
            <ElTableColumn prop="alertLevel" label="等级" width="100">
              <template #default="{ row }">
                <ElTag :type="getAlertLevelTagType(row.alertLevel)">
                  {{ getAlertLevelText(row.alertLevel, row.alertLevelText) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="alertStatus" label="状态" width="100">
              <template #default="{ row }">
                <ElTag :type="getAlertStatusTagType(row.alertStatus)">
                  {{ getAlertStatusText(row.alertStatus, row.alertStatusText) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="bizType" label="业务类型" width="120">
              <template #default="{ row }">
                {{ formatNullableText(row.bizType) }}
              </template>
            </ElTableColumn>
            <ElTableColumn prop="bizNo" label="业务编号" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">
                {{ formatNullableText(row.bizNo) }}
              </template>
            </ElTableColumn>
            <ElTableColumn prop="sourceModule" label="来源模块" width="120">
              <template #default="{ row }">
                {{ formatNullableText(row.sourceModule) }}
              </template>
            </ElTableColumn>
            <ElTableColumn prop="triggerCount" label="触发次数" width="100" />
            <ElTableColumn prop="lastTriggerTime" label="最近触发" width="180">
              <template #default="{ row }">
                {{ formatTime(row.lastTriggerTime) }}
              </template>
            </ElTableColumn>
            <ElTableColumn prop="createTime" label="创建时间" width="180">
              <template #default="{ row }">
                {{ formatTime(row.createTime) }}
              </template>
            </ElTableColumn>
            <ElTableColumn label="操作" width="220" fixed="right">
              <template #default="{ row }">
                <ElButton link type="primary" @click.stop="openDetail(row)">详情</ElButton>
                <ElButton
                  v-if="canShowAcknowledge(row)"
                  link
                  type="warning"
                  @click.stop="openAcknowledgeDialog(row)"
                >
                  确认
                </ElButton>
                <ElButton
                  v-if="canShowResolve(row)"
                  link
                  type="success"
                  @click.stop="openResolveDialog(row)"
                >
                  解决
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
    </template>

    <ElResult v-else icon="warning" title="无监控告警访问权限" sub-title="请联系管理员开通权限" />

    <ElDrawer v-model="detailVisible" :title="detailTitle" size="860px" destroy-on-close>
      <div v-loading="detailLoading" class="detail-wrap">
        <ElEmpty v-if="!currentDetail && !detailLoading" description="暂无告警详情" />

        <template v-if="currentDetail">
          <ElDescriptions title="基础信息" :column="2" border>
            <ElDescriptionsItem label="告警编号">
              {{ formatNullableText(currentDetail.alertNo) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="告警状态">
              <ElTag :type="getAlertStatusTagType(currentDetail.alertStatus)">
                {{ getAlertStatusText(currentDetail.alertStatus, currentDetail.alertStatusText) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="告警标题">
              {{ formatNullableText(currentDetail.alertTitle) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="告警等级">
              <ElTag :type="getAlertLevelTagType(currentDetail.alertLevel)">
                {{ getAlertLevelText(currentDetail.alertLevel, currentDetail.alertLevelText) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="告警类型">
              {{ getAlertTypeText(currentDetail.alertType, currentDetail.alertTypeText) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="来源模块">
              {{ formatNullableText(currentDetail.sourceModule) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="业务类型">
              {{ formatNullableText(currentDetail.bizType) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="业务编号">
              {{ formatNullableText(currentDetail.bizNo) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="触发次数">
              {{ currentDetail.triggerCount ?? 0 }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="版本号">
              {{ currentDetail.version ?? '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="触发规则" :span="2">
              {{ formatNullableText(currentDetail.triggerRule) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="告警内容" :span="2">
              {{ formatNullableText(currentDetail.alertContent) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElDescriptions title="时间与处理" :column="2" border class="section-block">
            <ElDescriptionsItem label="首次触发">
              {{ formatTime(currentDetail.firstTriggerTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="最近触发">
              {{ formatTime(currentDetail.lastTriggerTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="确认时间">
              {{ formatTime(currentDetail.acknowledgeTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="解决时间">
              {{ formatTime(currentDetail.resolveTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="创建时间">
              {{ formatTime(currentDetail.createTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="更新时间">
              {{ formatTime(currentDetail.updateTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="确认人">
              {{ currentDetail.acknowledgeUser ?? '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="解决人">
              {{ currentDetail.resolveUser ?? '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="解决说明" :span="2">
              {{ formatNullableText(currentDetail.resolveRemark) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElCard shadow="never" class="section-block">
            <template #header>
              <div class="card-header">
                <span>扩展信息</span>
              </div>
            </template>
            <pre class="json-block">{{ formatExtraJson(currentDetail.extraJson) }}</pre>
          </ElCard>

          <ElCard shadow="never" class="section-block">
            <template #header>
              <div class="card-header">
                <span>处理记录</span>
              </div>
            </template>
            <ElTable
              :data="currentDetail.handleRecords || []"
              border
              row-key="id"
              empty-text="暂无处理记录"
            >
              <ElTableColumn prop="handleTypeText" label="处理类型" width="120">
                <template #default="{ row }">
                  {{ formatNullableText(row.handleTypeText) }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="beforeStatusText" label="处理前" width="110">
                <template #default="{ row }">
                  {{ formatNullableText(row.beforeStatusText) }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="afterStatusText" label="处理后" width="110">
                <template #default="{ row }">
                  {{ formatNullableText(row.afterStatusText) }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="handleUsername" label="处理人" width="120">
                <template #default="{ row }">
                  {{ formatNullableText(row.handleUsername || row.handleUser) }}
                </template>
              </ElTableColumn>
              <ElTableColumn
                prop="handleRemark"
                label="处理备注"
                min-width="180"
                show-overflow-tooltip
              >
                <template #default="{ row }">
                  {{ formatNullableText(row.handleRemark) }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="handleTime" label="处理时间" width="180">
                <template #default="{ row }">
                  {{ formatTime(row.handleTime) }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="traceId" label="TraceId" min-width="180" show-overflow-tooltip>
                <template #default="{ row }">
                  {{ formatNullableText(row.traceId) }}
                </template>
              </ElTableColumn>
            </ElTable>
          </ElCard>
        </template>
      </div>

      <template #footer>
        <div class="drawer-footer">
          <ElButton @click="detailVisible = false">关闭</ElButton>
          <ElButton :loading="detailLoading" @click="refreshDetail">刷新</ElButton>
          <ElButton
            v-if="currentDetail && canShowAcknowledge(currentDetail)"
            type="warning"
            @click="openAcknowledgeDialog(currentDetail)"
          >
            确认告警
          </ElButton>
          <ElButton
            v-if="currentDetail && canShowResolve(currentDetail)"
            type="success"
            @click="openResolveDialog(currentDetail)"
          >
            解决告警
          </ElButton>
        </div>
      </template>
    </ElDrawer>

    <ElDialog
      v-model="acknowledgeVisible"
      title="确认告警"
      width="540px"
      destroy-on-close
      @closed="resetAcknowledgeForm"
    >
      <ElAlert
        title="确认后表示管理员已知晓该告警，不会改变业务对象本身状态。"
        type="warning"
        show-icon
        :closable="false"
      />
      <ElForm
        ref="acknowledgeFormRef"
        :model="acknowledgeForm"
        :rules="acknowledgeRules"
        label-width="90px"
        class="dialog-form"
      >
        <ElFormItem label="告警编号">
          {{ formatNullableText(currentTarget?.alertNo) }}
        </ElFormItem>
        <ElFormItem label="告警标题">
          {{ formatNullableText(currentTarget?.alertTitle) }}
        </ElFormItem>
        <ElFormItem label="确认备注" prop="remark">
          <ElInput
            v-model="acknowledgeForm.remark"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="可填写确认说明"
            @input="handleAcknowledgeInput"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="acknowledgeSubmitting" @click="closeAcknowledgeDialog">取消</ElButton>
        <ElButton
          type="warning"
          :loading="acknowledgeSubmitting"
          :disabled="acknowledgeSubmitting"
          @click="submitAcknowledge"
        >
          确认告警
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog
      v-model="resolveVisible"
      title="解决告警"
      width="540px"
      destroy-on-close
      @closed="resetResolveForm"
    >
      <ElAlert
        title="解决后该告警将进入已解决状态，请填写明确处理结论。"
        type="warning"
        show-icon
        :closable="false"
      />
      <ElForm
        ref="resolveFormRef"
        :model="resolveForm"
        :rules="resolveRules"
        label-width="90px"
        class="dialog-form"
      >
        <ElFormItem label="告警编号">
          {{ formatNullableText(currentTarget?.alertNo) }}
        </ElFormItem>
        <ElFormItem label="告警标题">
          {{ formatNullableText(currentTarget?.alertTitle) }}
        </ElFormItem>
        <ElFormItem label="解决说明" prop="resolveRemark">
          <ElInput
            v-model="resolveForm.resolveRemark"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="请输入解决说明"
            @input="handleResolveInput"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="resolveSubmitting" @click="closeResolveDialog">取消</ElButton>
        <ElButton
          type="success"
          :loading="resolveSubmitting"
          :disabled="resolveSubmitting"
          @click="submitResolve"
        >
          确认解决
        </ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.admin-monitor-page {
  padding: 16px;
}

.overview-card,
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

.overview-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 12px;
}

.overview-item {
  min-height: 82px;
  padding: 14px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-fill-color-blank);
  border-left-width: 4px;
}

.overview-label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.overview-value {
  margin-top: 10px;
  font-size: 26px;
  font-weight: 700;
  color: var(--el-text-color-primary);
  line-height: 1;
}

.overview-item.is-primary {
  border-left-color: var(--el-color-primary);
}

.overview-item.is-success {
  border-left-color: var(--el-color-success);
}

.overview-item.is-warning {
  border-left-color: var(--el-color-warning);
}

.overview-item.is-danger {
  border-left-color: var(--el-color-danger);
}

.overview-item.is-info {
  border-left-color: var(--el-color-info);
}

.overview-item.is-strong .overview-value {
  color: var(--el-color-danger);
}

.skeleton-card {
  height: 82px;
  border-radius: 8px;
}

.table-alert {
  margin-bottom: 12px;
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

.json-block {
  max-height: 260px;
  padding: 12px;
  margin: 0;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-word;
  border-radius: 6px;
  background: var(--el-fill-color-light);
  color: var(--el-text-color-regular);
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.dialog-form {
  margin-top: 16px;
}
</style>
