<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminAuditLogPageApi } from '@/api/adminLog'
import type { AdminAuditLogPageQueryParams, AdminAuditLogPageVO } from '@/api/adminLog/types'
import {
  SUCCESS_FLAG_OPTIONS,
  formatNullableText,
  getOptionLabel,
  getSuccessFlagTagType
} from '@/constants/adminLog'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'

const loading = ref(false)
const loadError = ref(false)
const tableData = ref<AdminAuditLogPageVO[]>([])
const total = ref(0)
const operationTimeRange = ref<[string, string] | []>([])

const queryParams = reactive<AdminAuditLogPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  adminId: undefined,
  adminUsername: '',
  moduleName: '',
  operationType: '',
  bizNo: '',
  successFlag: undefined,
  traceId: '',
  beginTime: undefined,
  endTime: undefined
})

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const syncTimeRangeToQuery = () => {
  if (Array.isArray(operationTimeRange.value) && operationTimeRange.value.length === 2) {
    queryParams.beginTime = operationTimeRange.value[0]
    queryParams.endTime = operationTimeRange.value[1]
  } else {
    queryParams.beginTime = undefined
    queryParams.endTime = undefined
  }
}

const loadAuditLogPage = async () => {
  if (!hasPermission('audit-log:list')) {
    ElMessage.error('无审计日志权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true
  loadError.value = false

  try {
    const res = await getAdminAuditLogPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      adminId: queryParams.adminId,
      adminUsername: queryParams.adminUsername,
      moduleName: queryParams.moduleName,
      operationType: queryParams.operationType,
      bizNo: queryParams.bizNo,
      successFlag: queryParams.successFlag,
      traceId: queryParams.traceId,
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
  loadAuditLogPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.adminId = undefined
  queryParams.adminUsername = ''
  queryParams.moduleName = ''
  queryParams.operationType = ''
  queryParams.bizNo = ''
  queryParams.successFlag = undefined
  queryParams.traceId = ''
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  operationTimeRange.value = []
  loadAuditLogPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadAuditLogPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadAuditLogPage()
}

onMounted(() => {
  loadAuditLogPage()
})
</script>

<template>
  <div class="admin-log-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="管理员ID">
              <ElInputNumber
                v-model="queryParams.adminId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入管理员ID"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="用户名">
              <ElInput
                v-model="queryParams.adminUsername"
                clearable
                placeholder="请输入管理员用户名"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="模块">
              <ElInput
                v-model="queryParams.moduleName"
                clearable
                placeholder="请输入模块名称"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="操作类型">
              <ElInput
                v-model="queryParams.operationType"
                clearable
                placeholder="请输入操作类型"
                @keyup.enter="handleSearch"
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
            <ElFormItem label="结果">
              <ElSelect
                v-model="queryParams.successFlag"
                clearable
                placeholder="请选择操作结果"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in SUCCESS_FLAG_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="Trace ID">
              <ElInput
                v-model="queryParams.traceId"
                clearable
                placeholder="请输入 Trace ID"
                @keyup.enter="handleSearch"
              />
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
            <ElFormItem label="操作时间">
              <ElDatePicker
                v-model="operationTimeRange"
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
          <span>审计日志</span>
          <ElButton :loading="loading" @click="loadAuditLogPage">刷新</ElButton>
        </div>
      </template>

      <ElAlert
        v-if="loadError"
        title="审计日志加载失败"
        type="error"
        show-icon
        :closable="false"
        class="mb-16px"
      >
        <template #default>
          <ElButton link type="primary" @click="loadAuditLogPage">重新加载</ElButton>
        </template>
      </ElAlert>

      <ElTable v-loading="loading" :data="tableData" border row-key="logId">
        <ElTableColumn prop="logId" label="日志ID" width="100" fixed="left" />
        <ElTableColumn prop="adminUsername" label="管理员" width="140">
          <template #default="{ row }">
            {{ formatNullableText(row.adminUsername) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="moduleName" label="模块" width="130" />
        <ElTableColumn prop="operationType" label="操作类型" width="130" />
        <ElTableColumn prop="bizNo" label="业务编号" width="170">
          <template #default="{ row }">{{ formatNullableText(row.bizNo) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="requestMethod" label="方法" width="90" />
        <ElTableColumn prop="requestUri" label="请求地址" min-width="220" show-overflow-tooltip />
        <ElTableColumn prop="requestIpMasked" label="IP" width="140">
          <template #default="{ row }">{{ formatNullableText(row.requestIpMasked) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="successFlag" label="结果" width="100">
          <template #default="{ row }">
            <ElTag :type="getSuccessFlagTagType(row.successFlag)">
              {{ row.successFlagText || getOptionLabel(SUCCESS_FLAG_OPTIONS, row.successFlag) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="errorMessage" label="错误信息" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ formatNullableText(row.errorMessage) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="traceId" label="Trace ID" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ formatNullableText(row.traceId) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="operationTime" label="操作时间" width="180">
          <template #default="{ row }">{{ formatTime(row.operationTime) }}</template>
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
.admin-log-page {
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
