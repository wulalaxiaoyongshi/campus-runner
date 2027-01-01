<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  feedbackComplaintAiAnalysis,
  generateComplaintAiAnalysis,
  getAdminComplaintDetailApi,
  getAdminComplaintPageApi,
  getComplaintAiAnalysis,
  handleAdminComplaintApi,
  regenerateComplaintAiAnalysis
} from '@/api/adminComplaint'
import type {
  AdminComplaintDetailVO,
  AdminComplaintHandleAction,
  AdminComplaintHandleRequest,
  AdminComplaintPageQueryParams,
  AdminComplaintPageVO,
  AiComplaintAnalysisVO,
  ComplaintEvidenceVO
} from '@/api/adminComplaint/types'
import type { AdminFileVO } from '@/api/adminFile/types'
import {
  COMPLAINT_HANDLE_ACTION_OPTIONS,
  COMPLAINT_HANDLE_CONFIRM_TEXT,
  COMPLAINT_STATUS_OPTIONS,
  COMPLAINT_TYPE_OPTIONS,
  canHandleComplaint,
  getComplaintStatusTagType,
  getComplaintStatusText,
  getComplaintTypeText
} from '@/constants/adminComplaint'
import {
  getFundStatusTagType,
  getFundStatusText,
  getOrderStatusTagType,
  getOrderStatusText,
  getPayStatusTagType,
  getPayStatusText
} from '@/constants/adminOrder'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'
import FilePreviewDialog from '@/views/AdminFile/components/FilePreviewDialog.vue'

const loading = ref(false)
const detailLoading = ref(false)
const submitLoading = ref(false)
const tableData = ref<AdminComplaintPageVO[]>([])
const total = ref(0)

const detailVisible = ref(false)
const handleVisible = ref(false)
const previewVisible = ref(false)
const currentComplaintId = ref<number | null>(null)
const currentComplaint = ref<AdminComplaintDetailVO | null>(null)
const handleTarget = ref<AdminComplaintPageVO | AdminComplaintDetailVO | null>(null)
const previewFile = ref<AdminFileVO | null>(null)
const aiAnalysis = ref<AiComplaintAnalysisVO | null>(null)
const aiAnalysisLoading = ref(false)
const aiAnalysisSubmitting = ref(false)
const createTimeRange = ref<[string, string] | []>([])
const handleFormRef = ref<FormInstance>()

const queryParams = reactive<AdminComplaintPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  complaintNo: '',
  orderNo: '',
  userId: undefined,
  runnerId: undefined,
  complaintType: undefined,
  complaintStatus: undefined,
  beginTime: undefined,
  endTime: undefined
})

const handleForm = reactive<AdminComplaintHandleRequest>({
  requestId: '',
  handleAction: 'REFUND',
  refundAmount: undefined,
  handleResult: ''
})

const handleRules: FormRules = {
  handleResult: [
    { required: true, message: '请输入处理结果', trigger: 'blur' },
    { max: 1000, message: '处理结果不能超过 1000 个字符', trigger: 'blur' }
  ]
}

const handleTitle = computed(() => {
  return (
    COMPLAINT_HANDLE_ACTION_OPTIONS.find((item) => item.value === handleForm.handleAction)?.label ||
    '处理投诉'
  )
})

const handleConfirmText = computed(() => COMPLAINT_HANDLE_CONFIRM_TEXT[handleForm.handleAction])

const formatMoney = (value?: number | string | null) => {
  if (value === undefined || value === null || value === '') return '-'

  const numberValue = Number(value)
  return Number.isFinite(numberValue) ? `¥${numberValue.toFixed(2)}` : '-'
}

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const getFullRefundAmount = (row: AdminComplaintPageVO | AdminComplaintDetailVO) => {
  return 'orderAmount' in row ? row.orderAmount : undefined
}

const formatFullRefundAmount = (value?: number | string | null) => {
  return value === undefined || value === null || value === ''
    ? '后端按订单金额全额退款'
    : formatMoney(value)
}

const syncTimeRangeToQuery = () => {
  if (Array.isArray(createTimeRange.value) && createTimeRange.value.length === 2) {
    queryParams.beginTime = createTimeRange.value[0]
    queryParams.endTime = createTimeRange.value[1]
  } else {
    queryParams.beginTime = undefined
    queryParams.endTime = undefined
  }
}

const loadComplaintPage = async () => {
  if (!hasPermission('complaint:list')) {
    ElMessage.error('无投诉列表权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true

  try {
    const res = await getAdminComplaintPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      complaintNo: queryParams.complaintNo,
      orderNo: queryParams.orderNo,
      userId: queryParams.userId,
      runnerId: queryParams.runnerId,
      complaintType: queryParams.complaintType,
      complaintStatus: queryParams.complaintStatus,
      beginTime: queryParams.beginTime,
      endTime: queryParams.endTime
    })

    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const loadComplaintDetail = async (complaintId = currentComplaintId.value) => {
  if (!complaintId) return null

  if (!hasPermission('complaint:detail')) {
    ElMessage.error('无投诉详情权限')
    return null
  }

  detailLoading.value = true

  try {
    const res = await getAdminComplaintDetailApi(complaintId)
    currentComplaint.value = res.data || null
    currentComplaintId.value = complaintId
    return currentComplaint.value
  } finally {
    detailLoading.value = false
  }
}

const loadComplaintAiAnalysis = async (complaintId = currentComplaintId.value) => {
  if (!complaintId || !hasPermission('complaint:ai-analysis')) return

  aiAnalysisLoading.value = true
  try {
    const res = await getComplaintAiAnalysis(complaintId)
    aiAnalysis.value = res.data || null
  } catch {
    aiAnalysis.value = null
  } finally {
    aiAnalysisLoading.value = false
  }
}

const handleGenerateAiAnalysis = async () => {
  if (!currentComplaintId.value || aiAnalysisSubmitting.value) return

  aiAnalysisSubmitting.value = true
  try {
    const requestId = createRequestId()
    const res = await generateComplaintAiAnalysis(currentComplaintId.value, { requestId })
    aiAnalysis.value = res.data || null
    ElMessage.success('AI 辅助分析已生成')
  } finally {
    aiAnalysisSubmitting.value = false
  }
}

const handleRegenerateAiAnalysis = async () => {
  if (!currentComplaintId.value || aiAnalysisSubmitting.value) return

  await ElMessageBox.confirm('确认重新生成投诉 AI 辅助分析？', '重新生成确认', {
    confirmButtonText: '重新生成',
    cancelButtonText: '取消',
    type: 'warning'
  })

  aiAnalysisSubmitting.value = true
  try {
    const requestId = createRequestId()
    const res = await regenerateComplaintAiAnalysis(currentComplaintId.value, { requestId })
    aiAnalysis.value = res.data || null
    ElMessage.success('AI 辅助分析已更新')
  } finally {
    aiAnalysisSubmitting.value = false
  }
}

const handleFeedbackAiAnalysis = async (
  feedbackType: 'ACCURATE' | 'PARTIALLY_ACCURATE' | 'INACCURATE' | 'UNSAFE'
) => {
  if (!aiAnalysis.value?.analysisId) return

  await feedbackComplaintAiAnalysis(aiAnalysis.value.analysisId, {
    feedbackType,
    comment: ''
  })
  ElMessage.success('反馈已提交')
}

const refreshComplaintDetail = async () => {
  await loadComplaintDetail()
  await loadComplaintAiAnalysis()
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadComplaintPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.complaintNo = ''
  queryParams.orderNo = ''
  queryParams.userId = undefined
  queryParams.runnerId = undefined
  queryParams.complaintType = undefined
  queryParams.complaintStatus = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  createTimeRange.value = []

  loadComplaintPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadComplaintPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadComplaintPage()
}

const handleViewDetail = async (row: AdminComplaintPageVO) => {
  detailVisible.value = true
  currentComplaint.value = null
  aiAnalysis.value = null
  currentComplaintId.value = row.complaintId
  await loadComplaintDetail(row.complaintId)
  await loadComplaintAiAnalysis(row.complaintId)
}

const resetHandleForm = () => {
  handleForm.requestId = ''
  handleForm.handleAction = 'REFUND'
  handleForm.refundAmount = undefined
  handleForm.handleResult = ''
  handleTarget.value = null
  handleFormRef.value?.clearValidate()
}

const handleOpenHandleDialog = async (
  row: AdminComplaintPageVO | AdminComplaintDetailVO,
  action: AdminComplaintHandleAction
) => {
  if (!hasPermission('complaint:handle')) {
    ElMessage.error('无投诉处理权限')
    return
  }

  if (!canHandleComplaint(row)) {
    ElMessage.warning('当前投诉状态不允许处理，请刷新后重试')
    return
  }

  let target: AdminComplaintPageVO | AdminComplaintDetailVO | null = row

  if (
    hasPermission('complaint:detail') &&
    (!currentComplaint.value || currentComplaint.value.complaintId !== row.complaintId)
  ) {
    target = await loadComplaintDetail(row.complaintId)
  }

  if (!target) return

  handleTarget.value = target
  handleForm.handleAction = action
  handleForm.handleResult = ''
  handleForm.refundAmount = action === 'REFUND' ? getFullRefundAmount(target) : undefined
  handleForm.requestId = createRequestId()
  handleVisible.value = true
}

const handleDialogClosed = () => {
  resetHandleForm()
}

const handleHandleResultInput = () => {
  if (handleVisible.value && !submitLoading.value) {
    handleForm.requestId = ''
  }
}

const handleSubmit = async () => {
  if (!handleTarget.value || submitLoading.value) return

  await handleFormRef.value?.validate()

  if (!handleForm.requestId) {
    handleForm.requestId = createRequestId()
  }

  await ElMessageBox.confirm(handleConfirmText.value, handleTitle.value, {
    confirmButtonText: '确认处理',
    cancelButtonText: '取消',
    type: handleForm.handleAction === 'REJECT' ? 'warning' : 'error'
  })

  submitLoading.value = true

  try {
    await handleAdminComplaintApi(handleTarget.value.complaintId, {
      requestId: handleForm.requestId,
      handleAction: handleForm.handleAction,
      refundAmount: handleForm.handleAction === 'REFUND' ? handleForm.refundAmount : undefined,
      handleResult: handleForm.handleResult
    })

    ElMessage.success('投诉处理成功')
    handleForm.requestId = ''
    handleVisible.value = false
    await loadComplaintPage()

    if (detailVisible.value && currentComplaintId.value) {
      await loadComplaintDetail(currentComplaintId.value)
    }
  } finally {
    submitLoading.value = false
  }
}

const handlePreviewEvidence = (evidence: ComplaintEvidenceVO) => {
  previewFile.value = {
    fileId: evidence.fileId,
    originalName: `投诉证据-${evidence.fileId}`,
    mimeType: '',
    fileSize: 0,
    bizType: 0,
    uploaderId: evidence.uploaderId || 0,
    uploaderType: evidence.uploaderType || 0,
    accessLevel: 0,
    bindStatus: 0,
    fileStatus: 1,
    createTime: evidence.createTime,
    previewUrl: evidence.previewUrl
  }
  previewVisible.value = true
}

onMounted(() => {
  loadComplaintPage()
})
</script>

<template>
  <div class="admin-complaint-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="投诉编号">
              <ElInput
                v-model="queryParams.complaintNo"
                clearable
                placeholder="请输入投诉编号"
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
            <ElFormItem label="跑腿员ID">
              <ElInputNumber
                v-model="queryParams.runnerId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入跑腿员ID"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="投诉类型">
              <ElSelect
                v-model="queryParams.complaintType"
                clearable
                placeholder="请选择投诉类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in COMPLAINT_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="投诉状态">
              <ElSelect
                v-model="queryParams.complaintStatus"
                clearable
                placeholder="请选择投诉状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in COMPLAINT_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="学校ID">
              <ElInputNumber
                v-model="queryParams.schoolId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入学校ID"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="校区ID">
              <ElInputNumber
                v-model="queryParams.campusId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入校区ID"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="24" :md="16" :lg="12">
            <ElFormItem label="创建时间">
              <ElDatePicker
                v-model="createTimeRange"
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
              <ElButton type="primary" @click="handleSearch">查询</ElButton>
              <ElButton @click="handleReset">重置</ElButton>
            </ElFormItem>
          </ElCol>
        </ElRow>
      </ElForm>
    </ElCard>

    <ElCard shadow="never">
      <template #header>
        <div class="card-header">
          <span>投诉管理</span>
          <ElButton @click="loadComplaintPage">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="complaintId">
        <ElTableColumn prop="complaintNo" label="投诉编号" width="170" fixed="left" />
        <ElTableColumn prop="orderNo" label="订单编号" width="170" />

        <ElTableColumn prop="complaintType" label="投诉类型" width="130">
          <template #default="{ row }">
            {{ getComplaintTypeText(row) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="complaintStatus" label="状态" width="110">
          <template #default="{ row }">
            <ElTag :type="getComplaintStatusTagType(row.complaintStatus)">
              {{ getComplaintStatusText(row) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn
          prop="complaintContent"
          label="投诉内容"
          min-width="220"
          show-overflow-tooltip
        >
          <template #default="{ row }">
            {{ row.complaintContent || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="userId" label="用户ID" width="100" />
        <ElTableColumn prop="runnerId" label="跑腿员ID" width="110">
          <template #default="{ row }">
            {{ row.runnerId || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="refundAmount" label="退款金额" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.refundAmount) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="penaltyAmount" label="处罚金额" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.penaltyAmount) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.createTime) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="handleTime" label="处理时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.handleTime) }}
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('complaint:detail')"
              link
              type="primary"
              @click="handleViewDetail(row)"
            >
              详情
            </ElButton>
            <ElDropdown
              v-if="hasPermission('complaint:handle')"
              :disabled="!canHandleComplaint(row)"
              trigger="click"
            >
              <ElButton link type="danger" :disabled="!canHandleComplaint(row)">处理</ElButton>
              <template #dropdown>
                <ElDropdownMenu>
                  <ElDropdownItem
                    v-for="item in COMPLAINT_HANDLE_ACTION_OPTIONS"
                    :key="item.value"
                    @click="handleOpenHandleDialog(row, item.value)"
                  >
                    {{ item.label }}
                  </ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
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

    <ElDrawer
      v-model="detailVisible"
      title="投诉详情"
      size="720px"
      destroy-on-close
      @closed="currentComplaint = null"
    >
      <div v-loading="detailLoading">
        <template v-if="currentComplaint">
          <ElDescriptions title="投诉信息" :column="2" border>
            <ElDescriptionsItem label="投诉编号">
              {{ currentComplaint.complaintNo }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="订单编号">
              {{ currentComplaint.orderNo }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="投诉类型">
              {{ getComplaintTypeText(currentComplaint) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="投诉状态">
              <ElTag :type="getComplaintStatusTagType(currentComplaint.complaintStatus)">
                {{ getComplaintStatusText(currentComplaint) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="用户ID">
              {{ currentComplaint.userId }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="跑腿员ID">
              {{ currentComplaint.runnerId || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="投诉内容" :span="2">
              {{ currentComplaint.complaintContent || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="处理结果" :span="2">
              {{ currentComplaint.handleResult || '-' }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElDescriptions title="订单状态与资金" :column="2" border class="mt-16px">
            <ElDescriptionsItem label="订单状态">
              <ElTag :type="getOrderStatusTagType(currentComplaint.orderStatus)">
                {{ getOrderStatusText(currentComplaint) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="支付状态">
              <ElTag :type="getPayStatusTagType(currentComplaint.payStatus)">
                {{ getPayStatusText(currentComplaint) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="资金状态">
              <ElTag :type="getFundStatusTagType(currentComplaint.fundStatus)">
                {{ getFundStatusText(currentComplaint) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="订单金额">
              {{ formatMoney(currentComplaint.orderAmount) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="跑腿员收入">
              {{ formatMoney(currentComplaint.runnerIncomeAmount) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="平台佣金">
              {{ formatMoney(currentComplaint.platformCommissionAmount) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="创建时间">
              {{ formatTime(currentComplaint.createTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="处理时间">
              {{ formatTime(currentComplaint.handleTime) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElCard shadow="never" class="mt-16px">
            <template #header>
              <div class="card-header">
                <span>投诉证据</span>
              </div>
            </template>

            <ElEmpty
              v-if="!currentComplaint.evidences || currentComplaint.evidences.length === 0"
              description="暂无投诉证据"
            />
            <ElTable v-else :data="currentComplaint.evidences" border row-key="evidenceId">
              <ElTableColumn prop="evidenceTypeText" label="证据类型" width="120">
                <template #default="{ row }">
                  {{ row.evidenceTypeText || row.evidenceType || '-' }}
                </template>
              </ElTableColumn>
              <ElTableColumn
                prop="evidenceRemark"
                label="备注"
                min-width="180"
                show-overflow-tooltip
              >
                <template #default="{ row }">
                  {{ row.evidenceRemark || '-' }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="uploaderId" label="上传人" width="110">
                <template #default="{ row }">
                  {{ row.uploaderId || '-' }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="createTime" label="上传时间" width="170">
                <template #default="{ row }">
                  {{ formatTime(row.createTime) }}
                </template>
              </ElTableColumn>
              <ElTableColumn label="操作" width="90">
                <template #default="{ row }">
                  <ElButton link type="primary" @click="handlePreviewEvidence(row)">预览</ElButton>
                </template>
              </ElTableColumn>
            </ElTable>
          </ElCard>

          <ElCard
            v-if="hasPermission('complaint:ai-analysis')"
            v-loading="aiAnalysisLoading"
            shadow="never"
            class="mt-16px"
          >
            <template #header>
              <div class="card-header">
                <span>AI 辅助分析</span>
                <div>
                  <ElButton
                    v-if="!aiAnalysis"
                    type="primary"
                    :loading="aiAnalysisSubmitting"
                    @click="handleGenerateAiAnalysis"
                  >
                    生成分析
                  </ElButton>
                  <ElButton
                    v-else
                    :loading="aiAnalysisSubmitting"
                    @click="handleRegenerateAiAnalysis"
                  >
                    重新生成
                  </ElButton>
                </div>
              </div>
            </template>

            <ElAlert
              title="AI 结果仅供管理员辅助判断，最终处理由人工确认；不得自动执行退款、处罚或封禁。"
              type="warning"
              show-icon
              :closable="false"
              class="mb-12px"
            />
            <ElEmpty v-if="!aiAnalysis" description="暂无 AI 辅助分析" />
            <template v-else>
              <ElDescriptions :column="1" border>
                <ElDescriptionsItem label="摘要">{{
                  aiAnalysis.summary || '-'
                }}</ElDescriptionsItem>
                <ElDescriptionsItem label="建议投诉类型">
                  {{
                    getComplaintTypeText({
                      complaintType: aiAnalysis.suggestedComplaintType
                    })
                  }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="关键问题">
                  {{ aiAnalysis.keyIssues?.join('、') || '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="缺失证据">
                  {{ aiAnalysis.missingEvidence?.join('、') || '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="风险信号">
                  {{ aiAnalysis.riskSignals?.join('、') || '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="建议动作">
                  {{ aiAnalysis.recommendedActions?.join('、') || '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="建议处理文案">
                  {{ aiAnalysis.suggestedText || '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="置信度">
                  {{ aiAnalysis.confidence ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="免责声明">
                  {{ aiAnalysis.disclaimer || 'AI 结果可能不准确，请人工复核。' }}
                </ElDescriptionsItem>
              </ElDescriptions>
              <div class="mt-12px">
                <ElButton @click="handleFeedbackAiAnalysis('ACCURATE')">准确</ElButton>
                <ElButton @click="handleFeedbackAiAnalysis('PARTIALLY_ACCURATE')"
                  >部分准确</ElButton
                >
                <ElButton @click="handleFeedbackAiAnalysis('INACCURATE')">不准确</ElButton>
                <ElButton type="danger" @click="handleFeedbackAiAnalysis('UNSAFE')"
                  >不安全</ElButton
                >
              </div>
            </template>
          </ElCard>
        </template>

        <ElEmpty v-else-if="!detailLoading" description="暂无详情" />
      </div>

      <template #footer>
        <ElButton @click="detailVisible = false">关闭</ElButton>
        <ElButton @click="refreshComplaintDetail">刷新详情</ElButton>
        <ElDropdown
          v-if="currentComplaint && hasPermission('complaint:handle')"
          :disabled="!canHandleComplaint(currentComplaint)"
          trigger="click"
        >
          <ElButton type="danger" :disabled="!canHandleComplaint(currentComplaint)"
            >处理投诉</ElButton
          >
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem
                v-for="item in COMPLAINT_HANDLE_ACTION_OPTIONS"
                :key="item.value"
                @click="handleOpenHandleDialog(currentComplaint, item.value)"
              >
                {{ item.label }}
              </ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>
      </template>
    </ElDrawer>

    <ElDialog
      v-model="handleVisible"
      :title="handleTitle"
      width="560px"
      destroy-on-close
      @closed="handleDialogClosed"
    >
      <ElAlert
        :title="handleConfirmText"
        :type="
          handleForm.handleAction === 'REFUND' || handleForm.handleAction === 'CLOSE'
            ? 'error'
            : 'warning'
        "
        show-icon
        :closable="false"
        class="mb-16px"
      />

      <ElForm ref="handleFormRef" :model="handleForm" :rules="handleRules" label-width="100px">
        <ElFormItem label="处理动作">
          <ElSelect v-model="handleForm.handleAction" disabled class="w-[100%]">
            <ElOption
              v-for="item in COMPLAINT_HANDLE_ACTION_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>

        <ElFormItem v-if="handleForm.handleAction === 'REFUND'" label="退款金额">
          <ElInput :model-value="formatFullRefundAmount(handleForm.refundAmount)" disabled />
        </ElFormItem>

        <ElFormItem label="处理结果" prop="handleResult">
          <ElInput
            v-model="handleForm.handleResult"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
            placeholder="请输入处理结果"
            @input="handleHandleResultInput"
          />
        </ElFormItem>
      </ElForm>

      <template #footer>
        <ElButton :disabled="submitLoading" @click="handleVisible = false">取消</ElButton>
        <ElButton type="danger" :loading="submitLoading" @click="handleSubmit">确认处理</ElButton>
      </template>
    </ElDialog>

    <FilePreviewDialog v-model="previewVisible" :file="previewFile" />
  </div>
</template>

<style scoped>
.admin-complaint-page {
  padding: 16px;
}

.query-card {
  margin-bottom: 16px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.pagination-wrapper {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
