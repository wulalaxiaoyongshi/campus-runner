<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminLoginLogPageApi } from '@/api/adminLog'
import type { AdminLoginLogPageQueryParams, AdminLoginLogPageVO } from '@/api/adminLog/types'
import {
  LOGIN_USER_TYPE_OPTIONS,
  SUCCESS_FLAG_OPTIONS,
  formatNullableText,
  getOptionLabel,
  getSuccessFlagTagType
} from '@/constants/adminLog'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'

const loading = ref(false)
const loadError = ref(false)
const tableData = ref<AdminLoginLogPageVO[]>([])
const total = ref(0)
const loginTimeRange = ref<[string, string] | []>([])

const queryParams = reactive<AdminLoginLogPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  loginUserId: undefined,
  loginUserType: undefined,
  loginAccount: '',
  loginIp: '',
  loginStatus: undefined,
  traceId: '',
  beginTime: undefined,
  endTime: undefined
})

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const syncTimeRangeToQuery = () => {
  if (Array.isArray(loginTimeRange.value) && loginTimeRange.value.length === 2) {
    queryParams.beginTime = loginTimeRange.value[0]
    queryParams.endTime = loginTimeRange.value[1]
  } else {
    queryParams.beginTime = undefined
    queryParams.endTime = undefined
  }
}

const loadLoginLogPage = async () => {
  if (!hasPermission('login-log:list')) {
    ElMessage.error('无登录日志权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true
  loadError.value = false

  try {
    const res = await getAdminLoginLogPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      loginUserId: queryParams.loginUserId,
      loginUserType: queryParams.loginUserType,
      loginAccount: queryParams.loginAccount,
      loginIp: queryParams.loginIp,
      loginStatus: queryParams.loginStatus,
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
  loadLoginLogPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.loginUserId = undefined
  queryParams.loginUserType = undefined
  queryParams.loginAccount = ''
  queryParams.loginIp = ''
  queryParams.loginStatus = undefined
  queryParams.traceId = ''
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  loginTimeRange.value = []
  loadLoginLogPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadLoginLogPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadLoginLogPage()
}

onMounted(() => {
  loadLoginLogPage()
})
</script>

<template>
  <div class="admin-log-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="用户ID">
              <ElInputNumber
                v-model="queryParams.loginUserId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入登录用户ID"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="用户类型">
              <ElSelect
                v-model="queryParams.loginUserType"
                clearable
                placeholder="请选择用户类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in LOGIN_USER_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="登录账号">
              <ElInput
                v-model="queryParams.loginAccount"
                clearable
                placeholder="请输入登录账号"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="登录IP">
              <ElInput
                v-model="queryParams.loginIp"
                clearable
                placeholder="请输入登录IP"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="登录状态">
              <ElSelect
                v-model="queryParams.loginStatus"
                clearable
                placeholder="请选择登录状态"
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
            <ElFormItem label="登录时间">
              <ElDatePicker
                v-model="loginTimeRange"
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
          <span>登录日志</span>
          <ElButton :loading="loading" @click="loadLoginLogPage">刷新</ElButton>
        </div>
      </template>

      <ElAlert
        v-if="loadError"
        title="登录日志加载失败"
        type="error"
        show-icon
        :closable="false"
        class="mb-16px"
      >
        <template #default>
          <ElButton link type="primary" @click="loadLoginLogPage">重新加载</ElButton>
        </template>
      </ElAlert>

      <ElTable v-loading="loading" :data="tableData" border row-key="logId">
        <ElTableColumn prop="logId" label="日志ID" width="100" fixed="left" />
        <ElTableColumn prop="loginUserId" label="用户ID" width="100">
          <template #default="{ row }">{{ formatNullableText(row.loginUserId) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="loginUserType" label="用户类型" width="120">
          <template #default="{ row }">
            {{
              row.loginUserTypeText || getOptionLabel(LOGIN_USER_TYPE_OPTIONS, row.loginUserType)
            }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="loginAccount" label="登录账号" min-width="160">
          <template #default="{ row }">{{ formatNullableText(row.loginAccount) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="loginIpMasked" label="登录IP" width="140">
          <template #default="{ row }">{{ formatNullableText(row.loginIpMasked) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="loginStatus" label="状态" width="100">
          <template #default="{ row }">
            <ElTag :type="getSuccessFlagTagType(row.loginStatus)">
              {{ row.loginStatusText || getOptionLabel(SUCCESS_FLAG_OPTIONS, row.loginStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="failReason" label="失败原因" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ formatNullableText(row.failReason) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="loginDevice" label="设备" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ formatNullableText(row.loginDevice) }}</template>
        </ElTableColumn>
        <ElTableColumn
          prop="userAgentSummary"
          label="User-Agent"
          min-width="220"
          show-overflow-tooltip
        >
          <template #default="{ row }">{{ formatNullableText(row.userAgentSummary) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="traceId" label="Trace ID" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ formatNullableText(row.traceId) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="loginTime" label="登录时间" width="180">
          <template #default="{ row }">{{ formatTime(row.loginTime) }}</template>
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
