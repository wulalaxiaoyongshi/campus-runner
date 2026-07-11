<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminWalletFlowPageApi } from '@/api/adminWallet'
import type { AdminWalletFlowPageQueryParams, AdminWalletFlowPageVO } from '@/api/adminWallet/types'
import {
  WALLET_FLOW_DIRECTION_OPTIONS,
  WALLET_FLOW_STATUS_OPTIONS,
  WALLET_FLOW_TYPE_OPTIONS,
  formatMoney,
  formatNullableText,
  getOptionLabel,
  getWalletFlowDirectionTagType,
  getWalletFlowStatusTagType
} from '@/constants/adminWallet'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'

const loading = ref(false)
const loadError = ref(false)
const tableData = ref<AdminWalletFlowPageVO[]>([])
const total = ref(0)
const createTimeRange = ref<[string, string] | []>([])

const queryParams = reactive<AdminWalletFlowPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  walletId: undefined,
  userId: undefined,
  bizNo: '',
  flowType: undefined,
  direction: undefined,
  flowStatus: undefined,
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

const loadWalletFlowPage = async () => {
  if (!hasPermission('wallet-flow:list')) {
    ElMessage.error('无钱包流水列表权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true
  loadError.value = false

  try {
    const res = await getAdminWalletFlowPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      walletId: queryParams.walletId,
      userId: queryParams.userId,
      bizNo: queryParams.bizNo,
      flowType: queryParams.flowType,
      direction: queryParams.direction,
      flowStatus: queryParams.flowStatus,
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
  loadWalletFlowPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.walletId = undefined
  queryParams.userId = undefined
  queryParams.bizNo = ''
  queryParams.flowType = undefined
  queryParams.direction = undefined
  queryParams.flowStatus = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  createTimeRange.value = []
  loadWalletFlowPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadWalletFlowPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadWalletFlowPage()
}

onMounted(() => {
  loadWalletFlowPage()
})
</script>

<template>
  <div class="admin-wallet-flow-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="业务编号">
              <ElInput
                v-model="queryParams.bizNo"
                clearable
                placeholder="请输入订单号或提现号"
                @keyup.enter="handleSearch"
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
            <ElFormItem label="流水类型">
              <ElSelect
                v-model="queryParams.flowType"
                clearable
                placeholder="请选择流水类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in WALLET_FLOW_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="资金方向">
              <ElSelect
                v-model="queryParams.direction"
                clearable
                placeholder="请选择资金方向"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in WALLET_FLOW_DIRECTION_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="流水状态">
              <ElSelect
                v-model="queryParams.flowStatus"
                clearable
                placeholder="请选择流水状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in WALLET_FLOW_STATUS_OPTIONS"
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
          <span>钱包流水</span>
          <ElButton :loading="loading" @click="loadWalletFlowPage">刷新</ElButton>
        </div>
      </template>

      <ElAlert
        v-if="loadError"
        title="钱包流水加载失败"
        type="error"
        show-icon
        :closable="false"
        class="mb-16px"
      >
        <template #default>
          <ElButton link type="primary" @click="loadWalletFlowPage">重新加载</ElButton>
        </template>
      </ElAlert>

      <ElTable v-loading="loading" :data="tableData" border row-key="flowId">
        <ElTableColumn prop="flowNo" label="流水编号" width="170" fixed="left" />
        <ElTableColumn prop="walletId" label="钱包ID" width="100" />
        <ElTableColumn prop="userId" label="用户ID" width="100" />
        <ElTableColumn prop="bizNo" label="业务编号" width="170">
          <template #default="{ row }">{{ formatNullableText(row.bizNo) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="flowType" label="流水类型" width="130">
          <template #default="{ row }">
            {{ row.flowTypeText || getOptionLabel(WALLET_FLOW_TYPE_OPTIONS, row.flowType) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="direction" label="方向" width="100">
          <template #default="{ row }">
            <ElTag :type="getWalletFlowDirectionTagType(row.direction)">
              {{
                row.directionText || getOptionLabel(WALLET_FLOW_DIRECTION_OPTIONS, row.direction)
              }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="amount" label="金额" width="120">
          <template #default="{ row }">{{ formatMoney(row.amount) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="availableBefore" label="可用前" width="120">
          <template #default="{ row }">{{ formatMoney(row.availableBefore) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="availableAfter" label="可用后" width="120">
          <template #default="{ row }">{{ formatMoney(row.availableAfter) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="frozenBefore" label="冻结前" width="120">
          <template #default="{ row }">{{ formatMoney(row.frozenBefore) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="frozenAfter" label="冻结后" width="120">
          <template #default="{ row }">{{ formatMoney(row.frozenAfter) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="flowStatus" label="状态" width="100">
          <template #default="{ row }">
            <ElTag :type="getWalletFlowStatusTagType(row.flowStatus)">
              {{ row.flowStatusText || getOptionLabel(WALLET_FLOW_STATUS_OPTIONS, row.flowStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="relatedOrderNo" label="关联订单" width="170">
          <template #default="{ row }">{{ formatNullableText(row.relatedOrderNo) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="relatedWithdrawId" label="关联提现ID" width="120">
          <template #default="{ row }">{{ formatNullableText(row.relatedWithdrawId) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="remark" label="备注" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ formatNullableText(row.remark) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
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
.admin-wallet-flow-page {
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
