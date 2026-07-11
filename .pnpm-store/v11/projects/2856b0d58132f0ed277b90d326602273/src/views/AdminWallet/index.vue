<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminWalletPageApi } from '@/api/adminWallet'
import type { AdminWalletPageQueryParams, AdminWalletPageVO } from '@/api/adminWallet/types'
import {
  WALLET_ACCOUNT_STATUS_OPTIONS,
  formatMoney,
  formatNullableText,
  getOptionLabel,
  getWalletStatusTagType
} from '@/constants/adminWallet'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'

const loading = ref(false)
const loadError = ref(false)
const tableData = ref<AdminWalletPageVO[]>([])
const total = ref(0)
const createTimeRange = ref<[string, string] | []>([])

const queryParams = reactive<AdminWalletPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  accountNo: '',
  userId: undefined,
  accountStatus: undefined,
  beginTime: undefined,
  endTime: undefined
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

const loadWalletPage = async () => {
  if (!hasPermission('wallet:list')) {
    ElMessage.error('无钱包账户列表权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true
  loadError.value = false

  try {
    const res = await getAdminWalletPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      accountNo: queryParams.accountNo,
      userId: queryParams.userId,
      accountStatus: queryParams.accountStatus,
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

const handleSearch = () => {
  queryParams.pageNo = 1
  loadWalletPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.accountNo = ''
  queryParams.userId = undefined
  queryParams.accountStatus = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  createTimeRange.value = []
  loadWalletPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadWalletPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadWalletPage()
}

onMounted(() => {
  loadWalletPage()
})
</script>

<template>
  <div class="admin-wallet-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="账户编号">
              <ElInput
                v-model="queryParams.accountNo"
                clearable
                placeholder="请输入钱包账户编号"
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
            <ElFormItem label="账户状态">
              <ElSelect
                v-model="queryParams.accountStatus"
                clearable
                placeholder="请选择账户状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in WALLET_ACCOUNT_STATUS_OPTIONS"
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
          <span>钱包账户</span>
          <ElButton :loading="loading" @click="loadWalletPage">刷新</ElButton>
        </div>
      </template>

      <ElAlert
        v-if="loadError"
        title="钱包账户加载失败"
        type="error"
        show-icon
        :closable="false"
        class="mb-16px"
      >
        <template #default>
          <ElButton link type="primary" @click="loadWalletPage">重新加载</ElButton>
        </template>
      </ElAlert>

      <ElTable v-loading="loading" :data="tableData" border row-key="walletId">
        <ElTableColumn prop="walletId" label="钱包ID" width="100" fixed="left" />
        <ElTableColumn prop="accountNo" label="账户编号" min-width="170" />
        <ElTableColumn prop="userId" label="用户ID" width="100" />
        <ElTableColumn prop="availableBalance" label="可用余额" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.availableBalance) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="frozenBalance" label="冻结余额" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.frozenBalance) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="totalIncome" label="累计收入" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.totalIncome) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="totalWithdraw" label="累计提现" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.totalWithdraw) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="accountStatus" label="状态" width="100">
          <template #default="{ row }">
            <ElTag :type="getWalletStatusTagType(row.accountStatus)">
              {{
                row.accountStatusText ||
                getOptionLabel(WALLET_ACCOUNT_STATUS_OPTIONS, row.accountStatus)
              }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="schoolId" label="学校ID" width="100">
          <template #default="{ row }">{{ formatNullableText(row.schoolId) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="campusId" label="校区ID" width="100">
          <template #default="{ row }">{{ formatNullableText(row.campusId) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="version" label="版本" width="80">
          <template #default="{ row }">{{ formatNullableText(row.version) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="updateTime" label="更新时间" width="180">
          <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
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
.admin-wallet-page {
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
