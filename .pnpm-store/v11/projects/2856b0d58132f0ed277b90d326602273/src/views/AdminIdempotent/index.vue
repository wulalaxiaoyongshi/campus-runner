<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminIdempotentPageApi } from '@/api/adminIdempotent'
import type {
  AdminIdempotentPageQueryParams,
  AdminIdempotentPageVO
} from '@/api/adminIdempotent/types'
import {
  IDEMPOTENT_BIZ_TYPE_OPTIONS,
  IDEMPOTENT_PROCESS_STATUS_OPTIONS,
  formatNullableText,
  getIdempotentStatusTagType,
  getOptionLabel
} from '@/constants/adminIdempotent'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'

const loading = ref(false)
const loadError = ref(false)
const tableData = ref<AdminIdempotentPageVO[]>([])
const total = ref(0)
const createTimeRange = ref<[string, string] | []>([])

const queryParams = reactive<AdminIdempotentPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  bizType: undefined,
  bizId: undefined,
  bizNo: '',
  idempotentKey: '',
  processStatus: undefined,
  onlyTimeoutProcessing: undefined,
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

const loadIdempotentPage = async () => {
  if (!hasPermission('idempotent-record:list')) {
    ElMessage.error('无幂等记录权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true
  loadError.value = false

  try {
    const res = await getAdminIdempotentPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      bizType: queryParams.bizType,
      bizId: queryParams.bizId,
      bizNo: queryParams.bizNo,
      idempotentKey: queryParams.idempotentKey,
      processStatus: queryParams.processStatus,
      onlyTimeoutProcessing: queryParams.onlyTimeoutProcessing,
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
  loadIdempotentPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.bizType = undefined
  queryParams.bizId = undefined
  queryParams.bizNo = ''
  queryParams.idempotentKey = ''
  queryParams.processStatus = undefined
  queryParams.onlyTimeoutProcessing = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  createTimeRange.value = []
  loadIdempotentPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadIdempotentPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadIdempotentPage()
}

onMounted(() => {
  loadIdempotentPage()
})
</script>

<template>
  <div class="admin-idempotent-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="100px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="业务类型">
              <ElSelect
                v-model="queryParams.bizType"
                clearable
                placeholder="请选择业务类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in IDEMPOTENT_BIZ_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="业务ID">
              <ElInputNumber
                v-model="queryParams.bizId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入业务ID"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="业务编号">
              <ElInput
                v-model="queryParams.bizNo"
                clearable
                placeholder="请输入业务编号"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="幂等键">
              <ElInput
                v-model="queryParams.idempotentKey"
                clearable
                placeholder="请输入幂等键"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="处理状态">
              <ElSelect
                v-model="queryParams.processStatus"
                clearable
                placeholder="请选择处理状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in IDEMPOTENT_PROCESS_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="超时处理中">
              <ElSelect
                v-model="queryParams.onlyTimeoutProcessing"
                clearable
                placeholder="是否仅看超时"
                class="w-[100%]"
              >
                <ElOption label="是" :value="true" />
                <ElOption label="否" :value="false" />
              </ElSelect>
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
          <span>幂等记录</span>
          <ElButton :loading="loading" @click="loadIdempotentPage">刷新</ElButton>
        </div>
      </template>

      <ElAlert
        v-if="loadError"
        title="幂等记录加载失败"
        type="error"
        show-icon
        :closable="false"
        class="mb-16px"
      >
        <template #default>
          <ElButton link type="primary" @click="loadIdempotentPage">重新加载</ElButton>
        </template>
      </ElAlert>

      <ElTable v-loading="loading" :data="tableData" border row-key="recordId">
        <ElTableColumn prop="recordId" label="记录ID" width="100" fixed="left" />
        <ElTableColumn prop="idempotentKey" label="幂等键" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ formatNullableText(row.idempotentKey) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="bizType" label="业务类型" width="150">
          <template #default="{ row }">
            {{ row.bizTypeText || getOptionLabel(IDEMPOTENT_BIZ_TYPE_OPTIONS, row.bizType) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="bizId" label="业务ID" width="100">
          <template #default="{ row }">{{ formatNullableText(row.bizId) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="bizNo" label="业务编号" width="170">
          <template #default="{ row }">{{ formatNullableText(row.bizNo) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="processStatus" label="处理状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getIdempotentStatusTagType(row.processStatus)">
              {{
                row.processStatusText ||
                getOptionLabel(IDEMPOTENT_PROCESS_STATUS_OPTIONS, row.processStatus)
              }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="timeoutProcessing" label="超时处理中" width="120">
          <template #default="{ row }">
            <ElTag :type="row.timeoutProcessing ? 'danger' : 'info'">
              {{ row.timeoutProcessing ? '是' : '否' }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="expireTime" label="过期时间" width="180">
          <template #default="{ row }">{{ formatTime(row.expireTime) }}</template>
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
.admin-idempotent-page {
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
