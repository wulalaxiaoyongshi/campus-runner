<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { getAdminCancelRequestPageApi, handleAdminCancelRequestApi } from '@/api/adminCancelRequest'
import type {
  AdminCancelRequestHandleAction,
  AdminCancelRequestHandleRequest,
  AdminCancelRequestPageQueryParams,
  AdminCancelRequestPageVO
} from '@/api/adminCancelRequest/types'
import {
  CANCEL_REASON_TYPE_OPTIONS,
  CANCEL_REQUEST_HANDLE_ACTION_OPTIONS,
  CANCEL_REQUEST_HANDLE_CONFIRM_TEXT,
  CANCEL_REQUEST_STATUS_OPTIONS,
  CANCEL_REQUESTER_TYPE_OPTIONS,
  canHandleCancelRequest,
  getCancelReasonTypeText,
  getCancelRequestStatusTagType,
  getCancelRequestStatusText,
  getRequesterTypeText
} from '@/constants/adminCancelRequest'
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

const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref<AdminCancelRequestPageVO[]>([])
const total = ref(0)
const handleVisible = ref(false)
const handleTarget = ref<AdminCancelRequestPageVO | null>(null)
const createTimeRange = ref<[string, string] | []>([])
const handleFormRef = ref<FormInstance>()

const queryParams = reactive<AdminCancelRequestPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  cancelNo: '',
  orderNo: '',
  requesterType: undefined,
  requesterId: undefined,
  cancelReasonType: undefined,
  cancelStatus: undefined,
  beginTime: undefined,
  endTime: undefined
})

const handleForm = reactive<AdminCancelRequestHandleRequest>({
  requestId: '',
  handleAction: 'AGREE',
  handleResult: ''
})

const handleRules: FormRules = {
  handleResult: [
    { required: true, message: '请输入处理结果', trigger: 'blur' },
    { max: 1000, message: '处理结果不能超过 1000 个字符', trigger: 'blur' }
  ]
}

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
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

const loadCancelRequestPage = async () => {
  if (!hasPermission('order-cancel-request:list')) {
    ElMessage.error('无取消申请列表权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true

  try {
    const res = await getAdminCancelRequestPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      cancelNo: queryParams.cancelNo,
      orderNo: queryParams.orderNo,
      requesterType: queryParams.requesterType,
      requesterId: queryParams.requesterId,
      cancelReasonType: queryParams.cancelReasonType,
      cancelStatus: queryParams.cancelStatus,
      beginTime: queryParams.beginTime,
      endTime: queryParams.endTime
    })

    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadCancelRequestPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.cancelNo = ''
  queryParams.orderNo = ''
  queryParams.requesterType = undefined
  queryParams.requesterId = undefined
  queryParams.cancelReasonType = undefined
  queryParams.cancelStatus = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  createTimeRange.value = []

  loadCancelRequestPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadCancelRequestPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadCancelRequestPage()
}

const resetHandleForm = () => {
  handleForm.requestId = ''
  handleForm.handleAction = 'AGREE'
  handleForm.handleResult = ''
  handleTarget.value = null
  handleFormRef.value?.clearValidate()
}

const openHandleDialog = (
  row: AdminCancelRequestPageVO,
  action: AdminCancelRequestHandleAction
) => {
  if (!hasPermission('order-cancel-request:handle')) {
    ElMessage.error('无取消申请处理权限')
    return
  }

  if (!canHandleCancelRequest(row)) {
    ElMessage.warning('当前取消申请状态不允许处理，请刷新后重试')
    return
  }

  handleTarget.value = row
  handleForm.handleAction = action
  handleForm.handleResult = ''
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

const submitHandle = async () => {
  if (!handleTarget.value || submitLoading.value) return

  await handleFormRef.value?.validate()

  if (!handleForm.requestId) {
    handleForm.requestId = createRequestId()
  }

  await ElMessageBox.confirm(
    CANCEL_REQUEST_HANDLE_CONFIRM_TEXT[handleForm.handleAction],
    handleForm.handleAction === 'AGREE' ? '同意取消申请' : '驳回取消申请',
    {
      confirmButtonText: '确认处理',
      cancelButtonText: '取消',
      type: handleForm.handleAction === 'AGREE' ? 'error' : 'warning'
    }
  )

  submitLoading.value = true

  try {
    await handleAdminCancelRequestApi(handleTarget.value.cancelRequestId, {
      requestId: handleForm.requestId,
      handleAction: handleForm.handleAction,
      handleResult: handleForm.handleResult
    })

    ElMessage.success('取消申请处理成功')
    handleForm.requestId = ''
    handleVisible.value = false
    await loadCancelRequestPage()
  } finally {
    submitLoading.value = false
  }
}

onMounted(() => {
  loadCancelRequestPage()
})
</script>

<template>
  <div class="admin-cancel-request-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="申请编号">
              <ElInput
                v-model="queryParams.cancelNo"
                clearable
                placeholder="请输入申请编号"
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
            <ElFormItem label="申请人类型">
              <ElSelect
                v-model="queryParams.requesterType"
                clearable
                placeholder="请选择申请人类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in CANCEL_REQUESTER_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="申请人ID">
              <ElInputNumber
                v-model="queryParams.requesterId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入申请人ID"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="原因类型">
              <ElSelect
                v-model="queryParams.cancelReasonType"
                clearable
                placeholder="请选择原因类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in CANCEL_REASON_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="申请状态">
              <ElSelect
                v-model="queryParams.cancelStatus"
                clearable
                placeholder="请选择申请状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in CANCEL_REQUEST_STATUS_OPTIONS"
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
          <span>取消申请</span>
          <ElButton @click="loadCancelRequestPage">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="cancelRequestId">
        <ElTableColumn prop="cancelNo" label="申请编号" width="170" fixed="left" />
        <ElTableColumn prop="orderNo" label="订单编号" width="170" />

        <ElTableColumn prop="cancelStatus" label="申请状态" width="110">
          <template #default="{ row }">
            <ElTag :type="getCancelRequestStatusTagType(row.cancelStatus)">
              {{ getCancelRequestStatusText(row) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="requesterType" label="申请人" width="150">
          <template #default="{ row }">
            {{ getRequesterTypeText(row) }}：{{ row.requesterId || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="runnerId" label="跑腿员ID" width="110">
          <template #default="{ row }">
            {{ row.runnerId || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="cancelReasonType" label="原因类型" width="130">
          <template #default="{ row }">
            {{ getCancelReasonTypeText(row) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="cancelReason" label="取消原因" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.cancelReason || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="orderStatus" label="订单状态" width="130">
          <template #default="{ row }">
            <ElTag :type="getOrderStatusTagType(row.orderStatus)">
              {{ getOrderStatusText(row) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="payStatus" label="支付状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getPayStatusTagType(row.payStatus)">
              {{ getPayStatusText(row) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="fundStatus" label="资金状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getFundStatusTagType(row.fundStatus)">
              {{ getFundStatusText(row) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="handleResult" label="处理结果" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.handleResult || '-' }}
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

        <ElTableColumn label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('order-cancel-request:handle')"
              link
              type="danger"
              :disabled="!canHandleCancelRequest(row)"
              @click="openHandleDialog(row, 'AGREE')"
            >
              同意
            </ElButton>
            <ElButton
              v-if="hasPermission('order-cancel-request:handle')"
              link
              type="primary"
              :disabled="!canHandleCancelRequest(row)"
              @click="openHandleDialog(row, 'REJECT')"
            >
              驳回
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

    <ElDialog
      v-model="handleVisible"
      :title="handleForm.handleAction === 'AGREE' ? '同意取消申请' : '驳回取消申请'"
      width="560px"
      destroy-on-close
      @closed="handleDialogClosed"
    >
      <ElAlert
        :title="CANCEL_REQUEST_HANDLE_CONFIRM_TEXT[handleForm.handleAction]"
        :type="handleForm.handleAction === 'AGREE' ? 'error' : 'warning'"
        show-icon
        :closable="false"
        class="mb-16px"
      />

      <ElDescriptions v-if="handleTarget" :column="1" border class="mb-16px">
        <ElDescriptionsItem label="申请编号">
          {{ handleTarget.cancelNo }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="订单编号">
          {{ handleTarget.orderNo }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="取消原因">
          {{ getCancelReasonTypeText(handleTarget) }} / {{ handleTarget.cancelReason || '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="订单当前状态">
          {{ getOrderStatusText(handleTarget) }}
        </ElDescriptionsItem>
      </ElDescriptions>

      <ElForm ref="handleFormRef" :model="handleForm" :rules="handleRules" label-width="100px">
        <ElFormItem label="处理动作">
          <ElSelect v-model="handleForm.handleAction" disabled class="w-[100%]">
            <ElOption
              v-for="item in CANCEL_REQUEST_HANDLE_ACTION_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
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
        <ElButton
          :type="handleForm.handleAction === 'AGREE' ? 'danger' : 'primary'"
          :loading="submitLoading"
          @click="submitHandle"
        >
          确认处理
        </ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.admin-cancel-request-page {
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
