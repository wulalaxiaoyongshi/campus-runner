<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createOpsAiSession,
  exportOpsAiQuery,
  feedbackOpsAiQuery,
  getOpsAiQueryResult,
  getOpsAiSession,
  listOpsMetricCatalog,
  pageOpsAiQueryHistory,
  pageOpsAiSessions,
  queryOpsAi,
  streamOpsAiQuery
} from '@/api/adminAiOperations'
import type {
  OpsAiQueryHistoryVO,
  OpsAiQueryResultVO,
  OpsAiSessionVO,
  OpsMetricCatalogVO
} from '@/api/adminAiOperations/types'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const sessionLoading = ref(false)
const queryLoading = ref(false)
const catalogLoading = ref(false)
const historyLoading = ref(false)
const exportLoading = ref(false)
const sessions = ref<OpsAiSessionVO[]>([])
const metricCatalog = ref<OpsMetricCatalogVO[]>([])
const queryHistory = ref<OpsAiQueryHistoryVO[]>([])
const currentSession = ref<OpsAiSessionVO | null>(null)
const currentResult = ref<OpsAiQueryResultVO | null>(null)
const streamText = ref('')
const streamEvents = ref<Array<{ event?: string; data?: string }>>([])
const sessionTotal = ref(0)
const historyTotal = ref(0)
const streamAbortController = ref<AbortController | null>(null)

const sessionQuery = reactive({
  pageNo: 1,
  pageSize: 10
})

const historyQuery = reactive({
  pageNo: 1,
  pageSize: 10,
  sessionId: undefined as number | undefined,
  status: ''
})

const createForm = reactive({
  title: '',
  defaultSchoolId: undefined as number | undefined,
  defaultCampusId: undefined as number | undefined
})

const queryForm = reactive({
  question: '',
  preferredChartType: 'AUTO' as 'AUTO' | 'TABLE' | 'LINE' | 'BAR' | 'PIE' | 'NONE',
  filtersJson: '{}',
  useStream: true,
  requestId: ''
})

const chartTypeWhitelist = ['line', 'bar', 'pie', 'table', 'LINE', 'BAR', 'PIE', 'TABLE']

const formatTime = (value?: string | null) => (value ? formatToDateTime(value) : '-')
const formatText = (value?: string | number | null) => {
  if (value === undefined || value === null || value === '') return '-'
  return String(value)
}

const parseFilters = () => {
  if (!queryForm.filtersJson.trim()) return undefined
  try {
    return JSON.parse(queryForm.filtersJson)
  } catch {
    ElMessage.error('筛选条件必须是合法 JSON')
    throw new Error('Invalid filters JSON')
  }
}

const safeChartSpec = (result?: OpsAiQueryResultVO | null) => {
  const chartSpec = result?.chartSpec || {}
  const rawType = chartSpec.type || chartSpec.chartType
  if (rawType && chartTypeWhitelist.includes(String(rawType))) {
    return chartSpec
  }
  return {
    type: 'table',
    fallbackReason: rawType ? `不支持的图表类型：${String(rawType)}` : '未返回图表类型',
    raw: chartSpec
  }
}

const loadSessions = async () => {
  if (!hasPermission('ai-operations:query')) {
    ElMessage.error('无运营 AI 查询权限')
    return
  }

  sessionLoading.value = true
  try {
    const res = await pageOpsAiSessions(sessionQuery)
    sessions.value = res.data?.records || []
    sessionTotal.value = res.data?.total || 0
    if (!currentSession.value && sessions.value.length > 0) {
      await selectSession(sessions.value[0])
    }
  } finally {
    sessionLoading.value = false
  }
}

const loadCatalog = async () => {
  catalogLoading.value = true
  try {
    const res = await listOpsMetricCatalog()
    metricCatalog.value = res.data || []
  } finally {
    catalogLoading.value = false
  }
}

const loadHistory = async () => {
  historyLoading.value = true
  try {
    const res = await pageOpsAiQueryHistory({
      pageNo: historyQuery.pageNo,
      pageSize: historyQuery.pageSize,
      sessionId: historyQuery.sessionId,
      status: historyQuery.status || undefined
    })
    queryHistory.value = res.data?.records || []
    historyTotal.value = res.data?.total || 0
  } finally {
    historyLoading.value = false
  }
}

const selectSession = async (session: OpsAiSessionVO) => {
  if (!session.sessionId) return
  const res = await getOpsAiSession(session.sessionId)
  currentSession.value = res.data || session
  historyQuery.sessionId = session.sessionId
  historyQuery.pageNo = 1
  await loadHistory()
}

const createSession = async () => {
  const res = await createOpsAiSession({
    title: createForm.title || undefined,
    defaultSchoolId: createForm.defaultSchoolId,
    defaultCampusId: createForm.defaultCampusId
  })
  currentSession.value = res.data || null
  createForm.title = ''
  createForm.defaultSchoolId = undefined
  createForm.defaultCampusId = undefined
  await loadSessions()
  ElMessage.success('会话已创建')
}

const stopStream = () => {
  streamAbortController.value?.abort()
  streamAbortController.value = null
}

const parseStreamJson = (data: string) => {
  try {
    return JSON.parse(data) as unknown
  } catch {
    return undefined
  }
}

const isPlainObject = (value: unknown): value is Record<string, unknown> => {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

const readTextField = (payload: Record<string, unknown>) => {
  const text = payload.text ?? payload.answer ?? payload.delta
  if (text === undefined || text === null) return ''
  return String(text)
}

const mergeCurrentResult = (patch: Partial<OpsAiQueryResultVO>) => {
  if (!patch.queryId && !currentResult.value) return
  currentResult.value = {
    ...(currentResult.value || { queryId: patch.queryId as number }),
    ...patch
  }
}

const appendStreamEvent = (event?: string, data?: string) => {
  streamEvents.value.push({ event, data })
  if (!data || event === 'heartbeat') return

  const parsed = parseStreamJson(data)
  if (parsed === undefined) {
    if (event === 'analysis_delta' || event === 'data' || !event) {
      streamText.value += data
    }
    return
  }

  if (event === 'analysis_delta' || !event) {
    if (isPlainObject(parsed)) {
      const text = readTextField(parsed)
      if (text) streamText.value += text
      if (typeof parsed.queryId === 'number') {
        mergeCurrentResult(parsed as Partial<OpsAiQueryResultVO>)
      }
    }
    return
  }

  if (event === 'data' && Array.isArray(parsed)) {
    mergeCurrentResult({ dataSeries: parsed as OpsAiQueryResultVO['dataSeries'] })
    return
  }

  if (event === 'chart' && isPlainObject(parsed)) {
    mergeCurrentResult({ chartSpec: parsed })
    return
  }

  if (event === 'done' && isPlainObject(parsed)) {
    const result = parsed as OpsAiQueryResultVO
    currentResult.value = result
    streamText.value = result.answer || streamText.value
    return
  }

  if (isPlainObject(parsed) && typeof parsed.queryId === 'number') {
    mergeCurrentResult(parsed as Partial<OpsAiQueryResultVO>)
  }
}

const runQuery = async () => {
  if (!currentSession.value) {
    ElMessage.warning('请先选择或创建会话')
    return
  }
  if (!queryForm.question.trim()) {
    ElMessage.warning('请输入运营问题')
    return
  }
  if (!hasPermission('ai-operations:execute')) {
    ElMessage.error('无运营 AI 执行权限')
    return
  }

  stopStream()
  queryLoading.value = true
  currentResult.value = null
  streamText.value = ''
  streamEvents.value = []
  const requestId = queryForm.requestId || createRequestId()
  queryForm.requestId = requestId

  const payload = {
    requestId,
    question: queryForm.question.trim(),
    preferredChartType: queryForm.preferredChartType,
    filters: parseFilters()
  }

  try {
    if (queryForm.useStream) {
      const controller = new AbortController()
      streamAbortController.value = controller
      await streamOpsAiQuery(currentSession.value.sessionId, payload, {
        signal: controller.signal,
        onEvent: (event) => {
          appendStreamEvent(event.event, event.data)
          if (event.event === 'done') {
            stopStream()
          }
          if (event.event === 'error') {
            ElMessage.error(event.data || '运营 AI 流式查询失败')
          }
        }
      })
    } else {
      const res = await queryOpsAi(currentSession.value.sessionId, payload)
      currentResult.value = res.data || null
    }

    queryForm.requestId = ''
    await loadHistory()
    await nextTick()
  } finally {
    queryLoading.value = false
  }
}

const openHistoryResult = async (row: OpsAiQueryHistoryVO) => {
  if (!row.queryId) return
  const res = await getOpsAiQueryResult(row.queryId)
  currentResult.value = res.data || null
  streamText.value = currentResult.value?.answer || ''
}

const feedbackResult = async (feedbackType: 'HELPFUL' | 'NOT_HELPFUL' | 'INCORRECT_DATA') => {
  if (!currentResult.value?.queryId) return
  await feedbackOpsAiQuery(currentResult.value.queryId, {
    feedbackType,
    comment: ''
  })
  ElMessage.success('反馈已提交')
}

const exportResult = async () => {
  if (!currentResult.value?.queryId || exportLoading.value) return
  if (!hasPermission('ai-operations:export')) {
    ElMessage.error('无导出权限')
    return
  }
  await ElMessageBox.confirm('确认提交运营 AI 查询结果导出任务？', '导出确认', {
    confirmButtonText: '提交导出',
    cancelButtonText: '取消',
    type: 'warning'
  })
  exportLoading.value = true
  try {
    await exportOpsAiQuery(currentResult.value.queryId, {
      requestId: createRequestId(),
      format: 'XLSX',
      includeChart: true
    })
    ElMessage.success('导出任务已受理，请到文件或任务中心查看')
  } finally {
    exportLoading.value = false
  }
}

onMounted(() => {
  loadSessions()
  loadCatalog()
})

onBeforeUnmount(() => {
  stopStream()
})
</script>

<template>
  <div class="ops-ai-page">
    <div class="ops-layout">
      <ElCard shadow="never" class="side-card">
        <template #header>
          <div class="card-header">
            <span>运营 AI 会话</span>
            <ElButton size="small" @click="loadSessions">刷新</ElButton>
          </div>
        </template>

        <ElForm :model="createForm" label-width="76px" class="create-session-form">
          <ElFormItem label="标题">
            <ElInput v-model="createForm.title" maxlength="64" placeholder="可选" />
          </ElFormItem>
          <ElFormItem label="学校ID">
            <ElInputNumber
              v-model="createForm.defaultSchoolId"
              :min="1"
              :controls="false"
              class="w-[100%]"
            />
          </ElFormItem>
          <ElFormItem label="校区ID">
            <ElInputNumber
              v-model="createForm.defaultCampusId"
              :min="1"
              :controls="false"
              class="w-[100%]"
            />
          </ElFormItem>
          <ElButton type="primary" class="w-[100%]" @click="createSession">新建会话</ElButton>
        </ElForm>

        <ElDivider />

        <ElTable
          v-loading="sessionLoading"
          :data="sessions"
          border
          row-key="sessionId"
          highlight-current-row
          @row-click="selectSession"
        >
          <ElTableColumn prop="title" label="会话" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ row.title || `会话 ${row.sessionId}` }}</template>
          </ElTableColumn>
          <ElTableColumn prop="lastQueryTime" label="最近查询" width="160">
            <template #default="{ row }">{{ formatTime(row.lastQueryTime) }}</template>
          </ElTableColumn>
        </ElTable>
        <div class="pagination-wrapper">
          <ElPagination
            v-model:current-page="sessionQuery.pageNo"
            v-model:page-size="sessionQuery.pageSize"
            :total="sessionTotal"
            small
            layout="prev, pager, next"
            @current-change="loadSessions"
          />
        </div>
      </ElCard>

      <ElCard shadow="never" class="main-card">
        <template #header>
          <div class="card-header">
            <span>{{
              currentSession?.title ||
              (currentSession ? `会话 ${currentSession.sessionId}` : '运营数据 AI 助手')
            }}</span>
            <ElTag type="warning" effect="plain">AI 结果仅供辅助分析，最终运营判断由人工确认</ElTag>
          </div>
        </template>

        <ElForm :model="queryForm" label-position="top">
          <ElFormItem label="问题">
            <ElInput
              v-model="queryForm.question"
              type="textarea"
              :rows="3"
              maxlength="1000"
              show-word-limit
              placeholder="例如：最近 7 天各校区订单取消率是否异常？"
              @input="queryForm.requestId = ''"
            />
          </ElFormItem>
          <ElRow :gutter="12">
            <ElCol :xs="24" :md="8">
              <ElFormItem label="图表偏好">
                <ElSelect v-model="queryForm.preferredChartType" class="w-[100%]">
                  <ElOption label="自动" value="AUTO" />
                  <ElOption label="表格" value="TABLE" />
                  <ElOption label="折线图" value="LINE" />
                  <ElOption label="柱状图" value="BAR" />
                  <ElOption label="饼图" value="PIE" />
                  <ElOption label="不需要图表" value="NONE" />
                </ElSelect>
              </ElFormItem>
            </ElCol>
            <ElCol :xs="24" :md="16">
              <ElFormItem label="筛选条件 JSON">
                <ElInput v-model="queryForm.filtersJson" />
              </ElFormItem>
            </ElCol>
          </ElRow>
          <div class="query-actions">
            <ElSwitch
              v-model="queryForm.useStream"
              active-text="流式输出"
              inactive-text="普通查询"
            />
            <div>
              <ElButton v-if="streamAbortController" @click="stopStream">停止输出</ElButton>
              <ElButton type="primary" :loading="queryLoading" @click="runQuery">执行查询</ElButton>
            </div>
          </div>
        </ElForm>

        <ElDivider />

        <ElEmpty v-if="!streamText && !currentResult" description="暂无查询结果" />
        <template v-else>
          <div class="answer">{{ streamText || currentResult?.answer || '-' }}</div>
          <ElDescriptions :column="2" border class="mt-16px">
            <ElDescriptionsItem label="queryId">{{
              currentResult?.queryId || '-'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="状态">{{
              currentResult?.statusName || currentResult?.status || '-'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="置信度">
              {{ formatText(currentResult?.confidence) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="生成时间">{{
              formatTime(currentResult?.createTime)
            }}</ElDescriptionsItem>
          </ElDescriptions>

          <ElAlert
            v-if="currentResult?.limitations?.length"
            class="mt-16px"
            title="限制条件"
            type="warning"
            :closable="false"
            show-icon
          >
            <ul>
              <li v-for="item in currentResult.limitations" :key="item">{{ item }}</li>
            </ul>
          </ElAlert>

          <ElCollapse class="mt-16px">
            <ElCollapseItem title="安全图表协议预览">
              <pre>{{ JSON.stringify(safeChartSpec(currentResult), null, 2) }}</pre>
            </ElCollapseItem>
            <ElCollapseItem title="数据序列">
              <pre>{{ JSON.stringify(currentResult?.dataSeries || [], null, 2) }}</pre>
            </ElCollapseItem>
            <ElCollapseItem title="工具调用摘要">
              <pre>{{ JSON.stringify(currentResult?.toolCalls || [], null, 2) }}</pre>
            </ElCollapseItem>
            <ElCollapseItem title="流式事件">
              <pre>{{ JSON.stringify(streamEvents, null, 2) }}</pre>
            </ElCollapseItem>
          </ElCollapse>

          <div class="result-actions">
            <ElButton @click="feedbackResult('HELPFUL')">有帮助</ElButton>
            <ElButton @click="feedbackResult('NOT_HELPFUL')">无帮助</ElButton>
            <ElButton @click="feedbackResult('INCORRECT_DATA')">数据不准确</ElButton>
            <ElButton
              v-if="hasPermission('ai-operations:export')"
              type="primary"
              :loading="exportLoading"
              @click="exportResult"
            >
              导出结果
            </ElButton>
          </div>
        </template>
      </ElCard>

      <div class="right-panel">
        <ElCard shadow="never">
          <template #header>
            <div class="card-header">
              <span>指标目录</span>
              <ElButton size="small" @click="loadCatalog">刷新</ElButton>
            </div>
          </template>
          <ElTable v-loading="catalogLoading" :data="metricCatalog" border height="280">
            <ElTableColumn prop="metricCode" label="编码" min-width="130" show-overflow-tooltip />
            <ElTableColumn prop="metricName" label="名称" min-width="120" show-overflow-tooltip />
            <ElTableColumn prop="dataFreshness" label="新鲜度" width="100" />
          </ElTable>
        </ElCard>

        <ElCard shadow="never" class="mt-16px">
          <template #header>
            <div class="card-header">
              <span>查询历史</span>
              <ElButton size="small" @click="loadHistory">刷新</ElButton>
            </div>
          </template>
          <ElTable
            v-loading="historyLoading"
            :data="queryHistory"
            border
            row-key="queryId"
            @row-click="openHistoryResult"
          >
            <ElTableColumn prop="question" label="问题" min-width="180" show-overflow-tooltip />
            <ElTableColumn prop="statusName" label="状态" width="90">
              <template #default="{ row }">{{ row.statusName || row.status || '-' }}</template>
            </ElTableColumn>
            <ElTableColumn label="时间" width="150">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </ElTableColumn>
          </ElTable>
          <div class="pagination-wrapper">
            <ElPagination
              v-model:current-page="historyQuery.pageNo"
              v-model:page-size="historyQuery.pageSize"
              :total="historyTotal"
              small
              layout="prev, pager, next"
              @current-change="loadHistory"
            />
          </div>
        </ElCard>
      </div>
    </div>
  </div>
</template>

<style scoped>
.ops-layout {
  display: grid;
  grid-template-columns: 360px minmax(440px, 1fr) 420px;
  gap: 16px;
}

.card-header,
.query-actions,
.result-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.create-session-form {
  margin-bottom: 8px;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.answer {
  min-height: 88px;
  padding: 14px;
  white-space: pre-wrap;
  word-break: break-word;
  border: 1px solid var(--el-border-color-light);
  border-radius: 6px;
  background: var(--el-fill-color-lighter);
}

.result-actions {
  justify-content: flex-end;
  margin-top: 16px;
}

pre {
  max-height: 260px;
  padding: 10px;
  overflow: auto;
  background: var(--el-fill-color-light);
  border-radius: 4px;
}

@media (max-width: 1400px) {
  .ops-layout {
    grid-template-columns: 320px minmax(420px, 1fr);
  }

  .right-panel {
    grid-column: 1 / -1;
  }
}

@media (max-width: 980px) {
  .ops-layout {
    grid-template-columns: 1fr;
  }
}
</style>
