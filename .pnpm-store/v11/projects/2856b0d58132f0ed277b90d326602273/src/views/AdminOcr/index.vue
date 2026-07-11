<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  getOcrJobDetail,
  getOcrStatistics,
  manualReviewOcrJob,
  pageOcrJobs,
  reprocessOcrJob
} from '@/api/adminOcr'
import type {
  OcrCorrectedField,
  OcrFieldVO,
  OcrJobPageQueryParams,
  OcrJobVO,
  OcrStatisticsVO
} from '@/api/adminOcr/types'
import type { AdminFileVO } from '@/api/adminFile/types'
import {
  OCR_BUSINESS_TYPE_OPTIONS,
  OCR_JOB_STATUS_OPTIONS,
  OCR_REVIEW_DECISION_OPTIONS,
  OCR_TYPE_OPTIONS,
  canManualReviewOcr,
  canReprocessOcr,
  getOcrBusinessTypeText,
  getOcrStatusTagType,
  getOcrStatusText,
  getOcrTypeText
} from '@/constants/adminOcr'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'
import FilePreviewDialog from '@/views/AdminFile/components/FilePreviewDialog.vue'

type ReviewFieldForm = OcrCorrectedField & {
  rowKey: string
  originalField?: OcrFieldVO
}

const loading = ref(false)
const statisticsLoading = ref(false)
const detailLoading = ref(false)
const reviewSubmitting = ref(false)
const reprocessSubmitting = ref(false)

const tableData = ref<OcrJobVO[]>([])
const total = ref(0)
const statistics = ref<OcrStatisticsVO | null>(null)
const timeRange = ref<[string, string] | []>([])
const previewVisible = ref(false)
const previewFile = ref<AdminFileVO | null>(null)

const detailVisible = ref(false)
const reviewVisible = ref(false)
const reprocessVisible = ref(false)
const currentJob = ref<OcrJobVO | null>(null)
const reviewFormRef = ref<FormInstance>()
const reprocessFormRef = ref<FormInstance>()

const queryParams = reactive<OcrJobPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  jobNo: '',
  ocrType: undefined,
  jobStatus: undefined,
  businessType: undefined,
  businessId: undefined,
  submitUserId: undefined,
  fileId: undefined,
  beginTime: undefined,
  endTime: undefined
})

const reviewForm = reactive({
  decision: 'APPROVE' as 'APPROVE' | 'REJECT',
  remark: '',
  correctedFields: [] as ReviewFieldForm[]
})

const reprocessForm = reactive({
  reason: ''
})

const hasQueryPermission = computed(() => hasPermission('ocr:query'))
const hasReviewPermission = computed(() => hasPermission('ocr:review'))
const hasReprocessPermission = computed(() => hasPermission('ocr:reprocess'))
const hasStatisticsPermission = computed(() => hasPermission('ocr:statistics'))
const hasAnyPermission = computed(
  () =>
    hasQueryPermission.value ||
    hasReviewPermission.value ||
    hasReprocessPermission.value ||
    hasStatisticsPermission.value
)

const reviewRules: FormRules = {
  decision: [{ required: true, message: '请选择复核结论', trigger: 'change' }],
  remark: [
    { required: true, message: '请输入复核备注', trigger: 'blur' },
    { max: 500, message: '复核备注不能超过500字', trigger: 'blur' }
  ]
}

const reprocessRules: FormRules = {
  reason: [
    { required: true, message: '请输入重新执行原因', trigger: 'blur' },
    { max: 500, message: '重新执行原因不能超过500字', trigger: 'blur' }
  ]
}

const statisticsCards = computed(() => {
  const data = statistics.value || {}
  return [
    { label: '总任务数', value: formatInteger(data.totalCount), className: 'stat-total' },
    { label: '今日任务数', value: formatInteger(data.todayCount), className: 'stat-today' },
    { label: '成功任务数', value: formatInteger(data.successCount), className: 'stat-success' },
    { label: '失败任务数', value: formatInteger(data.failedCount), className: 'stat-danger' },
    {
      label: '待人工复核',
      value: formatInteger(data.manualReviewCount),
      className: 'stat-warning'
    },
    { label: '已驳回', value: formatInteger(data.rejectedCount), className: 'stat-danger' },
    { label: '处理中', value: formatInteger(data.processingCount), className: 'stat-processing' },
    { label: '成功率', value: formatPercent(data.successRate), className: 'stat-success' },
    {
      label: '平均质量分',
      value: formatDecimal(data.avgQualityScore, 2),
      className: 'stat-quality'
    }
  ]
})

const syncTimeRange = () => {
  if (Array.isArray(timeRange.value) && timeRange.value.length === 2) {
    queryParams.beginTime = timeRange.value[0]
    queryParams.endTime = timeRange.value[1]
  } else {
    queryParams.beginTime = undefined
    queryParams.endTime = undefined
  }
}

const generateRequestId = (prefix: string) => {
  return `${prefix}_${Date.now()}_${createRequestId()}`
}

const formatText = (value?: string | number | null) => {
  return value === undefined || value === null || value === '' ? '-' : String(value)
}

function formatTime(value?: string | null) {
  return value ? formatToDateTime(value) : '-'
}

function formatInteger(value?: string | number | null) {
  if (value === undefined || value === null || value === '') return '0'
  const numberValue = Number(value)
  return Number.isNaN(numberValue) ? String(value) : String(Math.trunc(numberValue))
}

function formatDecimal(value?: string | number | null, digits = 2) {
  if (value === undefined || value === null || value === '') return '-'
  const numberValue = Number(value)
  return Number.isNaN(numberValue) ? String(value) : numberValue.toFixed(digits)
}

function formatPercent(value?: string | number | null) {
  if (value === undefined || value === null || value === '') return '-'
  const numberValue = Number(value)
  if (Number.isNaN(numberValue)) return String(value)
  const normalized = numberValue <= 1 ? numberValue * 100 : numberValue
  return `${normalized.toFixed(2)}%`
}

const loadStatistics = async () => {
  if (!hasStatisticsPermission.value) return

  statisticsLoading.value = true
  try {
    const res = await getOcrStatistics()
    statistics.value = res.data || null
  } finally {
    statisticsLoading.value = false
  }
}

const loadOcrJobs = async () => {
  if (!hasQueryPermission.value) {
    ElMessage.error('无 OCR 任务查询权限')
    return
  }

  syncTimeRange()
  loading.value = true

  try {
    const res = await pageOcrJobs({
      ...queryParams,
      jobNo: queryParams.jobNo?.trim() || undefined
    })
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadOcrJobs()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.jobNo = ''
  queryParams.ocrType = undefined
  queryParams.jobStatus = undefined
  queryParams.businessType = undefined
  queryParams.businessId = undefined
  queryParams.submitUserId = undefined
  queryParams.fileId = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  timeRange.value = []
  loadOcrJobs()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadOcrJobs()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadOcrJobs()
}

const loadJobDetail = async (jobId: number) => {
  detailLoading.value = true
  try {
    const res = await getOcrJobDetail(jobId)
    currentJob.value = res.data || null
    return currentJob.value
  } finally {
    detailLoading.value = false
  }
}

const openDetail = async (row: OcrJobVO) => {
  if (!hasQueryPermission.value) {
    ElMessage.error('无 OCR 任务详情权限')
    return
  }

  detailVisible.value = true
  await loadJobDetail(row.jobId)
}

const buildReviewFields = (fields?: OcrFieldVO[]) => {
  return (fields || []).map((item, index) => ({
    rowKey: `${item.fieldId || item.fieldName || 'field'}-${index}-${Date.now()}`,
    fieldName: item.fieldName || '',
    correctedValue: item.correctedValue || item.rawValue || '',
    originalField: item
  }))
}

const openReview = async (row: OcrJobVO) => {
  if (!hasReviewPermission.value) {
    ElMessage.error('无 OCR 人工复核权限')
    return
  }
  if (!canManualReviewOcr(row.jobStatus)) {
    ElMessage.warning('当前状态不允许人工复核')
    return
  }

  reviewVisible.value = true
  reviewForm.decision = 'APPROVE'
  reviewForm.remark = ''
  reviewForm.correctedFields = []

  const detail = await loadJobDetail(row.jobId)
  reviewForm.correctedFields = buildReviewFields(detail?.fields)
  if (!reviewForm.correctedFields.length) {
    addReviewField()
  }
}

const addReviewField = () => {
  reviewForm.correctedFields.push({
    rowKey: `new-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
    fieldName: '',
    correctedValue: ''
  })
}

const removeReviewField = (index: number) => {
  reviewForm.correctedFields.splice(index, 1)
}

const submitReview = async () => {
  if (!currentJob.value) return

  const valid = await reviewFormRef.value?.validate()
  if (!valid) return

  const correctedFields = reviewForm.correctedFields
    .map((item) => ({
      fieldName: item.fieldName.trim(),
      correctedValue: item.correctedValue
    }))
    .filter((item) => item.fieldName)

  reviewSubmitting.value = true
  try {
    await manualReviewOcrJob(currentJob.value.jobId, {
      requestId: generateRequestId('OCR_REVIEW'),
      decision: reviewForm.decision,
      correctedFields,
      remark: reviewForm.remark.trim()
    })
    ElMessage.success('OCR 人工复核已提交')
    reviewVisible.value = false
    await Promise.all([loadOcrJobs(), loadStatistics()])
    if (detailVisible.value && currentJob.value) {
      await loadJobDetail(currentJob.value.jobId)
    }
  } finally {
    reviewSubmitting.value = false
  }
}

const openReprocess = (row: OcrJobVO) => {
  if (!hasReprocessPermission.value) {
    ElMessage.error('无 OCR 重新执行权限')
    return
  }
  if (!canReprocessOcr(row.jobStatus)) {
    ElMessage.warning('当前状态不允许重新执行')
    return
  }

  currentJob.value = row
  reprocessForm.reason = ''
  reprocessVisible.value = true
}

const submitReprocess = async () => {
  if (!currentJob.value) return

  const valid = await reprocessFormRef.value?.validate()
  if (!valid) return

  await ElMessageBox.confirm('确认重新执行该 OCR 任务吗？', '重新执行确认', {
    type: 'warning',
    confirmButtonText: '重新执行',
    cancelButtonText: '取消'
  })

  reprocessSubmitting.value = true
  try {
    await reprocessOcrJob(currentJob.value.jobId, {
      requestId: generateRequestId('OCR_REPROCESS'),
      reason: reprocessForm.reason.trim()
    })
    ElMessage.success('OCR 任务已重新提交执行')
    reprocessVisible.value = false
    await Promise.all([loadOcrJobs(), loadStatistics()])
    if (detailVisible.value && currentJob.value) {
      await loadJobDetail(currentJob.value.jobId)
    }
  } finally {
    reprocessSubmitting.value = false
  }
}

const openPreview = (row?: Pick<OcrJobVO, 'filePreviewUrl' | 'fileId'> | null) => {
  if (!hasPermission('file:preview')) {
    ElMessage.error('无文件预览权限')
    return
  }

  const previewUrl = row?.filePreviewUrl
  if (!previewUrl) {
    ElMessage.warning('后端未返回文件预览地址')
    return
  }

  if (!row?.fileId) {
    ElMessage.warning('后端未返回文件ID')
    return
  }

  previewFile.value = {
    fileId: row.fileId,
    originalName: `OCR-${row.fileId}`,
    mimeType: '',
    fileSize: 0,
    bizType: 0,
    uploaderId: 0,
    uploaderType: 0,
    accessLevel: 0,
    bindStatus: 0,
    fileStatus: 1,
    previewUrl
  }
  previewVisible.value = true
}

const refreshAll = async () => {
  await Promise.all([loadOcrJobs(), loadStatistics()])
}

onMounted(() => {
  refreshAll()
})
</script>

<template>
  <div class="admin-ocr-page">
    <ElResult
      v-if="!hasAnyPermission"
      icon="warning"
      title="无 OCR 管理权限"
      sub-title="请联系管理员开通 ocr:query、ocr:statistics 等权限"
    />

    <template v-else>
      <ElCard v-if="hasStatisticsPermission" shadow="never" class="statistics-card">
        <template #header>
          <div class="card-header">
            <div>
              <div class="card-title">OCR 统计指标</div>
              <div class="card-desc">展示 OCR 任务总量、成功率和平均质量分</div>
            </div>
            <ElButton :loading="statisticsLoading" @click="loadStatistics">刷新统计</ElButton>
          </div>
        </template>

        <ElSkeleton :loading="statisticsLoading && !statistics" animated :rows="2">
          <div class="statistics-grid">
            <div
              v-for="item in statisticsCards"
              :key="item.label"
              class="statistics-item"
              :class="item.className"
            >
              <div class="statistics-label">{{ item.label }}</div>
              <div class="statistics-value">{{ item.value }}</div>
            </div>
          </div>
        </ElSkeleton>
      </ElCard>

      <ElCard v-if="hasQueryPermission" shadow="never" class="query-card">
        <ElForm :model="queryParams" label-width="92px">
          <ElRow :gutter="16">
            <ElCol :xs="24" :sm="12" :md="8" :lg="6">
              <ElFormItem label="任务编号">
                <ElInput
                  v-model="queryParams.jobNo"
                  clearable
                  placeholder="请输入 OCR 任务编号"
                  @keyup.enter="handleSearch"
                />
              </ElFormItem>
            </ElCol>

            <ElCol :xs="24" :sm="12" :md="8" :lg="6">
              <ElFormItem label="OCR 类型">
                <ElSelect v-model="queryParams.ocrType" clearable placeholder="请选择 OCR 类型">
                  <ElOption
                    v-for="item in OCR_TYPE_OPTIONS"
                    :key="item.value"
                    :label="item.label"
                    :value="item.value"
                  />
                </ElSelect>
              </ElFormItem>
            </ElCol>

            <ElCol :xs="24" :sm="12" :md="8" :lg="6">
              <ElFormItem label="任务状态">
                <ElSelect v-model="queryParams.jobStatus" clearable placeholder="请选择任务状态">
                  <ElOption
                    v-for="item in OCR_JOB_STATUS_OPTIONS"
                    :key="item.value"
                    :label="item.label"
                    :value="item.value"
                  />
                </ElSelect>
              </ElFormItem>
            </ElCol>

            <ElCol :xs="24" :sm="12" :md="8" :lg="6">
              <ElFormItem label="业务类型">
                <ElSelect v-model="queryParams.businessType" clearable placeholder="请选择业务类型">
                  <ElOption
                    v-for="item in OCR_BUSINESS_TYPE_OPTIONS"
                    :key="item.value"
                    :label="item.label"
                    :value="item.value"
                  />
                </ElSelect>
              </ElFormItem>
            </ElCol>

            <ElCol :xs="24" :sm="12" :md="8" :lg="6">
              <ElFormItem label="业务ID">
                <ElInputNumber
                  v-model="queryParams.businessId"
                  :min="1"
                  :controls="false"
                  class="full-width"
                  placeholder="请输入业务ID"
                />
              </ElFormItem>
            </ElCol>

            <ElCol :xs="24" :sm="12" :md="8" :lg="6">
              <ElFormItem label="提交用户">
                <ElInputNumber
                  v-model="queryParams.submitUserId"
                  :min="1"
                  :controls="false"
                  class="full-width"
                  placeholder="请输入用户ID"
                />
              </ElFormItem>
            </ElCol>

            <ElCol :xs="24" :sm="12" :md="8" :lg="6">
              <ElFormItem label="文件ID">
                <ElInputNumber
                  v-model="queryParams.fileId"
                  :min="1"
                  :controls="false"
                  class="full-width"
                  placeholder="请输入文件ID"
                />
              </ElFormItem>
            </ElCol>

            <ElCol :xs="24" :sm="24" :md="16" :lg="12">
              <ElFormItem label="创建时间">
                <ElDatePicker
                  v-model="timeRange"
                  type="datetimerange"
                  range-separator="至"
                  start-placeholder="开始时间"
                  end-placeholder="结束时间"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  class="full-width"
                />
              </ElFormItem>
            </ElCol>

            <ElCol :xs="24" :sm="24" :md="24" :lg="12">
              <ElFormItem label-width="0">
                <ElButton type="primary" :loading="loading" @click="handleSearch">查询</ElButton>
                <ElButton @click="handleReset">重置</ElButton>
              </ElFormItem>
            </ElCol>
          </ElRow>
        </ElForm>
      </ElCard>

      <ElCard v-if="hasQueryPermission" shadow="never">
        <template #header>
          <div class="card-header">
            <div>
              <div class="card-title">OCR 任务管理</div>
              <div class="card-desc">异步 OCR 任务的查询、复核和重新执行</div>
            </div>
            <ElButton :loading="loading" @click="refreshAll">刷新</ElButton>
          </div>
        </template>

        <ElTable v-loading="loading" :data="tableData" border stripe row-key="jobId">
          <ElTableColumn prop="jobId" label="任务ID" width="90" fixed="left" />
          <ElTableColumn prop="jobNo" label="任务编号" min-width="190" show-overflow-tooltip />
          <ElTableColumn label="OCR 类型" width="150">
            <template #default="{ row }">
              {{ getOcrTypeText(row.ocrType, row.ocrTypeText) }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="业务类型" width="140">
            <template #default="{ row }">
              {{ getOcrBusinessTypeText(row.businessType, row.businessTypeText) }}
            </template>
          </ElTableColumn>
          <ElTableColumn prop="businessId" label="业务ID" width="100">
            <template #default="{ row }">{{ formatText(row.businessId) }}</template>
          </ElTableColumn>
          <ElTableColumn prop="fileId" label="文件ID" width="90" />
          <ElTableColumn prop="submitUserId" label="提交用户" width="110" />
          <ElTableColumn label="任务状态" width="130">
            <template #default="{ row }">
              <ElTag :type="getOcrStatusTagType(row.jobStatus)">
                {{ getOcrStatusText(row.jobStatus, row.jobStatusText) }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn label="质量分" width="90">
            <template #default="{ row }">{{ formatDecimal(row.qualityScore, 2) }}</template>
          </ElTableColumn>
          <ElTableColumn prop="provider" label="Provider" width="120">
            <template #default="{ row }">{{ formatText(row.provider) }}</template>
          </ElTableColumn>
          <ElTableColumn label="重试" width="90">
            <template #default="{ row }">
              {{ formatText(row.retryCount) }} / {{ formatText(row.maxRetryCount) }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="创建时间" width="170">
            <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
          </ElTableColumn>
          <ElTableColumn label="更新时间" width="170">
            <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
          </ElTableColumn>
          <ElTableColumn label="操作" width="260" fixed="right">
            <template #default="{ row }">
              <ElButton
                v-if="hasPermission('ocr:query')"
                link
                type="primary"
                @click="openDetail(row)"
              >
                详情
              </ElButton>
              <ElButton
                v-if="
                  hasPermission('ocr:query') && hasPermission('file:preview') && row.filePreviewUrl
                "
                link
                type="primary"
                @click="openPreview(row)"
              >
                预览文件
              </ElButton>
              <ElButton
                v-if="hasPermission('ocr:review') && canManualReviewOcr(row.jobStatus)"
                link
                type="warning"
                @click="openReview(row)"
              >
                人工复核
              </ElButton>
              <ElButton
                v-if="hasPermission('ocr:reprocess') && canReprocessOcr(row.jobStatus)"
                link
                type="danger"
                @click="openReprocess(row)"
              >
                重新执行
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

    <ElDialog v-model="detailVisible" title="OCR 任务详情" width="1080px" destroy-on-close>
      <ElSkeleton :loading="detailLoading && !currentJob" animated :rows="8">
        <template v-if="currentJob">
          <ElDescriptions :column="3" border>
            <ElDescriptionsItem label="任务ID">{{ currentJob.jobId }}</ElDescriptionsItem>
            <ElDescriptionsItem label="任务编号">{{
              formatText(currentJob.jobNo)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="状态">
              <ElTag :type="getOcrStatusTagType(currentJob.jobStatus)">
                {{ getOcrStatusText(currentJob.jobStatus, currentJob.jobStatusText) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="OCR 类型">{{
              getOcrTypeText(currentJob.ocrType, currentJob.ocrTypeText)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="业务类型">{{
              getOcrBusinessTypeText(currentJob.businessType, currentJob.businessTypeText)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="业务ID">{{
              formatText(currentJob.businessId)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="文件ID">{{
              formatText(currentJob.fileId)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="提交用户">{{
              formatText(currentJob.submitUserId)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="重复文件">{{
              currentJob.duplicateFileDetected === 1 ? '是' : '否'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="质量分">{{
              formatDecimal(currentJob.qualityScore, 2)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="Provider">{{
              formatText(currentJob.provider)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="重试次数">
              {{ formatText(currentJob.retryCount) }} / {{ formatText(currentJob.maxRetryCount) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="下次重试">{{
              formatTime(currentJob.nextRetryTime)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="开始时间">{{
              formatTime(currentJob.startTime)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="完成时间">{{
              formatTime(currentJob.finishTime)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="复核管理员">{{
              formatText(currentJob.reviewAdminId)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="复核时间">{{
              formatTime(currentJob.reviewTime)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="版本号">{{
              formatText(currentJob.version)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="错误码">{{
              formatText(currentJob.errorCode)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="错误信息" :span="2">{{
              formatText(currentJob.errorMessage)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="复核备注" :span="3">{{
              formatText(currentJob.reviewRemark)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="质量问题" :span="3">{{
              formatText(currentJob.qualityIssuesJson)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="风险标签" :span="3">{{
              formatText(currentJob.riskLabelsJson)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="文件预览" :span="3">
              <ElButton
                v-if="hasPermission('file:preview') && currentJob.filePreviewUrl"
                link
                type="primary"
                @click="openPreview(currentJob)"
              >
                打开预览
              </ElButton>
              <span v-else>-</span>
            </ElDescriptionsItem>
          </ElDescriptions>

          <div class="section-title">识别字段</div>
          <ElTable :data="currentJob.fields || []" border stripe>
            <ElTableColumn prop="fieldName" label="字段名" width="140" show-overflow-tooltip />
            <ElTableColumn prop="fieldLabel" label="字段标签" width="140" show-overflow-tooltip />
            <ElTableColumn prop="rawValue" label="原始值" min-width="220" show-overflow-tooltip />
            <ElTableColumn
              prop="maskedValue"
              label="脱敏值"
              min-width="180"
              show-overflow-tooltip
            />
            <ElTableColumn
              prop="correctedValue"
              label="人工修正值"
              min-width="180"
              show-overflow-tooltip
            />
            <ElTableColumn label="置信度" width="100">
              <template #default="{ row }">{{ formatDecimal(row.confidence, 2) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="fieldStatusText" label="字段状态" width="120">
              <template #default="{ row }">{{ formatText(row.fieldStatusText) }}</template>
            </ElTableColumn>
            <ElTableColumn label="已验证" width="90">
              <template #default="{ row }">{{ row.verified === 1 ? '是' : '否' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="sortNo" label="排序" width="80" />
          </ElTable>
        </template>
      </ElSkeleton>

      <template #footer>
        <ElButton @click="detailVisible = false">关闭</ElButton>
        <ElButton
          v-if="
            currentJob && hasPermission('ocr:review') && canManualReviewOcr(currentJob.jobStatus)
          "
          type="warning"
          @click="openReview(currentJob)"
        >
          人工复核
        </ElButton>
        <ElButton
          v-if="
            currentJob && hasPermission('ocr:reprocess') && canReprocessOcr(currentJob.jobStatus)
          "
          type="danger"
          @click="openReprocess(currentJob)"
        >
          重新执行
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog v-model="reviewVisible" title="OCR 人工复核" width="920px" destroy-on-close>
      <ElSkeleton :loading="detailLoading && !currentJob" animated :rows="6">
        <ElAlert
          type="warning"
          show-icon
          :closable="false"
          class="dialog-alert"
          title="人工复核会提交修正字段和复核结论，请确认信息准确。"
        />

        <ElForm ref="reviewFormRef" :model="reviewForm" :rules="reviewRules" label-width="100px">
          <ElFormItem label="复核结论" prop="decision">
            <ElRadioGroup v-model="reviewForm.decision">
              <ElRadioButton
                v-for="item in OCR_REVIEW_DECISION_OPTIONS"
                :key="item.value"
                :label="item.value"
              >
                {{ item.label }}
              </ElRadioButton>
            </ElRadioGroup>
          </ElFormItem>

          <ElFormItem label="修正字段">
            <div class="review-field-list">
              <div
                v-for="(item, index) in reviewForm.correctedFields"
                :key="item.rowKey"
                class="review-field-row"
              >
                <ElInput v-model="item.fieldName" placeholder="字段名 fieldName" />
                <ElInput v-model="item.correctedValue" placeholder="人工修正值 correctedValue" />
                <ElButton type="danger" plain @click="removeReviewField(index)">删除</ElButton>
              </div>
              <ElButton type="primary" plain @click="addReviewField">新增字段</ElButton>
            </div>
          </ElFormItem>

          <ElFormItem label="复核备注" prop="remark">
            <ElInput
              v-model="reviewForm.remark"
              type="textarea"
              :rows="4"
              maxlength="500"
              show-word-limit
              placeholder="请输入复核备注"
            />
          </ElFormItem>
        </ElForm>
      </ElSkeleton>

      <template #footer>
        <ElButton :disabled="reviewSubmitting" @click="reviewVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="reviewSubmitting" @click="submitReview">
          提交复核
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog v-model="reprocessVisible" title="重新执行 OCR" width="560px" destroy-on-close>
      <ElAlert
        type="warning"
        show-icon
        :closable="false"
        class="dialog-alert"
        title="重新执行会再次提交 OCR 异步任务，状态将以服务端处理结果为准。"
      />

      <ElForm
        ref="reprocessFormRef"
        :model="reprocessForm"
        :rules="reprocessRules"
        label-width="100px"
      >
        <ElFormItem label="任务编号">
          <ElInput :model-value="currentJob?.jobNo || '-'" disabled />
        </ElFormItem>
        <ElFormItem label="原因" prop="reason">
          <ElInput
            v-model="reprocessForm.reason"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="请输入重新执行原因"
          />
        </ElFormItem>
      </ElForm>

      <template #footer>
        <ElButton :disabled="reprocessSubmitting" @click="reprocessVisible = false">取消</ElButton>
        <ElButton type="danger" :loading="reprocessSubmitting" @click="submitReprocess">
          确认重新执行
        </ElButton>
      </template>
    </ElDialog>

    <FilePreviewDialog v-model="previewVisible" :file="previewFile" />
  </div>
</template>

<style scoped>
.admin-ocr-page {
  padding: 16px;
}

.statistics-card,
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

.card-desc {
  margin-top: 4px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.statistics-grid {
  display: grid;
  grid-template-columns: repeat(9, minmax(120px, 1fr));
  gap: 12px;
}

.statistics-item {
  padding: 16px;
  border-radius: 8px;
  background: var(--el-fill-color-lighter);
}

.statistics-label {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.statistics-value {
  margin-top: 8px;
  color: var(--el-text-color-primary);
  font-size: 22px;
  font-weight: 700;
}

.stat-success .statistics-value {
  color: var(--el-color-success);
}

.stat-danger .statistics-value {
  color: var(--el-color-danger);
}

.stat-warning .statistics-value,
.stat-processing .statistics-value {
  color: var(--el-color-warning);
}

.stat-quality .statistics-value,
.stat-today .statistics-value {
  color: var(--el-color-primary);
}

.full-width {
  width: 100%;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.section-title {
  margin: 18px 0 12px;
  color: var(--el-text-color-primary);
  font-size: 15px;
  font-weight: 600;
}

.dialog-alert {
  margin-bottom: 16px;
}

.review-field-list {
  width: 100%;
}

.review-field-row {
  display: grid;
  grid-template-columns: minmax(160px, 1fr) minmax(220px, 2fr) 72px;
  gap: 10px;
  margin-bottom: 10px;
}

@media (max-width: 1400px) {
  .statistics-grid {
    grid-template-columns: repeat(3, minmax(120px, 1fr));
  }
}
</style>
