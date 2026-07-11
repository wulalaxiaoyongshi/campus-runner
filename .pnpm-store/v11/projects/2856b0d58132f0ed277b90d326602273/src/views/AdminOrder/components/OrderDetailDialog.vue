<script setup lang="ts">
import { computed } from 'vue'
import type { OrderAdminDetailVO, OrderDetailVO } from '@/api/adminOrder/types'
import {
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

const props = defineProps<{
  modelValue: boolean
  loading: boolean
  detail: OrderAdminDetailVO | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'refresh'): void
  (e: 'operation', type: OrderOperationType, order: OrderDetailVO): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const order = computed(() => props.detail?.order || null)

const formatMoney = (value?: number | string | null) => {
  if (value === undefined || value === null || value === '') return '-'
  const numberValue = Number(value)
  return Number.isFinite(numberValue) ? `¥${numberValue.toFixed(2)}` : '-'
}

const formatRate = (value?: number | string | null) => {
  if (value === undefined || value === null || value === '') return '-'
  const numberValue = Number(value)
  return Number.isFinite(numberValue) ? `${(numberValue * 100).toFixed(2)}%` : '-'
}

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const emptyText = (value?: string | number | null) => {
  return value === undefined || value === null || value === '' ? '-' : value
}

const handleOperation = (type: OrderOperationType) => {
  if (!order.value) return
  emit('operation', type, order.value)
}
</script>

<template>
  <ElDialog v-model="visible" title="订单详情" width="1080px" destroy-on-close>
    <div v-loading="loading">
      <template v-if="order">
        <ElDescriptions :column="3" border class="mb-16px">
          <ElDescriptionsItem label="订单ID">
            {{ order.orderId }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="订单编号">
            {{ order.orderNo }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="请求ID">
            {{ emptyText(order.requestId) }}
          </ElDescriptionsItem>

          <ElDescriptionsItem label="订单状态">
            <ElTag :type="getOrderStatusTagType(order.orderStatus)">
              {{ getOrderStatusText(order) }}
            </ElTag>
          </ElDescriptionsItem>
          <ElDescriptionsItem label="支付状态">
            <ElTag :type="getPayStatusTagType(order.payStatus)">
              {{ getPayStatusText(order) }}
            </ElTag>
          </ElDescriptionsItem>
          <ElDescriptionsItem label="资金状态">
            <ElTag :type="getFundStatusTagType(order.fundStatus)">
              {{ getFundStatusText(order) }}
            </ElTag>
          </ElDescriptionsItem>

          <ElDescriptionsItem label="用户ID">
            {{ order.userId }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="跑腿员ID">
            {{ emptyText(order.runnerId) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="分类">
            {{ order.categoryName || order.categoryCode || order.categoryId }}
          </ElDescriptionsItem>

          <ElDescriptionsItem label="联系人">
            {{ emptyText(order.contactName) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="手机号">
            {{ emptyText(order.contactPhone) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="取件码">
            {{ emptyText(order.pickupCodeMasked) }}
          </ElDescriptionsItem>

          <ElDescriptionsItem label="取件地点">
            {{ emptyText(order.pickupLocationName) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="取件地址" :span="2">
            {{ emptyText(order.pickupAddressDetail) }}
          </ElDescriptionsItem>

          <ElDescriptionsItem label="送达地点">
            {{ emptyText(order.deliveryLocationName) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="送达地址" :span="2">
            {{ emptyText(order.deliveryAddressDetail) }}
          </ElDescriptionsItem>

          <ElDescriptionsItem label="物品描述" :span="3">
            {{ emptyText(order.itemDescription) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="订单备注" :span="3">
            {{ emptyText(order.orderRemark) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="取消原因" :span="3">
            {{ emptyText(order.cancelReason) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="关闭原因" :span="3">
            {{ emptyText(order.closeReason) }}
          </ElDescriptionsItem>
        </ElDescriptions>

        <ElDescriptions title="金额信息" :column="4" border class="mb-16px">
          <ElDescriptionsItem label="订单金额">
            {{ formatMoney(order.orderAmount) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="抽成比例">
            {{ formatRate(order.commissionRateSnapshot) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="平台抽成">
            {{ formatMoney(order.platformCommissionAmount) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="跑腿员收入">
            {{ formatMoney(order.runnerIncomeAmount) }}
          </ElDescriptionsItem>
        </ElDescriptions>

        <ElDescriptions title="时间节点" :column="3" border class="mb-16px">
          <ElDescriptionsItem label="期望送达">
            {{ formatTime(order.expectDeliveryTime) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="创建时间">
            {{ formatTime(order.createTime) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="更新时间">
            {{ formatTime(order.updateTime) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="支付时间">
            {{ formatTime(order.payTime) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="接单时间">
            {{ formatTime(order.acceptTime) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="取件时间">
            {{ formatTime(order.pickupTime) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="配送开始">
            {{ formatTime(order.deliveryStartTime) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="送达时间">
            {{ formatTime(order.deliveredTime) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="完成时间">
            {{ formatTime(order.completeTime) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="取消时间">
            {{ formatTime(order.cancelTime) }}
          </ElDescriptionsItem>
        </ElDescriptions>

        <ElTabs>
          <ElTabPane label="支付记录">
            <ElTable :data="detail?.payments || []" border>
              <ElTableColumn prop="paymentId" label="ID" width="90" />
              <ElTableColumn prop="payNo" label="支付单号" min-width="170" show-overflow-tooltip />
              <ElTableColumn
                prop="outTradeNo"
                label="外部交易号"
                min-width="180"
                show-overflow-tooltip
              />
              <ElTableColumn prop="payChannelText" label="渠道" width="110">
                <template #default="{ row }">
                  {{ row.payChannelText || row.payChannel || '-' }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="payAmount" label="金额" width="120">
                <template #default="{ row }">
                  {{ formatMoney(row.payAmount) }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="payStatusText" label="状态" width="110">
                <template #default="{ row }">
                  {{ row.payStatusText || row.payStatus || '-' }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="payTime" label="支付时间" width="180">
                <template #default="{ row }">
                  {{ formatTime(row.payTime) }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="createTime" label="创建时间" width="180">
                <template #default="{ row }">
                  {{ formatTime(row.createTime) }}
                </template>
              </ElTableColumn>
            </ElTable>
          </ElTabPane>

          <ElTabPane label="退款记录">
            <ElTable :data="detail?.refunds || []" border>
              <ElTableColumn prop="refundId" label="ID" width="90" />
              <ElTableColumn
                prop="refundNo"
                label="退款单号"
                min-width="170"
                show-overflow-tooltip
              />
              <ElTableColumn
                prop="outRefundNo"
                label="外部退款号"
                min-width="180"
                show-overflow-tooltip
              />
              <ElTableColumn prop="refundChannelText" label="渠道" width="110">
                <template #default="{ row }">
                  {{ row.refundChannelText || row.refundChannel || '-' }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="refundAmount" label="金额" width="120">
                <template #default="{ row }">
                  {{ formatMoney(row.refundAmount) }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="refundStatusText" label="状态" width="110">
                <template #default="{ row }">
                  {{ row.refundStatusText || row.refundStatus || '-' }}
                </template>
              </ElTableColumn>
              <ElTableColumn
                prop="refundReason"
                label="退款原因"
                min-width="180"
                show-overflow-tooltip
              />
              <ElTableColumn prop="refundTime" label="退款时间" width="180">
                <template #default="{ row }">
                  {{ formatTime(row.refundTime) }}
                </template>
              </ElTableColumn>
            </ElTable>
          </ElTabPane>

          <ElTabPane label="状态日志">
            <ElTimeline v-if="(detail?.statusLogs || []).length > 0">
              <ElTimelineItem
                v-for="item in detail?.statusLogs || []"
                :key="item.logId"
                :timestamp="formatTime(item.createTime)"
                placement="top"
              >
                <div class="timeline-title">{{
                  item.operationDesc || item.eventTypeText || '-'
                }}</div>
                <div class="timeline-desc">
                  {{ item.fromStatusText || '初始' }} -> {{ item.toStatusText || '-' }}
                </div>
                <div class="timeline-desc">
                  {{ item.operatorTypeText || '-' }} {{ item.operatorId || '' }}
                </div>
                <div v-if="item.reason" class="timeline-desc">原因：{{ item.reason }}</div>
              </ElTimelineItem>
            </ElTimeline>
            <ElEmpty v-else description="暂无状态日志" />
          </ElTabPane>
        </ElTabs>
      </template>

      <ElEmpty v-else description="暂无订单详情" />
    </div>

    <template #footer>
      <ElButton @click="visible = false">关闭</ElButton>
      <ElButton type="primary" :loading="loading" @click="emit('refresh')">刷新详情</ElButton>
      <ElButton
        v-if="order && hasPermission('order:intervene')"
        :disabled="!canInterveneOrder(order)"
        type="warning"
        @click="handleOperation('intervene')"
      >
        管理员介入
      </ElButton>
      <ElButton
        v-if="order && hasPermission('order:force-cancel')"
        :disabled="!canForceCancelOrder(order)"
        type="danger"
        @click="handleOperation('forceCancel')"
      >
        强制取消
      </ElButton>
      <ElButton
        v-if="order && hasPermission('order:force-complete')"
        :disabled="!canForceCompleteOrder(order)"
        type="success"
        @click="handleOperation('forceComplete')"
      >
        强制完成
      </ElButton>
      <ElButton
        v-if="order && hasPermission('order:close')"
        :disabled="!canCloseOrder(order)"
        type="warning"
        @click="handleOperation('close')"
      >
        关闭订单
      </ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.timeline-title {
  color: #303133;
  font-weight: 600;
}

.timeline-desc {
  margin-top: 6px;
  color: #606266;
  font-size: 13px;
}
</style>
