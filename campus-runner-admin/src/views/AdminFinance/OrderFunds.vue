<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminOrderFundPageApi } from '@/api/adminFinance'
import type { AdminOrderFundPageQueryParams, AdminOrderFundPageVO } from '@/api/adminFinance/types'
import {
  ORDER_FUND_STATUS_OPTIONS,
  formatMoney,
  formatNullableText,
  getOptionLabel,
  getOrderFundStatusTagType
} from '@/constants/adminFinance'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'

const loading = ref(false)
const tableData = ref<AdminOrderFundPageVO[]>([])
const total = ref(0)
const createTimeRange = ref<[string, string] | []>([])

const queryParams = reactive<AdminOrderFundPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  beginTime: undefined,
  endTime: undefined,
  orderNo: '',
  userId: undefined,
  runnerId: undefined,
  fundStatus: undefined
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

const loadOrderFundPage = async () => {
  if (!hasPermission('order-fund:list')) {
    ElMessage.error('无订单资金记录权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true

  try {
    const res = await getAdminOrderFundPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      beginTime: queryParams.beginTime,
      endTime: queryParams.endTime,
      orderNo: queryParams.orderNo,
      userId: queryParams.userId,
      runnerId: queryParams.runnerId,
      fundStatus: queryParams.fundStatus
    })

    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadOrderFundPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  queryParams.orderNo = ''
  queryParams.userId = undefined
  queryParams.runnerId = undefined
  queryParams.fundStatus = undefined
  createTimeRange.value = []
  loadOrderFundPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadOrderFundPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadOrderFundPage()
}

onMounted(() => {
  loadOrderFundPage()
})
</script>

<template>
  <div class="admin-finance-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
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
            <ElFormItem label="资金状态">
              <ElSelect
                v-model="queryParams.fundStatus"
                clearable
                placeholder="请选择资金状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in ORDER_FUND_STATUS_OPTIONS"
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
          <span>订单资金记录</span>
          <ElButton @click="loadOrderFundPage">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="fundRecordId">
        <ElTableColumn prop="orderNo" label="订单编号" width="170" fixed="left" />
        <ElTableColumn prop="userId" label="用户ID" width="100" />
        <ElTableColumn prop="runnerId" label="跑腿员ID" width="110">
          <template #default="{ row }">
            {{ row.runnerId || '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="orderAmount" label="订单金额" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.orderAmount) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="frozenAmount" label="冻结金额" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.frozenAmount) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="runnerIncomeAmount" label="跑腿员收入" width="130">
          <template #default="{ row }">
            {{ formatMoney(row.runnerIncomeAmount) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="platformCommissionAmount" label="平台佣金" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.platformCommissionAmount) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="commissionRateSnapshot" label="佣金率" width="100">
          <template #default="{ row }">
            {{ formatNullableText(row.commissionRateSnapshot) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="fundStatus" label="资金状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getOrderFundStatusTagType(row.fundStatus)">
              {{ row.fundStatusText || getOptionLabel(ORDER_FUND_STATUS_OPTIONS, row.fundStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="freezeTime" label="冻结时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.freezeTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="settleTime" label="结算时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.settleTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="refundTime" label="退款时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.refundTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="closeTime" label="关闭时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.closeTime) }}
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
