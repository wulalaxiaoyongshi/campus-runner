<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminRefundPageApi } from '@/api/adminFinance'
import type { AdminRefundPageQueryParams, AdminRefundPageVO } from '@/api/adminFinance/types'
import {
  REFUND_CHANNEL_OPTIONS,
  REFUND_STATUS_OPTIONS,
  formatMoney,
  formatNullableText,
  getOptionLabel,
  getRefundStatusTagType
} from '@/constants/adminFinance'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'

const loading = ref(false)
const tableData = ref<AdminRefundPageVO[]>([])
const total = ref(0)
const createTimeRange = ref<[string, string] | []>([])

const queryParams = reactive<AdminRefundPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  beginTime: undefined,
  endTime: undefined,
  refundNo: '',
  outRefundNo: '',
  orderNo: '',
  userId: undefined,
  refundChannel: undefined,
  refundStatus: undefined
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

const loadRefundPage = async () => {
  if (!hasPermission('refund:list')) {
    ElMessage.error('无退款流水权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true

  try {
    const res = await getAdminRefundPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      beginTime: queryParams.beginTime,
      endTime: queryParams.endTime,
      refundNo: queryParams.refundNo,
      outRefundNo: queryParams.outRefundNo,
      orderNo: queryParams.orderNo,
      userId: queryParams.userId,
      refundChannel: queryParams.refundChannel,
      refundStatus: queryParams.refundStatus
    })

    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadRefundPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  queryParams.refundNo = ''
  queryParams.outRefundNo = ''
  queryParams.orderNo = ''
  queryParams.userId = undefined
  queryParams.refundChannel = undefined
  queryParams.refundStatus = undefined
  createTimeRange.value = []
  loadRefundPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadRefundPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadRefundPage()
}

onMounted(() => {
  loadRefundPage()
})
</script>

<template>
  <div class="admin-finance-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="退款单号">
              <ElInput
                v-model="queryParams.refundNo"
                clearable
                placeholder="请输入退款单号"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="外部单号">
              <ElInput
                v-model="queryParams.outRefundNo"
                clearable
                placeholder="请输入外部退款号"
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
            <ElFormItem label="退款渠道">
              <ElSelect
                v-model="queryParams.refundChannel"
                clearable
                placeholder="请选择退款渠道"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in REFUND_CHANNEL_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="退款状态">
              <ElSelect
                v-model="queryParams.refundStatus"
                clearable
                placeholder="请选择退款状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in REFUND_STATUS_OPTIONS"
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
          <span>退款流水</span>
          <ElButton @click="loadRefundPage">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="refundId">
        <ElTableColumn prop="refundNo" label="退款单号" width="180" fixed="left" />
        <ElTableColumn prop="outRefundNo" label="外部退款号" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ formatNullableText(row.outRefundNo) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="orderNo" label="订单编号" width="170" />
        <ElTableColumn prop="payNo" label="支付单号" width="180">
          <template #default="{ row }">
            {{ formatNullableText(row.payNo) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="userId" label="用户ID" width="100" />
        <ElTableColumn prop="refundChannel" label="退款渠道" width="120">
          <template #default="{ row }">
            {{ row.refundChannelText || getOptionLabel(REFUND_CHANNEL_OPTIONS, row.refundChannel) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="refundAmount" label="退款金额" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.refundAmount) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="refundStatus" label="退款状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getRefundStatusTagType(row.refundStatus)">
              {{ row.refundStatusText || getOptionLabel(REFUND_STATUS_OPTIONS, row.refundStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="refundReason" label="退款原因" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ formatNullableText(row.refundReason) }}
          </template>
        </ElTableColumn>
        <ElTableColumn
          prop="transactionRefundId"
          label="退款交易号"
          min-width="170"
          show-overflow-tooltip
        >
          <template #default="{ row }">
            {{ formatNullableText(row.transactionRefundId) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="refundTime" label="退款时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.refundTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.createTime) }}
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
  </div>
</template>

<style scoped>
.admin-finance-page {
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
