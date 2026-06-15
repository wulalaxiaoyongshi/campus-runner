<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminOrderStatusLogsApi } from '@/api/adminOrder'
import type { AdminOrderPageVO, OrderDetailVO, OrderStatusLogVO } from '@/api/adminOrder/types'
import { formatToDateTime } from '@/utils/dateUtil'

const props = defineProps<{
  modelValue: boolean
  order: AdminOrderPageVO | OrderDetailVO | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const loading = ref(false)
const logs = ref<OrderStatusLogVO[]>([])

const formatTime = (value?: string) => {
  return value ? formatToDateTime(value) : '-'
}

const loadLogs = async () => {
  if (!props.order) return

  loading.value = true
  try {
    const res = await getAdminOrderStatusLogsApi(props.order.orderId)
    logs.value = res.data || []
  } catch (error) {
    console.error('加载订单状态日志失败：', error)
    ElMessage.error('加载订单状态日志失败')
  } finally {
    loading.value = false
  }
}

watch(
  () => props.modelValue,
  (value) => {
    if (value) {
      loadLogs()
    } else {
      logs.value = []
    }
  },
  {
    immediate: true
  }
)
</script>

<template>
  <ElDialog v-model="visible" title="订单状态日志" width="860px" destroy-on-close>
    <ElAlert
      v-if="order"
      type="info"
      :closable="false"
      show-icon
      :title="`订单编号：${order.orderNo}`"
      class="mb-16px"
    />

    <div v-loading="loading">
      <ElTimeline v-if="logs.length > 0">
        <ElTimelineItem
          v-for="item in logs"
          :key="item.logId"
          :timestamp="formatTime(item.createTime)"
          placement="top"
        >
          <div class="log-title">
            {{ item.operationDesc || item.eventTypeText || '-' }}
          </div>
          <div class="log-desc">
            {{ item.fromStatusText || '初始' }} -> {{ item.toStatusText || '-' }}
          </div>
          <div class="log-meta">
            操作人：{{ item.operatorTypeText || '-' }} {{ item.operatorId || '' }}
          </div>
          <div v-if="item.reason" class="log-reason">原因：{{ item.reason }}</div>
        </ElTimelineItem>
      </ElTimeline>

      <ElEmpty v-else description="暂无状态日志" />
    </div>

    <template #footer>
      <ElButton @click="visible = false">关闭</ElButton>
      <ElButton type="primary" :loading="loading" @click="loadLogs">刷新</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.log-title {
  color: #303133;
  font-weight: 600;
}

.log-desc,
.log-meta,
.log-reason {
  margin-top: 6px;
  color: #606266;
  font-size: 13px;
}
</style>
