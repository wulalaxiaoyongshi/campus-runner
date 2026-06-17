<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  approveAdminWithdrawApi,
  getAdminWithdrawDetailApi,
  getAdminWithdrawPageApi,
  rejectAdminWithdrawApi
} from '@/api/adminWithdraw'
import type {
  AdminWithdrawDetailVO,
  AdminWithdrawPageQueryParams,
  AdminWithdrawPageVO
} from '@/api/adminWithdraw/types'
import {
  WITHDRAW_ACCOUNT_TYPE_OPTIONS,
  WITHDRAW_STATUS_OPTIONS,
  canAuditWithdraw,
  formatMoney,
  formatNullableText,
  getOptionLabel,
  getWithdrawStatusTagType
} from '@/constants/adminWithdraw'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const loading = ref(false)
const loadError = ref(false)
const detailLoading = ref(false)
const approveSubmitting = ref(false)
const rejectSubmitting = ref(false)
const tableData = ref<AdminWithdrawPageVO[]>([])
const total = ref(0)
const createTimeRange = ref<[string, string] | []>([])

const detailVisible = ref(false)
const approveVisible = ref(false)
const rejectVisible = ref(false)
const currentDetail = ref<AdminWithdrawDetailVO | null>(null)
const currentTarget = ref<AdminWithdrawPageVO | AdminWithdrawDetailVO | null>(null)
const approveFormRef = ref<FormInstance>()
const rejectFormRef = ref<FormInstance>()

const queryParams = reactive<AdminWithdrawPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  withdrawNo: '',
  userId: undefined,
  walletId: undefined,
  withdrawStatus: undefined,
  withdrawAccountType: undefined,
  auditUser: undefined,
  beginTime: undefined,
  endTime: undefined
})

const approveForm = reactive({
  requestId: '',
  remark: '已确认完成线下打款'
})

const rejectForm = reactive({
  requestId: '',
  rejectReason: ''
})

const approveRules: FormRules = {
  remark: [{ max: 255, message: '审核备注不能超过255位', trigger: 'blur' }]
}

const rejectRules: FormRules = {
  rejectReason: [
    { required: true, message: '请输入拒绝原因', trigger: 'blur' },
    { max: 255, message: '拒绝原因不能超过255位', trigger: 'blur' }
  ]
}

const detailTitle = computed(() => {
  return currentDetail.value?.withdrawNo
    ? `提现详情：${currentDetail.value.withdrawNo}`
    : '提现详情'
})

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

const loadWithdrawPage = async () => {
  if (!hasPermission('withdraw:list')) {
    ElMessage.error('无提现列表权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true
  loadError.value = false

  try {
    const res = await getAdminWithdrawPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      withdrawNo: queryParams.withdrawNo,
      userId: queryParams.userId,
      walletId: queryParams.walletId,
      withdrawStatus: queryParams.withdrawStatus,
      withdrawAccountType: queryParams.withdrawAccountType,
      auditUser: queryParams.auditUser,
      beginTime: queryParams.beginTime,
      endTime: queryParams.endTime
    })

    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

const loadWithdrawDetail = async (withdrawId: number) => {
  if (!hasPermission('withdraw:detail')) {
    ElMessage.error('无提现详情权限')
    return null
  }

  detailLoading.value = true

  try {
    const res = await getAdminWithdrawDetailApi(withdrawId)
    currentDetail.value = res.data || null
    return currentDetail.value
  } finally {
    detailLoading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadWithdrawPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.withdrawNo = ''
  queryParams.userId = undefined
  queryParams.walletId = undefined
  queryParams.withdrawStatus = undefined
  queryParams.withdrawAccountType = undefined
  queryParams.auditUser = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  createTimeRange.value = []
  loadWithdrawPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadWithdrawPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadWithdrawPage()
}

const handleViewDetail = async (row: AdminWithdrawPageVO) => {
  detailVisible.value = true
  currentDetail.value = null
  await loadWithdrawDetail(row.withdrawId)
}

const openApproveDialog = (row?: AdminWithdrawPageVO | AdminWithdrawDetailVO | null) => {
  if (!hasPermission('withdraw:audit')) {
    ElMessage.error('无提现审核权限')
    return
  }

  const target = row || currentDetail.value
  if (!target || !canAuditWithdraw(target.withdrawStatus)) {
    ElMessage.warning('当前提现状态不允许审核，请刷新后重试')
    return
  }

  currentTarget.value = target
  approveForm.requestId = createRequestId()
  approveForm.remark = '已确认完成线下打款'
  approveVisible.value = true
}

const openRejectDialog = (row?: AdminWithdrawPageVO | AdminWithdrawDetailVO | null) => {
  if (!hasPermission('withdraw:audit')) {
    ElMessage.error('无提现审核权限')
    return
  }

  const target = row || currentDetail.value
  if (!target || !canAuditWithdraw(target.withdrawStatus)) {
    ElMessage.warning('当前提现状态不允许审核，请刷新后重试')
    return
  }

  currentTarget.value = target
  rejectForm.requestId = createRequestId()
  rejectForm.rejectReason = ''
  rejectVisible.value = true
}

const clearApproveRequestIdOnChange = () => {
  if (approveVisible.value && !approveSubmitting.value) {
    approveForm.requestId = ''
  }
}

const clearRejectRequestIdOnChange = () => {
  if (rejectVisible.value && !rejectSubmitting.value) {
    rejectForm.requestId = ''
  }
}

const resetApproveForm = () => {
  approveForm.requestId = ''
  approveForm.remark = '已确认完成线下打款'
  approveFormRef.value?.clearValidate()
}

const resetRejectForm = () => {
  rejectForm.requestId = ''
  rejectForm.rejectReason = ''
  rejectFormRef.value?.clearValidate()
}

const refreshAfterAudit = async () => {
  await loadWithdrawPage()

  if (detailVisible.value && currentDetail.value) {
    await loadWithdrawDetail(currentDetail.value.withdrawId)
  }
}

const submitApprove = async () => {
  if (!currentTarget.value || approveSubmitting.value) return

  await approveFormRef.value?.validate()

  if (!approveForm.requestId) {
    approveForm.requestId = createRequestId()
  }

  await ElMessageBox.confirm(
    '请确认已经完成线下打款。审核通过后该提现将进入成功状态，并生成对应钱包流水。',
    '确认提现审核通过',
    {
      confirmButtonText: '已完成线下打款',
      cancelButtonText: '取消',
      type: 'warning'
    }
  )

  approveSubmitting.value = true

  try {
    const res = await approveAdminWithdrawApi(currentTarget.value.withdrawId, {
      requestId: approveForm.requestId,
      remark: approveForm.remark
    })

    ElMessage.success(res.data?.withdrawStatusText || '提现审核通过成功')
    approveForm.requestId = ''
    approveVisible.value = false
    await refreshAfterAudit()
  } finally {
    approveSubmitting.value = false
  }
}

const submitReject = async () => {
  if (!currentTarget.value || rejectSubmitting.value) return

  await rejectFormRef.value?.validate()

  if (!rejectForm.requestId) {
    rejectForm.requestId = createRequestId()
  }

  await ElMessageBox.confirm(
    '拒绝后将解冻提现金额并退回钱包可用余额，确认继续吗？',
    '拒绝提现申请',
    {
      confirmButtonText: '确认拒绝',
      cancelButtonText: '取消',
      type: 'warning'
    }
  )

  rejectSubmitting.value = true

  try {
    const res = await rejectAdminWithdrawApi(currentTarget.value.withdrawId, {
      requestId: rejectForm.requestId,
      rejectReason: rejectForm.rejectReason.trim()
    })

    ElMessage.success(res.data?.withdrawStatusText || '提现审核拒绝成功')
    rejectForm.requestId = ''
    rejectVisible.value = false
    await refreshAfterAudit()
  } finally {
    rejectSubmitting.value = false
  }
}

onMounted(() => {
  loadWithdrawPage()
})
</script>

<template>
  <div class="admin-withdraw-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="提现编号">
              <ElInput
                v-model="queryParams.withdrawNo"
                clearable
                placeholder="请输入提现编号"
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
            <ElFormItem label="钱包ID">
              <ElInputNumber
                v-model="queryParams.walletId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入钱包ID"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="提现状态">
              <ElSelect
                v-model="queryParams.withdrawStatus"
                clearable
                placeholder="请选择提现状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in WITHDRAW_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="账户类型">
              <ElSelect
                v-model="queryParams.withdrawAccountType"
                clearable
                placeholder="请选择账户类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in WITHDRAW_ACCOUNT_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="审核人ID">
              <ElInputNumber
                v-model="queryParams.auditUser"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入审核人ID"
              />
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
          <span>提现管理</span>
          <ElButton :loading="loading" @click="loadWithdrawPage">刷新</ElButton>
        </div>
      </template>

      <ElAlert
        v-if="loadError"
        title="提现列表加载失败"
        type="error"
        show-icon
        :closable="false"
        class="mb-16px"
      >
        <template #default>
          <ElButton link type="primary" @click="loadWithdrawPage">重新加载</ElButton>
        </template>
      </ElAlert>

      <ElTable v-loading="loading" :data="tableData" border row-key="withdrawId">
        <ElTableColumn prop="withdrawNo" label="提现编号" width="170" fixed="left" />
        <ElTableColumn prop="userId" label="用户ID" width="100" />
        <ElTableColumn prop="walletId" label="钱包ID" width="100" />
        <ElTableColumn prop="withdrawAmount" label="提现金额" width="120">
          <template #default="{ row }">{{ formatMoney(row.withdrawAmount) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="withdrawFee" label="手续费" width="110">
          <template #default="{ row }">{{ formatMoney(row.withdrawFee) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="actualArrivalAmount" label="实际到账" width="120">
          <template #default="{ row }">{{ formatMoney(row.actualArrivalAmount) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="withdrawAccountType" label="账户类型" width="120">
          <template #default="{ row }">
            {{
              row.withdrawAccountTypeText ||
              getOptionLabel(WITHDRAW_ACCOUNT_TYPE_OPTIONS, row.withdrawAccountType)
            }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="accountName" label="收款人" width="120">
          <template #default="{ row }">{{ formatNullableText(row.accountName) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="accountNoMasked" label="收款账号" min-width="160">
          <template #default="{ row }">{{ formatNullableText(row.accountNoMasked) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="withdrawStatus" label="状态" width="110">
          <template #default="{ row }">
            <ElTag :type="getWithdrawStatusTagType(row.withdrawStatus)">
              {{
                row.withdrawStatusText ||
                getOptionLabel(WITHDRAW_STATUS_OPTIONS, row.withdrawStatus)
              }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="auditUser" label="审核人" width="100">
          <template #default="{ row }">{{ formatNullableText(row.auditUser) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="auditTime" label="审核时间" width="180">
          <template #default="{ row }">{{ formatTime(row.auditTime) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('withdraw:detail')"
              link
              type="primary"
              @click="handleViewDetail(row)"
            >
              详情
            </ElButton>
            <ElButton
              v-if="hasPermission('withdraw:audit') && canAuditWithdraw(row.withdrawStatus)"
              link
              type="success"
              :disabled="approveSubmitting || rejectSubmitting"
              @click="openApproveDialog(row)"
            >
              通过
            </ElButton>
            <ElButton
              v-if="hasPermission('withdraw:audit') && canAuditWithdraw(row.withdrawStatus)"
              link
              type="danger"
              :disabled="approveSubmitting || rejectSubmitting"
              @click="openRejectDialog(row)"
            >
              拒绝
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

    <ElDrawer v-model="detailVisible" :title="detailTitle" size="720px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="currentDetail">
          <ElDescriptions title="提现信息" :column="2" border>
            <ElDescriptionsItem label="提现编号">
              {{ currentDetail.withdrawNo }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="提现状态">
              <ElTag :type="getWithdrawStatusTagType(currentDetail.withdrawStatus)">
                {{
                  currentDetail.withdrawStatusText ||
                  getOptionLabel(WITHDRAW_STATUS_OPTIONS, currentDetail.withdrawStatus)
                }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="用户ID">{{ currentDetail.userId }}</ElDescriptionsItem>
            <ElDescriptionsItem label="钱包ID">{{ currentDetail.walletId }}</ElDescriptionsItem>
            <ElDescriptionsItem label="提现金额">
              {{ formatMoney(currentDetail.withdrawAmount) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="手续费">
              {{ formatMoney(currentDetail.withdrawFee) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="实际到账">
              {{ formatMoney(currentDetail.actualArrivalAmount) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="账户类型">
              {{
                currentDetail.withdrawAccountTypeText ||
                getOptionLabel(WITHDRAW_ACCOUNT_TYPE_OPTIONS, currentDetail.withdrawAccountType)
              }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="收款人">
              {{ formatNullableText(currentDetail.accountName) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="收款账号">
              {{ formatNullableText(currentDetail.accountNoMasked) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="转账编号">
              {{ formatNullableText(currentDetail.transferNo) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="第三方流水">
              {{ formatNullableText(currentDetail.thirdTransferId) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="拒绝原因" :span="2">
              {{ formatNullableText(currentDetail.rejectReason) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="失败原因" :span="2">
              {{ formatNullableText(currentDetail.failReason) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="备注" :span="2">
              {{ formatNullableText(currentDetail.remark) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElDescriptions title="时间节点" :column="2" border class="mt-16px">
            <ElDescriptionsItem label="审核人">
              {{ formatNullableText(currentDetail.auditUser) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="版本">
              {{ formatNullableText(currentDetail.version) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="创建时间">
              {{ formatTime(currentDetail.createTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="审核时间">
              {{ formatTime(currentDetail.auditTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="完成时间">
              {{ formatTime(currentDetail.completeTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="更新时间">
              {{ formatTime(currentDetail.updateTime) }}
            </ElDescriptionsItem>
          </ElDescriptions>
        </template>

        <ElEmpty v-else-if="!detailLoading" description="暂无提现详情" />
      </div>

      <template #footer>
        <ElButton @click="detailVisible = false">关闭</ElButton>
        <ElButton
          v-if="currentDetail"
          :loading="detailLoading"
          @click="loadWithdrawDetail(currentDetail.withdrawId)"
        >
          刷新详情
        </ElButton>
        <ElButton
          v-if="
            currentDetail &&
            hasPermission('withdraw:audit') &&
            canAuditWithdraw(currentDetail.withdrawStatus)
          "
          type="success"
          :disabled="approveSubmitting || rejectSubmitting"
          @click="openApproveDialog(currentDetail)"
        >
          审核通过
        </ElButton>
        <ElButton
          v-if="
            currentDetail &&
            hasPermission('withdraw:audit') &&
            canAuditWithdraw(currentDetail.withdrawStatus)
          "
          type="danger"
          :disabled="approveSubmitting || rejectSubmitting"
          @click="openRejectDialog(currentDetail)"
        >
          审核拒绝
        </ElButton>
      </template>
    </ElDrawer>

    <ElDialog
      v-model="approveVisible"
      title="提现审核通过"
      width="540px"
      destroy-on-close
      @closed="resetApproveForm"
    >
      <ElAlert
        title="审核通过前请确认已完成线下打款。"
        type="warning"
        show-icon
        :closable="false"
        class="mb-16px"
      />

      <ElForm ref="approveFormRef" :model="approveForm" :rules="approveRules" label-width="100px">
        <ElFormItem label="提现编号">
          <span>{{ currentTarget?.withdrawNo || '-' }}</span>
        </ElFormItem>
        <ElFormItem label="提现金额">
          <span>{{ formatMoney(currentTarget?.withdrawAmount) }}</span>
        </ElFormItem>
        <ElFormItem label="实际到账">
          <span>{{ formatMoney(currentTarget?.actualArrivalAmount) }}</span>
        </ElFormItem>
        <ElFormItem label="审核备注" prop="remark">
          <ElInput
            v-model="approveForm.remark"
            type="textarea"
            :rows="4"
            maxlength="255"
            show-word-limit
            placeholder="请输入审核备注，可为空"
            @input="clearApproveRequestIdOnChange"
          />
        </ElFormItem>
      </ElForm>

      <template #footer>
        <ElButton :disabled="approveSubmitting" @click="approveVisible = false">取消</ElButton>
        <ElButton type="success" :loading="approveSubmitting" @click="submitApprove">
          确认已完成线下打款
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog
      v-model="rejectVisible"
      title="提现审核拒绝"
      width="540px"
      destroy-on-close
      @closed="resetRejectForm"
    >
      <ElAlert
        title="拒绝后将解冻提现金额并退回钱包可用余额。"
        type="warning"
        show-icon
        :closable="false"
        class="mb-16px"
      />

      <ElForm ref="rejectFormRef" :model="rejectForm" :rules="rejectRules" label-width="100px">
        <ElFormItem label="提现编号">
          <span>{{ currentTarget?.withdrawNo || '-' }}</span>
        </ElFormItem>
        <ElFormItem label="提现金额">
          <span>{{ formatMoney(currentTarget?.withdrawAmount) }}</span>
        </ElFormItem>
        <ElFormItem label="拒绝原因" prop="rejectReason">
          <ElInput
            v-model="rejectForm.rejectReason"
            type="textarea"
            :rows="4"
            maxlength="255"
            show-word-limit
            placeholder="请输入拒绝原因"
            @input="clearRejectRequestIdOnChange"
          />
        </ElFormItem>
      </ElForm>

      <template #footer>
        <ElButton :disabled="rejectSubmitting" @click="rejectVisible = false">取消</ElButton>
        <ElButton type="danger" :loading="rejectSubmitting" @click="submitReject">
          确认拒绝
        </ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.admin-withdraw-page {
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
