<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { pageAiToolCallLogs } from '@/api/adminAi'
import type { AiToolCallLogPageQueryParams, AiToolCallLogVO } from '@/api/adminAi/types'
import {
  AI_SCENE_OPTIONS,
  AI_TOOL_CALL_STATUS_OPTIONS,
  formatJsonText,
  getCallStatusTagType,
  getOptionLabel
} from '@/constants/adminAi'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'

const loading = ref(false)
const detailVisible = ref(false)
const tableData = ref<AiToolCallLogVO[]>([])
const total = ref(0)
const timeRange = ref<[string, string] | []>([])
const currentLog = ref<AiToolCallLogVO | null>(null)

const queryParams = reactive<AiToolCallLogPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  toolCallId: '',
  sessionId: undefined,
  messageId: undefined,
  userId: undefined,
  adminId: undefined,
  scene: undefined,
  toolName: '',
  callStatus: undefined,
  traceId: '',
  beginTime: undefined,
  endTime: undefined
})

const syncTimeRange = () => {
  if (timeRange.value.length === 2) {
    queryParams.beginTime = timeRange.value[0]
    queryParams.endTime = timeRange.value[1]
  } else {
    queryParams.beginTime = undefined
    queryParams.endTime = undefined
  }
}

const loadLogs = async () => {
  if (!hasPermission('ai:tool-call-log:query')) {
    ElMessage.error('无AI工具调用日志查询权限')
    return
  }

  syncTimeRange()
  loading.value = true
  try {
    const res = await pageAiToolCallLogs(queryParams)
    tableData.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadLogs()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.toolCallId = ''
  queryParams.sessionId = undefined
  queryParams.messageId = undefined
  queryParams.userId = undefined
  queryParams.adminId = undefined
  queryParams.scene = undefined
  queryParams.toolName = ''
  queryParams.callStatus = undefined
  queryParams.traceId = ''
  timeRange.value = []
  syncTimeRange()
  loadLogs()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadLogs()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadLogs()
}

const openDetail = (row: AiToolCallLogVO) => {
  currentLog.value = row
  detailVisible.value = true
}

onMounted(() => {
  loadLogs()
})
</script>

<template>
  <div class="admin-ai-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="100px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="调用ID">
              <ElInput
                v-model="queryParams.toolCallId"
                clearable
                placeholder="toolCallId"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="会话ID">
              <ElInputNumber v-model="queryParams.sessionId" :min="1" class="w-full" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="消息ID">
              <ElInputNumber v-model="queryParams.messageId" :min="1" class="w-full" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="用户ID">
              <ElInputNumber v-model="queryParams.userId" :min="1" class="w-full" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="管理员ID">
              <ElInputNumber v-model="queryParams.adminId" :min="1" class="w-full" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="场景">
              <ElSelect v-model="queryParams.scene" clearable class="w-full">
                <ElOption
                  v-for="item in AI_SCENE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="工具名称">
              <ElInput v-model="queryParams.toolName" clearable @keyup.enter="handleSearch" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="调用状态">
              <ElSelect v-model="queryParams.callStatus" clearable class="w-full">
                <ElOption
                  v-for="item in AI_TOOL_CALL_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="traceId">
              <ElInput v-model="queryParams.traceId" clearable @keyup.enter="handleSearch" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="创建时间">
              <ElDatePicker
                v-model="timeRange"
                type="datetimerange"
                range-separator="至"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
                value-format="YYYY-MM-DD HH:mm:ss"
                class="w-full"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem>
              <ElButton type="primary" :loading="loading" @click="handleSearch">查询</ElButton>
              <ElButton :disabled="loading" @click="handleReset">重置</ElButton>
            </ElFormItem>
          </ElCol>
        </ElRow>
      </ElForm>
    </ElCard>

    <ElCard shadow="never">
      <ElTable v-loading="loading" :data="tableData" border>
        <ElTableColumn prop="toolCallId" label="调用ID" min-width="180" show-overflow-tooltip />
        <ElTableColumn prop="scene" label="场景" width="160">
          <template #default="{ row }">{{ row.sceneName || row.scene || '-' }}</template>
        </ElTableColumn>
        <ElTableColumn prop="toolName" label="工具名称" min-width="180" show-overflow-tooltip />
        <ElTableColumn prop="callStatus" label="状态" width="100">
          <template #default="{ row }">
            <ElTag :type="getCallStatusTagType(row.callStatus)">
              {{
                row.callStatusName || getOptionLabel(AI_TOOL_CALL_STATUS_OPTIONS, row.callStatus)
              }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="durationMs" label="耗时ms" width="100" />
        <ElTableColumn prop="userId" label="用户ID" width="100" />
        <ElTableColumn prop="adminId" label="管理员ID" width="110" />
        <ElTableColumn prop="sessionId" label="会话ID" width="110" />
        <ElTableColumn prop="messageId" label="消息ID" width="110" />
        <ElTableColumn prop="traceId" label="traceId" min-width="180" show-overflow-tooltip />
        <ElTableColumn prop="errorCode" label="错误码" width="120" show-overflow-tooltip />
        <ElTableColumn prop="errorMessage" label="错误信息" min-width="180" show-overflow-tooltip />
        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">{{ formatToDateTime(row.createTime) || '-' }}</template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('ai:tool-call-log:query')"
              link
              type="primary"
              @click="openDetail(row)"
            >
              查看详情
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>

      <div class="pagination-wrapper">
        <ElPagination
          v-model:current-page="queryParams.pageNo"
          v-model:page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </ElCard>

    <ElDialog v-model="detailVisible" title="工具调用日志详情" width="920px">
      <ElDescriptions :column="2" border class="mb-16px">
        <ElDescriptionsItem label="调用ID">{{ currentLog?.toolCallId || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="工具名称">{{ currentLog?.toolName || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="状态">
          {{
            currentLog?.callStatusName ||
            getOptionLabel(AI_TOOL_CALL_STATUS_OPTIONS, currentLog?.callStatus)
          }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="耗时">{{ currentLog?.durationMs ?? '-' }} ms</ElDescriptionsItem>
        <ElDescriptionsItem label="traceId">{{ currentLog?.traceId || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="创建时间">
          {{ formatToDateTime(currentLog?.createTime) || '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem label="错误信息" :span="2">
          {{ currentLog?.errorMessage || '-' }}
        </ElDescriptionsItem>
      </ElDescriptions>

      <ElRow :gutter="16">
        <ElCol :xs="24" :md="12">
          <div class="json-title">inputJsonMasked</div>
          <pre class="json-panel">{{ formatJsonText(currentLog?.inputJsonMasked) || '-' }}</pre>
        </ElCol>
        <ElCol :xs="24" :md="12">
          <div class="json-title">resultJsonMasked</div>
          <pre class="json-panel">{{ formatJsonText(currentLog?.resultJsonMasked) || '-' }}</pre>
        </ElCol>
      </ElRow>
    </ElDialog>
  </div>
</template>

<style scoped>
.admin-ai-page {
  padding: 16px;
}

.query-card {
  margin-bottom: 16px;
}

.w-full {
  width: 100%;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.json-title {
  margin-bottom: 8px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.json-panel {
  min-height: 260px;
  max-height: 460px;
  overflow: auto;
  padding: 12px;
  margin: 0;
  border: 1px solid var(--el-border-color);
  border-radius: 4px;
  background: var(--el-fill-color-light);
  white-space: pre-wrap;
  word-break: break-word;
}
</style>
