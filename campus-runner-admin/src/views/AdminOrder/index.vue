<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminOrderDetailApi, getAdminOrderPageApi } from '@/api/adminOrder'
import type {
  AdminOrderPageQueryParams,
  AdminOrderPageVO,
  OrderAdminDetailVO,
  OrderDetailVO
} from '@/api/adminOrder/types'
import {
  ORDER_FUND_STATUS_OPTIONS,
  ORDER_PAY_STATUS_OPTIONS,
  ORDER_STATUS_OPTIONS,
  canCloseOrder,
  canForceCancelOrder,
  canForceCompleteOrder,
  canInterveneOrder,
  getFundStatusTagType,
  getFundStatusText,
  getOrderStatusTagType,
  getOrderStatusText,
  getPayStatusTagType,
  getPayStatusText,
  type OrderOperationType
} from '@/constants/adminOrder'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import OrderDetailDialog from './components/OrderDetailDialog.vue'
import OrderOperationDialog from './components/OrderOperationDialog.vue'
import OrderStatusLogDialog from './components/OrderStatusLogDialog.vue'

const loading = ref(false)
const detailLoading = ref(false)
const tableData = ref<AdminOrderPageVO[]>([])
const total = ref(0)

const detailVisible = ref(false)
const statusLogVisible = ref(false)
const operationVisible = ref(false)
const operationType = ref<OrderOperationType>('intervene')
const currentOrder = ref<AdminOrderPageVO | OrderDetailVO | null>(null)
const orderDetail = ref<OrderAdminDetailVO | null>(null)
const currentDetailOrderId = ref<number | null>(null)
const statusLogRefreshKey = ref(0)

const createTimeRange = ref<[string, string] | []>([])

const queryParams = reactive<AdminOrderPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  orderNo: '',
  userId: undefined,
  runnerId: undefined,
  categoryId: undefined,
  orderStatus: undefined,
  payStatus: undefined,
  fundStatus: undefined,
  contactPhone: '',
  beginTime: '',
  endTime: ''
})

const formatMoney = (value?: number | string | null) => {
  if (value === undefined || value === null || value === '') return '-'
  const numberValue = Number(value)
  return Number.isFinite(numberValue) ? `¥${numberValue.toFixed(2)}` : '-'
}

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const syncTimeRangeToQuery = () => {
  if (Array.isArray(createTimeRange.value) && createTimeRange.value.length === 2) {
    queryParams.beginTime = createTimeRange.value[0]
    queryParams.endTime = createTimeRange.value[1]
  } else {
    queryParams.beginTime = ''
    queryParams.endTime = ''
  }
}

const loadOrderPage = async () => {
  if (!hasPermission('order:list')) {
    ElMessage.error('无订单列表权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true

  try {
    const res = await getAdminOrderPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      orderNo: queryParams.orderNo,
      userId: queryParams.userId,
      runnerId: queryParams.runnerId,
      categoryId: queryParams.categoryId,
      orderStatus: queryParams.orderStatus,
      payStatus: queryParams.payStatus,
      fundStatus: queryParams.fundStatus,
      contactPhone: queryParams.contactPhone,
      beginTime: queryParams.beginTime,
      endTime: queryParams.endTime
    })

    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const loadOrderDetail = async () => {
  if (!currentDetailOrderId.value) return

  if (!hasPermission('order:detail')) {
    ElMessage.error('无订单详情权限')
    return
  }

  detailLoading.value = true

  try {
    const res = await getAdminOrderDetailApi(currentDetailOrderId.value)
    orderDetail.value = res.data || null
    currentOrder.value = res.data?.order || currentOrder.value
  } finally {
    detailLoading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadOrderPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.orderNo = ''
  queryParams.userId = undefined
  queryParams.runnerId = undefined
  queryParams.categoryId = undefined
  queryParams.orderStatus = undefined
  queryParams.payStatus = undefined
  queryParams.fundStatus = undefined
  queryParams.contactPhone = ''
  queryParams.beginTime = ''
  queryParams.endTime = ''
  createTimeRange.value = []

  loadOrderPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadOrderPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadOrderPage()
}

const handleViewDetail = async (row: AdminOrderPageVO) => {
  if (!hasPermission('order:detail')) {
    ElMessage.error('无订单详情权限')
    return
  }

  currentOrder.value = row
  currentDetailOrderId.value = row.orderId
  detailVisible.value = true
  await loadOrderDetail()
}

const handleViewStatusLogs = (row: AdminOrderPageVO) => {
  if (!hasPermission('order:status-log')) {
    ElMessage.error('无订单状态日志权限')
    return
  }

  currentOrder.value = row
  statusLogRefreshKey.value += 1
  statusLogVisible.value = true
}

const handleOperation = (
  type: OrderOperationType,
  row: AdminOrderPageVO | OrderDetailVO | null
) => {
  if (!row) return

  const permissionMap: Record<OrderOperationType, string> = {
    intervene: 'order:intervene',
    forceCancel: 'order:force-cancel',
    forceComplete: 'order:force-complete',
    close: 'order:close'
  }

  if (!hasPermission(permissionMap[type])) {
    ElMessage.error('无订单操作权限')
    return
  }

  const availableMap: Record<OrderOperationType, boolean> = {
    intervene: canInterveneOrder(row),
    forceCancel: canForceCancelOrder(row),
    forceComplete: canForceCompleteOrder(row),
    close: canCloseOrder(row)
  }

  if (!availableMap[type]) {
    ElMessage.warning('当前订单状态不允许执行该操作，请刷新后重试')
    return
  }

  operationType.value = type
  currentOrder.value = row
  operationVisible.value = true
}

const handleOperationSuccess = async () => {
  await loadOrderPage()

  if (detailVisible.value && currentDetailOrderId.value) {
    await loadOrderDetail()
  }

  if (statusLogVisible.value) {
    statusLogRefreshKey.value += 1
  }
}

onMounted(() => {
  loadOrderPage()
})
</script>

<template>
  <div class="admin-order-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="订单号">
              <ElInput
                v-model="queryParams.orderNo"
                clearable
                placeholder="请输入订单号"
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
                clearable
                placeholder="请输入用户ID"
                class="w-[100%]"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="跑腿员ID">
              <ElInputNumber
                v-model="queryParams.runnerId"
                :min="1"
                :controls="false"
                clearable
                placeholder="请输入跑腿员ID"
                class="w-[100%]"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="分类ID">
              <ElInputNumber
                v-model="queryParams.categoryId"
                :min="1"
                :controls="false"
                clearable
                placeholder="请输入分类ID"
                class="w-[100%]"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="订单状态">
              <ElSelect
                v-model="queryParams.orderStatus"
                clearable
                placeholder="请选择订单状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in ORDER_STATUS_OPTIONS"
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
                  v-for="item in ORDER_PAY_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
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
            <ElFormItem label="手机号">
              <ElInput
                v-model="queryParams.contactPhone"
                clearable
                placeholder="请输入联系人手机号"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="24" :md="12" :lg="8">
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

          <ElCol :xs="24" :sm="24" :md="12" :lg="10">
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
          <span>订单管理</span>
          <ElButton @click="loadOrderPage">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="orderId">
        <ElTableColumn prop="orderId" label="ID" width="90" fixed="left" />
        <ElTableColumn prop="orderNo" label="订单编号" min-width="180" fixed="left">
          <template #default="{ row }">
            <ElButton link type="primary" @click="handleViewDetail(row)">
              {{ row.orderNo }}
            </ElButton>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="categoryName" label="分类" min-width="120">
          <template #default="{ row }">
            {{ row.categoryName || row.categoryCode || row.categoryId || '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="userId" label="用户ID" width="100" />
        <ElTableColumn prop="runnerId" label="跑腿员ID" width="110">
          <template #default="{ row }">
            {{ row.runnerId || '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="pickupLocationName" label="取件地点" min-width="140">
          <template #default="{ row }">
            {{ row.pickupLocationName || '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="deliveryLocationName" label="送达地点" min-width="140">
          <template #default="{ row }">
            {{ row.deliveryLocationName || '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="contactName" label="联系人" width="110">
          <template #default="{ row }">
            {{ row.contactName || '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="contactPhone" label="手机号" width="130">
          <template #default="{ row }">
            {{ row.contactPhone || '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="orderAmount" label="订单金额" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.orderAmount) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="platformCommissionAmount" label="平台抽成" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.platformCommissionAmount) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="runnerIncomeAmount" label="跑腿收入" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.runnerIncomeAmount) }}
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
        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.createTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="payTime" label="支付时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.payTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="completeTime" label="完成时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.completeTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="330" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('order:detail')"
              link
              type="primary"
              @click="handleViewDetail(row)"
            >
              详情
            </ElButton>
            <ElButton
              v-if="hasPermission('order:status-log')"
              link
              type="primary"
              @click="handleViewStatusLogs(row)"
            >
              日志
            </ElButton>
            <ElButton
              v-if="hasPermission('order:intervene')"
              link
              type="warning"
              :disabled="!canInterveneOrder(row)"
              @click="handleOperation('intervene', row)"
            >
              介入
            </ElButton>
            <ElButton
              v-if="hasPermission('order:force-cancel')"
              link
              type="danger"
              :disabled="!canForceCancelOrder(row)"
              @click="handleOperation('forceCancel', row)"
            >
              取消
            </ElButton>
            <ElButton
              v-if="hasPermission('order:force-complete')"
              link
              type="success"
              :disabled="!canForceCompleteOrder(row)"
              @click="handleOperation('forceComplete', row)"
            >
              完成
            </ElButton>
            <ElButton
              v-if="hasPermission('order:close')"
              link
              type="warning"
              :disabled="!canCloseOrder(row)"
              @click="handleOperation('close', row)"
            >
              关闭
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

    <OrderDetailDialog
      v-model="detailVisible"
      :loading="detailLoading"
      :detail="orderDetail"
      @refresh="loadOrderDetail"
      @operation="handleOperation"
    />

    <OrderStatusLogDialog
      :key="statusLogRefreshKey"
      v-model="statusLogVisible"
      :order="currentOrder"
    />

    <OrderOperationDialog
      v-model="operationVisible"
      :order="currentOrder"
      :operation-type="operationType"
      @success="handleOperationSuccess"
    />
  </div>
</template>

<style scoped>
.admin-order-page {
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
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
