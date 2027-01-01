<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  closeHumanServiceConversation,
  getHumanServiceConversation,
  pageAiUnansweredQuestions,
  pageHumanServiceConversations,
  replyHumanServiceConversation,
  takeoverHumanServiceConversation,
  transferHumanServiceConversation
} from '@/api/adminAiCustomerService'
import type {
  AiCustomerMessageVO,
  HumanServiceConversationPageQueryParams,
  HumanServiceConversationVO,
  UnansweredQuestionPageQueryParams,
  UnansweredQuestionVO
} from '@/api/adminAiCustomerService/types'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const loading = ref(false)
const detailLoading = ref(false)
const unansweredLoading = ref(false)
const submitLoading = ref(false)
const activeTab = ref('conversations')
const conversations = ref<HumanServiceConversationVO[]>([])
const unansweredQuestions = ref<UnansweredQuestionVO[]>([])
const total = ref(0)
const unansweredTotal = ref(0)
const currentConversation = ref<HumanServiceConversationVO | null>(null)
const currentConversationId = ref<number | null>(null)
const transferVisible = ref(false)
const closeVisible = ref(false)
const transferFormRef = ref<FormInstance>()
const closeFormRef = ref<FormInstance>()

const queryParams = reactive<HumanServiceConversationPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  conversationNo: '',
  sessionId: undefined,
  status: '',
  priority: '',
  agentAdminId: undefined,
  userId: undefined,
  orderId: undefined,
  orderNo: '',
  beginTime: undefined,
  endTime: undefined
})

const unansweredQuery = reactive<UnansweredQuestionPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  reason: ''
})

const replyForm = reactive({
  content: '',
  requestId: ''
})

const transferForm = reactive({
  requestId: '',
  targetAgentAdminId: undefined as number | undefined,
  reason: '',
  version: 0
})

const closeForm = reactive({
  requestId: '',
  resolutionCode: '',
  resolution: '',
  version: 0
})

const transferRules: FormRules = {
  targetAgentAdminId: [{ required: true, message: '请输入接收管理员 ID', trigger: 'blur' }],
  reason: [{ required: true, message: '请输入转派原因', trigger: 'blur' }]
}

const closeRules: FormRules = {
  resolutionCode: [{ required: true, message: '请输入结案编码', trigger: 'blur' }],
  resolution: [{ required: true, message: '请输入结案说明', trigger: 'blur' }]
}

const hasSelectedConversation = computed(() => !!currentConversation.value)
const currentConversationMessages = computed(
  () => currentConversation.value?.recentMessages || currentConversation.value?.messages || []
)

const formatTime = (value?: string | null) => (value ? formatToDateTime(value) : '-')
const getStatusTagType = (status?: string) => {
  if (status === 'WAITING') return 'warning'
  if (status === 'ACTIVE') return 'success'
  if (status === 'RESOLVED') return 'success'
  if (status === 'CLOSED') return 'info'
  if (status === 'TRANSFERRED') return 'primary'
  return ''
}

const getPriorityTagType = (priority?: string) => {
  if (priority === 'HIGH' || priority === 'URGENT') return 'danger'
  if (priority === 'NORMAL') return 'warning'
  return 'info'
}

const safeToolCalls = (message: AiCustomerMessageVO) => {
  return (message.toolCalls || []).map((item) => ({
    toolName: item.toolName || item.name || 'tool',
    status: item.status || item.resultStatus || '-',
    summary: item.summary || item.resultSummary || item.description || '-'
  }))
}

const loadConversations = async () => {
  if (!hasPermission('ai-customer-service:query')) {
    ElMessage.error('无人工客服查询权限')
    return
  }

  loading.value = true
  try {
    const res = await pageHumanServiceConversations({
      ...queryParams,
      conversationNo: queryParams.conversationNo || undefined,
      orderNo: queryParams.orderNo || undefined,
      status: queryParams.status || undefined,
      priority: queryParams.priority || undefined
    })
    conversations.value = res.data?.records || []
    total.value = res.data?.total || 0
    if (!currentConversation.value && conversations.value.length > 0) {
      await selectConversation(conversations.value[0])
    }
  } finally {
    loading.value = false
  }
}

const loadUnansweredQuestions = async () => {
  if (!hasPermission('ai-customer-service:analysis')) return

  unansweredLoading.value = true
  try {
    const res = await pageAiUnansweredQuestions({
      ...unansweredQuery,
      reason: unansweredQuery.reason || undefined
    })
    unansweredQuestions.value = res.data?.records || []
    unansweredTotal.value = res.data?.total || 0
  } finally {
    unansweredLoading.value = false
  }
}

const selectConversation = async (row: HumanServiceConversationVO) => {
  if (!row.conversationId) return
  currentConversationId.value = row.conversationId
  detailLoading.value = true
  try {
    const res = await getHumanServiceConversation(row.conversationId)
    currentConversation.value = res.data || row
  } finally {
    detailLoading.value = false
  }
}

const refreshCurrentConversation = async () => {
  if (!currentConversationId.value) return
  await selectConversation({ conversationId: currentConversationId.value })
}

const resetSearch = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.conversationNo = ''
  queryParams.sessionId = undefined
  queryParams.status = ''
  queryParams.priority = ''
  queryParams.agentAdminId = undefined
  queryParams.userId = undefined
  queryParams.orderId = undefined
  queryParams.orderNo = ''
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  loadConversations()
}

const searchConversations = () => {
  queryParams.pageNo = 1
  loadConversations()
}

const searchUnansweredQuestions = () => {
  unansweredQuery.pageNo = 1
  loadUnansweredQuestions()
}

const takeoverConversation = async () => {
  if (!currentConversation.value || submitLoading.value) return
  if (!hasPermission('ai-customer-service:handle')) {
    ElMessage.error('无接管权限')
    return
  }

  await ElMessageBox.confirm('确认接管当前人工客服会话？', '接管确认', {
    confirmButtonText: '确认接管',
    cancelButtonText: '取消',
    type: 'warning'
  })

  submitLoading.value = true
  try {
    await takeoverHumanServiceConversation(currentConversation.value.conversationId, {
      requestId: createRequestId(),
      version: currentConversation.value.version || 0
    })
    ElMessage.success('接管成功')
    await Promise.all([loadConversations(), refreshCurrentConversation()])
  } finally {
    submitLoading.value = false
  }
}

const sendReply = async () => {
  if (!currentConversation.value || submitLoading.value) return
  if (!replyForm.content.trim()) {
    ElMessage.warning('请输入回复内容')
    return
  }

  submitLoading.value = true
  const requestId = replyForm.requestId || createRequestId()
  replyForm.requestId = requestId
  try {
    await replyHumanServiceConversation(currentConversation.value.conversationId, {
      requestId,
      clientMessageId: requestId,
      content: replyForm.content.trim()
    })
    replyForm.content = ''
    replyForm.requestId = ''
    ElMessage.success('回复已发送')
    await Promise.all([loadConversations(), refreshCurrentConversation()])
  } finally {
    submitLoading.value = false
  }
}

const openTransfer = () => {
  if (!currentConversation.value) return
  transferForm.requestId = createRequestId()
  transferForm.targetAgentAdminId = undefined
  transferForm.reason = ''
  transferForm.version = currentConversation.value.version || 0
  transferVisible.value = true
}

const submitTransfer = async () => {
  if (!currentConversation.value || submitLoading.value) return
  await transferFormRef.value?.validate()
  await ElMessageBox.confirm('确认将当前会话转派给其他管理员？', '转派确认', {
    confirmButtonText: '确认转派',
    cancelButtonText: '取消',
    type: 'warning'
  })

  submitLoading.value = true
  try {
    await transferHumanServiceConversation(currentConversation.value.conversationId, {
      requestId: transferForm.requestId,
      targetAgentAdminId: transferForm.targetAgentAdminId as number,
      reason: transferForm.reason,
      version: transferForm.version
    })
    transferVisible.value = false
    ElMessage.success('转派成功')
    await Promise.all([loadConversations(), refreshCurrentConversation()])
  } finally {
    submitLoading.value = false
  }
}

const openClose = () => {
  if (!currentConversation.value) return
  closeForm.requestId = createRequestId()
  closeForm.resolutionCode = ''
  closeForm.resolution = ''
  closeForm.version = currentConversation.value.version || 0
  closeVisible.value = true
}

const submitClose = async () => {
  if (!currentConversation.value || submitLoading.value) return
  await closeFormRef.value?.validate()
  await ElMessageBox.confirm('关闭后会话将归档，确认继续？', '关闭确认', {
    confirmButtonText: '确认关闭',
    cancelButtonText: '取消',
    type: 'error'
  })

  submitLoading.value = true
  try {
    await closeHumanServiceConversation(currentConversation.value.conversationId, {
      requestId: closeForm.requestId,
      resolutionCode: closeForm.resolutionCode,
      resolution: closeForm.resolution,
      version: closeForm.version
    })
    closeVisible.value = false
    ElMessage.success('会话已关闭')
    await Promise.all([loadConversations(), refreshCurrentConversation()])
  } finally {
    submitLoading.value = false
  }
}

onMounted(() => {
  loadConversations()
  loadUnansweredQuestions()
})
</script>

<template>
  <div class="ai-customer-service-page">
    <ElTabs v-model="activeTab">
      <ElTabPane label="人工客服工作台" name="conversations">
        <ElCard shadow="never" class="mb-16px">
          <ElForm :model="queryParams" label-width="84px">
            <ElRow :gutter="12">
              <ElCol :xs="24" :sm="12" :md="6">
                <ElFormItem label="状态">
                  <ElSelect v-model="queryParams.status" clearable class="w-[100%]">
                    <ElOption label="等待" value="WAITING" />
                    <ElOption label="处理中" value="ACTIVE" />
                    <ElOption label="已转派" value="TRANSFERRED" />
                    <ElOption label="已解决" value="RESOLVED" />
                    <ElOption label="已关闭" value="CLOSED" />
                  </ElSelect>
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="6">
                <ElFormItem label="优先级">
                  <ElSelect v-model="queryParams.priority" clearable class="w-[100%]">
                    <ElOption label="低" value="LOW" />
                    <ElOption label="普通" value="NORMAL" />
                    <ElOption label="高" value="HIGH" />
                    <ElOption label="紧急" value="URGENT" />
                  </ElSelect>
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="6">
                <ElFormItem label="会话编号">
                  <ElInput v-model="queryParams.conversationNo" clearable />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="6">
                <ElFormItem label="会话ID">
                  <ElInputNumber
                    v-model="queryParams.sessionId"
                    :min="1"
                    :controls="false"
                    class="w-[100%]"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="6">
                <ElFormItem label="用户ID">
                  <ElInputNumber
                    v-model="queryParams.userId"
                    :min="1"
                    :controls="false"
                    class="w-[100%]"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="6">
                <ElFormItem label="订单ID">
                  <ElInputNumber
                    v-model="queryParams.orderId"
                    :min="1"
                    :controls="false"
                    class="w-[100%]"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="6">
                <ElFormItem label="订单编号">
                  <ElInput v-model="queryParams.orderNo" clearable />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="6">
                <ElFormItem label="处理人ID">
                  <ElInputNumber
                    v-model="queryParams.agentAdminId"
                    :min="1"
                    :controls="false"
                    class="w-[100%]"
                  />
                </ElFormItem>
              </ElCol>
              <ElCol :xs="24" :sm="12" :md="12">
                <ElFormItem label-width="0">
                  <ElButton type="primary" @click="searchConversations">查询</ElButton>
                  <ElButton @click="resetSearch">重置</ElButton>
                  <ElButton @click="loadConversations">刷新</ElButton>
                </ElFormItem>
              </ElCol>
            </ElRow>
          </ElForm>
        </ElCard>

        <div class="workbench">
          <ElCard shadow="never" class="conversation-list-card">
            <ElTable
              v-loading="loading"
              :data="conversations"
              border
              highlight-current-row
              row-key="conversationId"
              @row-click="selectConversation"
            >
              <ElTableColumn prop="conversationId" label="会话ID" width="90" />
              <ElTableColumn label="状态" width="100">
                <template #default="{ row }">
                  <ElTag :type="getStatusTagType(row.status)">{{
                    row.statusName || row.status || '-'
                  }}</ElTag>
                </template>
              </ElTableColumn>
              <ElTableColumn label="优先级" width="100">
                <template #default="{ row }">
                  <ElTag :type="getPriorityTagType(row.priority)" effect="plain">
                    {{ row.priorityName || row.priority || '-' }}
                  </ElTag>
                </template>
              </ElTableColumn>
              <ElTableColumn
                prop="conversationNo"
                label="会话编号"
                min-width="150"
                show-overflow-tooltip
              />
              <ElTableColumn prop="userId" label="用户ID" width="90" />
              <ElTableColumn prop="orderId" label="订单ID" width="90">
                <template #default="{ row }">{{ row.orderId || '-' }}</template>
              </ElTableColumn>
              <ElTableColumn
                prop="agentAdminName"
                label="处理人"
                min-width="120"
                show-overflow-tooltip
              >
                <template #default="{ row }">{{
                  row.agentAdminName || row.agentAdminId || '-'
                }}</template>
              </ElTableColumn>
              <ElTableColumn prop="waitSeconds" label="等待秒数" width="110">
                <template #default="{ row }">{{ row.waitSeconds ?? '-' }}</template>
              </ElTableColumn>
              <ElTableColumn label="问题说明" min-width="180" show-overflow-tooltip>
                <template #default="{ row }">
                  {{ row.description || row.reasonName || row.reason || '-' }}
                </template>
              </ElTableColumn>
              <ElTableColumn label="创建时间" width="170">
                <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
              </ElTableColumn>
            </ElTable>
            <div class="pagination-wrapper">
              <ElPagination
                v-model:current-page="queryParams.pageNo"
                v-model:page-size="queryParams.pageSize"
                :total="total"
                layout="total, sizes, prev, pager, next"
                @size-change="loadConversations"
                @current-change="loadConversations"
              />
            </div>
          </ElCard>

          <ElCard shadow="never" class="conversation-detail-card">
            <template #header>
              <div class="card-header">
                <span>会话详情</span>
                <div v-if="hasSelectedConversation">
                  <ElButton
                    v-if="hasPermission('ai-customer-service:handle')"
                    :loading="submitLoading"
                    @click="takeoverConversation"
                  >
                    接管
                  </ElButton>
                  <ElButton
                    v-if="hasPermission('ai-customer-service:transfer')"
                    :loading="submitLoading"
                    @click="openTransfer"
                  >
                    转派
                  </ElButton>
                  <ElButton
                    v-if="hasPermission('ai-customer-service:handle')"
                    type="danger"
                    :loading="submitLoading"
                    @click="openClose"
                  >
                    关闭
                  </ElButton>
                </div>
              </div>
            </template>

            <div v-loading="detailLoading">
              <ElEmpty v-if="!currentConversation" description="请选择会话" />
              <template v-else>
                <ElDescriptions :column="2" border>
                  <ElDescriptionsItem label="会话ID">{{
                    currentConversation.conversationId
                  }}</ElDescriptionsItem>
                  <ElDescriptionsItem label="状态">
                    <ElTag :type="getStatusTagType(currentConversation.status)">
                      {{ currentConversation.statusName || currentConversation.status || '-' }}
                    </ElTag>
                  </ElDescriptionsItem>
                  <ElDescriptionsItem label="用户">{{
                    currentConversation.userName || currentConversation.userId || '-'
                  }}</ElDescriptionsItem>
                  <ElDescriptionsItem label="订单">{{
                    currentConversation.orderNo || currentConversation.orderId || '-'
                  }}</ElDescriptionsItem>
                  <ElDescriptionsItem label="处理人">
                    {{
                      currentConversation.agentAdminName || currentConversation.agentAdminId || '-'
                    }}
                  </ElDescriptionsItem>
                  <ElDescriptionsItem label="版本">{{
                    currentConversation.version ?? '-'
                  }}</ElDescriptionsItem>
                  <ElDescriptionsItem label="AI 摘要" :span="2">
                    {{
                      currentConversation.summary ||
                      currentConversation.description ||
                      currentConversation.reasonName ||
                      '-'
                    }}
                  </ElDescriptionsItem>
                </ElDescriptions>

                <div class="message-list">
                  <ElEmpty v-if="currentConversationMessages.length === 0" description="暂无消息" />
                  <div
                    v-for="message in currentConversationMessages"
                    :key="message.messageId"
                    class="message-item"
                    :class="{
                      'message-user': message.role === 'USER' || message.senderType === 'USER'
                    }"
                  >
                    <div class="message-meta">
                      <ElTag size="small" effect="plain">{{
                        message.role || message.senderType || '-'
                      }}</ElTag>
                      <span>{{ formatTime(message.createTime) }}</span>
                    </div>
                    <div class="message-content">{{
                      message.content || message.contentPreview || '-'
                    }}</div>
                    <ElCollapse v-if="message.citations?.length || message.toolCalls?.length">
                      <ElCollapseItem v-if="message.citations?.length" title="引用资料">
                        <pre>{{ JSON.stringify(message.citations, null, 2) }}</pre>
                      </ElCollapseItem>
                      <ElCollapseItem v-if="message.toolCalls?.length" title="工具调用摘要">
                        <pre>{{ JSON.stringify(safeToolCalls(message), null, 2) }}</pre>
                      </ElCollapseItem>
                    </ElCollapse>
                  </div>
                </div>

                <ElForm v-if="hasPermission('ai-customer-service:handle')" class="reply-box">
                  <ElInput
                    v-model="replyForm.content"
                    type="textarea"
                    :rows="3"
                    maxlength="1000"
                    show-word-limit
                    placeholder="请输入人工客服回复"
                    @input="replyForm.requestId = ''"
                  />
                  <div class="reply-actions">
                    <ElButton type="primary" :loading="submitLoading" @click="sendReply"
                      >发送回复</ElButton
                    >
                  </div>
                </ElForm>
              </template>
            </div>
          </ElCard>
        </div>
      </ElTabPane>

      <ElTabPane
        label="未解决问题"
        name="unanswered"
        :disabled="!hasPermission('ai-customer-service:analysis')"
      >
        <ElCard shadow="never">
          <template #header>
            <div class="card-header">
              <span>AI 未解决问题</span>
              <ElButton @click="loadUnansweredQuestions">刷新</ElButton>
            </div>
          </template>
          <ElForm :model="unansweredQuery" inline>
            <ElFormItem label="原因">
              <ElSelect v-model="unansweredQuery.reason" clearable class="w-220px">
                <ElOption label="无检索结果" value="NO_RETRIEVAL" />
                <ElOption label="低置信度" value="LOW_CONFIDENCE" />
                <ElOption label="工具失败" value="TOOL_FAILED" />
                <ElOption label="转人工" value="HUMAN_HANDOFF" />
              </ElSelect>
            </ElFormItem>
            <ElFormItem>
              <ElButton type="primary" @click="searchUnansweredQuestions">查询</ElButton>
            </ElFormItem>
          </ElForm>
          <ElTable
            v-loading="unansweredLoading"
            :data="unansweredQuestions"
            border
            row-key="questionId"
          >
            <ElTableColumn prop="questionId" label="ID" width="90" />
            <ElTableColumn
              prop="normalizedQuestion"
              label="归一化问题"
              min-width="220"
              show-overflow-tooltip
            />
            <ElTableColumn
              prop="sampleQuestion"
              label="样例问题"
              min-width="220"
              show-overflow-tooltip
            />
            <ElTableColumn prop="occurrenceCount" label="次数" width="90" />
            <ElTableColumn prop="reason" label="原因" width="130" />
            <ElTableColumn
              prop="suggestedAction"
              label="建议动作"
              min-width="220"
              show-overflow-tooltip
            />
            <ElTableColumn label="最近发生" width="170">
              <template #default="{ row }">{{ formatTime(row.lastOccurredAt) }}</template>
            </ElTableColumn>
          </ElTable>
          <div class="pagination-wrapper">
            <ElPagination
              v-model:current-page="unansweredQuery.pageNo"
              v-model:page-size="unansweredQuery.pageSize"
              :total="unansweredTotal"
              layout="total, sizes, prev, pager, next"
              @size-change="loadUnansweredQuestions"
              @current-change="loadUnansweredQuestions"
            />
          </div>
        </ElCard>
      </ElTabPane>
    </ElTabs>

    <ElDialog v-model="transferVisible" title="转派会话" width="520px" destroy-on-close>
      <ElForm
        ref="transferFormRef"
        :model="transferForm"
        :rules="transferRules"
        label-width="110px"
      >
        <ElFormItem label="接收管理员" prop="targetAgentAdminId">
          <ElInputNumber
            v-model="transferForm.targetAgentAdminId"
            :min="1"
            :controls="false"
            class="w-[100%]"
          />
        </ElFormItem>
        <ElFormItem label="转派原因" prop="reason">
          <ElInput
            v-model="transferForm.reason"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="transferVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="submitLoading" @click="submitTransfer"
          >确认转派</ElButton
        >
      </template>
    </ElDialog>

    <ElDialog v-model="closeVisible" title="关闭会话" width="520px" destroy-on-close>
      <ElForm ref="closeFormRef" :model="closeForm" :rules="closeRules" label-width="100px">
        <ElFormItem label="结案编码" prop="resolutionCode">
          <ElSelect v-model="closeForm.resolutionCode" class="w-[100%]">
            <ElOption label="已解决" value="SOLVED" />
            <ElOption label="用户离开" value="USER_LEFT" />
            <ElOption label="重复问题" value="DUPLICATE" />
            <ElOption label="无效问题" value="INVALID" />
            <ElOption label="其他" value="OTHER" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="结案说明" prop="resolution">
          <ElInput
            v-model="closeForm.resolution"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="closeVisible = false">取消</ElButton>
        <ElButton type="danger" :loading="submitLoading" @click="submitClose">确认关闭</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.workbench {
  display: grid;
  grid-template-columns: minmax(520px, 1.1fr) minmax(420px, 0.9fr);
  gap: 16px;
}

.card-header,
.reply-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.conversation-detail-card {
  min-width: 0;
}

.message-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-height: 520px;
  margin-top: 16px;
  overflow: auto;
}

.message-item {
  padding: 12px;
  border: 1px solid var(--el-border-color-light);
  border-radius: 6px;
  background: var(--el-fill-color-lighter);
}

.message-user {
  background: var(--el-color-primary-light-9);
}

.message-meta {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 8px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.message-content {
  white-space: pre-wrap;
  word-break: break-word;
}

.reply-box {
  margin-top: 16px;
}

.reply-actions {
  justify-content: flex-end;
  margin-top: 12px;
}

pre {
  max-height: 220px;
  padding: 8px;
  overflow: auto;
  background: var(--el-fill-color-light);
  border-radius: 4px;
}

@media (max-width: 1200px) {
  .workbench {
    grid-template-columns: 1fr;
  }
}
</style>
