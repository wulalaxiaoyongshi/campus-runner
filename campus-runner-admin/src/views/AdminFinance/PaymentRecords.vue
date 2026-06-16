<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminPaymentPageApi } from '@/api/adminFinance'
import type { AdminPaymentPageQueryParams, AdminPaymentPageVO } from '@/api/adminFinance/types'
import {
  PAYMENT_CHANNEL_OPTIONS,
  PAYMENT_STATUS_OPTIONS,
  formatMoney,
  formatNullableText,
  getOptionLabel,
  getPaymentStatusTagType
} from '@/constants/adminFinance'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'

const loading = ref(false)
const tableData = ref<AdminPaymentPageVO[]>([])
const total = ref(0)
const createTimeRange = ref<[string, string] | []>([])

const queryParams = reactive<AdminPaymentPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  beginTime: undefined,
  endTime: undefined,
  payNo: '',
  outTradeNo: '',
  orderNo: '',
  userId: undefined,
  payChannel: undefined,
  payStatus: undefined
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

const loadPaymentPage = async () => {
  if (!hasPermission('payment:list')) {
    ElMessage.error('无支付流水权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true

  try {
    const res = await getAdminPaymentPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      beginTime: queryParams.beginTime,
      endTime: queryParams.endTime,
      payNo: queryParams.payNo,
      outTradeNo: queryParams.outTradeNo,
      orderNo: queryParams.orderNo,
      userId: queryParams.userId,
      payChannel: queryParams.payChannel,
      payStatus: queryParams.payStatus
    })

    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadPaymentPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  queryParams.payNo = ''
  queryParams.outTradeNo = ''
  queryParams.orderNo = ''
  queryParams.userId = undefined
  queryParams.payChannel = undefined
  queryParams.payStatus = undefined
  createTimeRange.value = []
  loadPaymentPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadPaymentPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadPaymentPage()
}

onMounted(() => {
  loadPaymentPage()
})
</script>

<template>
  <div class="admin-finance-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="支付单号">
              <ElInput
                v-model="queryParams.payNo"
                clearable
                placeholder="请输入支付单号"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="外部单号">
              <ElInput
                v-model="queryParams.outTradeNo"
                clearable
                placeholder="请输入外部交易号"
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
            <ElFormItem label="支付渠道">
              <ElSelect
                v-model="queryParams.payChannel"
                clearable
                placeholder="请选择支付渠道"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in PAYMENT_CHANNEL_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="支付状态">
              <ElSelect
                v-model="queryParams.payStatus"
                clearable
                placeholder="请选择支付状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in PAYMENT_STATUS_OPTIONS"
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
          <span>支付流水</span>
          <ElButton @click="loadPaymentPage">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="paymentId">
        <ElTableColumn prop="payNo" label="支付单号" width="180" fixed="left" />
        <ElTableColumn prop="outTradeNo" label="外部交易号" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ formatNullableText(row.outTradeNo) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="orderNo" label="订单编号" width="170" />
        <ElTableColumn prop="userId" label="用户ID" width="100" />
        <ElTableColumn prop="payChannel" label="支付渠道" width="120">
          <template #default="{ row }">
            {{ row.payChannelText || getOptionLabel(PAYMENT_CHANNEL_OPTIONS, row.payChannel) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="payAmount" label="支付金额" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.payAmount) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="payStatus" label="支付状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getPaymentStatusTagType(row.payStatus)">
              {{ row.payStatusText || getOptionLabel(PAYMENT_STATUS_OPTIONS, row.payStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn
          prop="transactionId"
          label="交易流水号"
          min-width="170"
          show-overflow-tooltip
        >
          <template #default="{ row }">
            {{ formatNullableText(row.transactionId) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="payTime" label="支付时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.payTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="expireTime" label="过期时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.expireTime) }}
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
