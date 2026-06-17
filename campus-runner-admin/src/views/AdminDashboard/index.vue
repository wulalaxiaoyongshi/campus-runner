<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminDashboardOverviewApi } from '@/api/adminDashboard'
import type { AdminDashboardOverviewVO } from '@/api/adminDashboard/types'
import { formatMoney } from '@/constants/adminWallet'
import { hasPermission } from '@/utils/permission'

type OverviewItem = {
  label: string
  value: string
  icon: string
  accent: string
}

const loading = ref(false)
const loadError = ref(false)
const overview = ref<AdminDashboardOverviewVO | null>(null)

const formatCount = (value?: number | null) => {
  if (value === undefined || value === null) return '0'
  return String(value)
}

const getOverviewItems = (): OverviewItem[] => {
  const data = overview.value

  return [
    {
      label: '今日订单',
      value: formatCount(data?.todayOrderCount),
      icon: 'ep:tickets',
      accent: 'blue'
    },
    {
      label: '今日完成',
      value: formatCount(data?.todayCompletedOrderCount),
      icon: 'ep:circle-check',
      accent: 'green'
    },
    {
      label: '待接单',
      value: formatCount(data?.waitingAcceptOrderCount),
      icon: 'ep:timer',
      accent: 'orange'
    },
    {
      label: '处理中投诉',
      value: formatCount(data?.processingComplaintCount),
      icon: 'ep:warning',
      accent: 'red'
    },
    {
      label: '待审核跑腿员',
      value: formatCount(data?.pendingRunnerApplicationCount),
      icon: 'ep:user',
      accent: 'purple'
    },
    {
      label: '待审核提现',
      value: formatCount(data?.pendingWithdrawCount),
      icon: 'ep:wallet',
      accent: 'orange'
    },
    {
      label: '今日平台收入',
      value: formatMoney(data?.todayPlatformIncome),
      icon: 'ep:money',
      accent: 'green'
    }
  ]
}

const loadOverview = async () => {
  if (!hasPermission('dashboard:view')) {
    ElMessage.error('无工作台查看权限')
    return
  }

  loading.value = true
  loadError.value = false

  try {
    const res = await getAdminDashboardOverviewApi()
    overview.value = res.data || null
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadOverview()
})
</script>

<template>
  <div class="admin-dashboard-page">
    <ElCard shadow="never">
      <template #header>
        <div class="card-header">
          <span>工作台</span>
          <ElButton :loading="loading" @click="loadOverview">刷新</ElButton>
        </div>
      </template>

      <ElAlert
        v-if="loadError"
        title="工作台数据加载失败"
        type="error"
        show-icon
        :closable="false"
        class="mb-16px"
      >
        <template #default>
          <ElButton link type="primary" @click="loadOverview">重新加载</ElButton>
        </template>
      </ElAlert>

      <ElSkeleton :loading="loading && !overview" animated :rows="4">
        <div class="overview-grid">
          <div v-for="item in getOverviewItems()" :key="item.label" class="overview-card">
            <div :class="['overview-icon', item.accent]">
              <Icon :icon="item.icon" />
            </div>
            <div class="overview-content">
              <div class="overview-label">{{ item.label }}</div>
              <div class="overview-value">{{ item.value }}</div>
            </div>
          </div>
        </div>
      </ElSkeleton>
    </ElCard>
  </div>
</template>

<style scoped>
.admin-dashboard-page {
  padding: 16px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.overview-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 16px;
}

.overview-card {
  display: flex;
  align-items: center;
  min-height: 104px;
  padding: 20px;
  border-radius: 8px;
  background: var(--el-bg-color-page);
}

.overview-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  margin-right: 16px;
  border-radius: 8px;
  font-size: 24px;
}

.overview-icon.blue {
  color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}

.overview-icon.green {
  color: var(--el-color-success);
  background: var(--el-color-success-light-9);
}

.overview-icon.orange {
  color: var(--el-color-warning);
  background: var(--el-color-warning-light-9);
}

.overview-icon.red {
  color: var(--el-color-danger);
  background: var(--el-color-danger-light-9);
}

.overview-icon.purple {
  color: #7c3aed;
  background: #f3e8ff;
}

.overview-label {
  color: var(--el-text-color-secondary);
  font-size: 14px;
}

.overview-value {
  margin-top: 8px;
  color: var(--el-text-color-primary);
  font-size: 26px;
  font-weight: 600;
}
</style>
