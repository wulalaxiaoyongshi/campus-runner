<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  createAdminWebSocketTicket,
  getRealtimeConversationDetail,
  moderateRealtimeConversation,
  pageRealtimeConversations,
  pageRealtimeMessages
} from '@/api/realtime'
import type {
  ChatMessageVO,
  RealtimeConversationDetailVO,
  RealtimeConversationPageQueryParams,
  RealtimeConversationPageVO
} from '@/api/realtime/types'
import {
  CONVERSATION_STATUS_OPTIONS,
  CONVERSATION_TYPE_OPTIONS,
  MESSAGE_AUDIT_STATUS,
  MESSAGE_STATUS,
  MODERATION_TYPE,
  REALTIME_PERMISSION,
  canCloseConversation,
  canHideMessage,
  canMuteConversation,
  canRestoreMessage,
  canUnmuteConversation,
  formatText,
  getAuditStatusTagType,
  getConversationStatusTagType,
  getConversationStatusText,
  getConversationTypeText,
  getMessageStatusTagType,
  getMessageTypeText,
  getModerationTypeText
} from '@/constants/realtime'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const MODERATION_NOT_ALLOWED_CODE = 63017
const PARAM_ERROR_CODES = [10001, 10002, 63004, 63005, 63006, 63017]
const MESSAGE_PAGE_SIZE = 20
const DEVICE_ID_KEY = 'admin_realtime_device_id'

const loading = ref(false)
const detailLoading = ref(false)
const messageLoading = ref(false)
const messageMoreLoading = ref(false)
const moderationLoading = ref(false)

const tableData = ref<RealtimeConversationPageVO[]>([])
const total = ref(0)
const createTimeRange = ref<[string, string] | []>([])
const lastMessageTimeRange = ref<[string, string] | []>([])

const detailVisible = ref(false)
const messageVisible = ref(false)
const moderationVisible = ref(false)

const currentConversationId = ref<number | null>(null)
const currentConversation = ref<RealtimeConversationDetailVO | null>(null)
const messageConversation = ref<RealtimeConversationPageVO | RealtimeConversationDetailVO | null>(
  null
)
const messages = ref<ChatMessageVO[]>([])
const hasMoreMessages = ref(false)
const earliestMessageId = ref<number | undefined>()

const moderationFormRef = ref<FormInstance>()
const moderationTarget = ref<RealtimeConversationPageVO | RealtimeConversationDetailVO | null>(null)
const moderationMessage = ref<ChatMessageVO | null>(null)

const wsStatus = ref<'DISCONNECTED' | 'CONNECTING' | 'CONNECTED'>('DISCONNECTED')
const wsReconnectCount = ref(0)
let ws: WebSocket | null = null
let wsReconnectTimer: number | undefined
let wsClosedByUser = false

const queryParams = reactive<RealtimeConversationPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  conversationNo: '',
  conversationType: undefined,
  conversationStatus: undefined,
  orderId: undefined,
  orderNo: '',
  userId: undefined,
  runnerId: undefined,
  keyword: '',
  beginTime: undefined,
  endTime: undefined,
  lastMessageBeginTime: undefined,
  lastMessageEndTime: undefined
})

const moderationForm = reactive({
  requestId: '',
  moderationType: '',
  messageId: undefined as number | undefined,
  reason: ''
})

const moderationRules: FormRules = {
  moderationType: [{ required: true, message: '请选择处置类型', trigger: 'change' }],
  reason: [
    { required: true, message: '请输入处置原因', trigger: 'blur' },
    { max: 500, message: '处置原因不能超过 500 个字符', trigger: 'blur' }
  ]
}

const hasAnyPermission = (permissions: string[]) => {
  return permissions.some((permission) => hasPermission(permission))
}

const hasQueryPermission = computed(() => hasAnyPermission(REALTIME_PERMISSION.QUERY))
const hasModeratePermission = computed(() => hasAnyPermission(REALTIME_PERMISSION.MODERATE))
const hasMessageAuditPermission = computed(() =>
  hasAnyPermission(REALTIME_PERMISSION.MESSAGE_AUDIT)
)

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const getWsStatusText = () => {
  if (wsStatus.value === 'CONNECTED') return '实时连接中'
  if (wsStatus.value === 'CONNECTING') return '正在连接'
  return '实时未连接'
}

const getWsStatusType = () => {
  if (wsStatus.value === 'CONNECTED') return 'success'
  if (wsStatus.value === 'CONNECTING') return 'warning'
  return 'info'
}

const syncTimeRangeToQuery = () => {
  if (createTimeRange.value.length === 2) {
    queryParams.beginTime = createTimeRange.value[0]
    queryParams.endTime = createTimeRange.value[1]
  } else {
    queryParams.beginTime = undefined
    queryParams.endTime = undefined
  }

  if (lastMessageTimeRange.value.length === 2) {
    queryParams.lastMessageBeginTime = lastMessageTimeRange.value[0]
    queryParams.lastMessageEndTime = lastMessageTimeRange.value[1]
  } else {
    queryParams.lastMessageBeginTime = undefined
    queryParams.lastMessageEndTime = undefined
  }
}

const normalizeQuery = () => {
  syncTimeRangeToQuery()

  return {
    ...queryParams,
    conversationNo: queryParams.conversationNo || undefined,
    orderNo: queryParams.orderNo || undefined,
    keyword: queryParams.keyword || undefined
  }
}

const loadConversations = async () => {
  if (!hasQueryPermission.value) {
    ElMessage.error('无实时会话查询权限')
    return
  }

  loading.value = true

  try {
    const res = await pageRealtimeConversations(normalizeQuery())
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const loadConversationDetail = async (conversationId = currentConversationId.value) => {
  if (!conversationId) return null

  detailLoading.value = true
  try {
    const res = await getRealtimeConversationDetail(conversationId)
    currentConversation.value = res.data || null
    currentConversationId.value = conversationId
    return currentConversation.value
  } finally {
    detailLoading.value = false
  }
}

const loadMessages = async (reset = true) => {
  const conversationId = messageConversation.value?.id
  if (!conversationId || messageLoading.value || messageMoreLoading.value) return

  if (reset) {
    messageLoading.value = true
  } else {
    messageMoreLoading.value = true
  }

  try {
    const res = await pageRealtimeMessages(conversationId, {
      pageSize: MESSAGE_PAGE_SIZE,
      direction: 'BEFORE',
      cursorMessageId: reset ? undefined : earliestMessageId.value
    })
    const records = res.data?.records || []
    const orderedRecords = records.slice().sort((a, b) => Number(a.id || 0) - Number(b.id || 0))

    if (reset) {
      messages.value = orderedRecords
    } else {
      const knownIds = new Set(messages.value.map((item) => item.id))
      messages.value = orderedRecords
        .filter((item) => !knownIds.has(item.id))
        .concat(messages.value)
    }

    earliestMessageId.value = messages.value[0]?.id
    hasMoreMessages.value = !!res.data?.hasMore
  } finally {
    messageLoading.value = false
    messageMoreLoading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadConversations()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.conversationNo = ''
  queryParams.conversationType = undefined
  queryParams.conversationStatus = undefined
  queryParams.orderId = undefined
  queryParams.orderNo = ''
  queryParams.userId = undefined
  queryParams.runnerId = undefined
  queryParams.keyword = ''
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  queryParams.lastMessageBeginTime = undefined
  queryParams.lastMessageEndTime = undefined
  createTimeRange.value = []
  lastMessageTimeRange.value = []
  loadConversations()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadConversations()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadConversations()
}

const openDetailDrawer = async (row: RealtimeConversationPageVO) => {
  detailVisible.value = true
  currentConversation.value = null
  currentConversationId.value = row.id
  await loadConversationDetail(row.id)
}

const openMessageDrawer = async (
  row: RealtimeConversationPageVO | RealtimeConversationDetailVO
) => {
  messageVisible.value = true
  messageConversation.value = row
  messages.value = []
  earliestMessageId.value = undefined
  hasMoreMessages.value = false
  await loadMessages(true)
}

const resetModerationForm = () => {
  moderationForm.requestId = ''
  moderationForm.moderationType = ''
  moderationForm.messageId = undefined
  moderationForm.reason = ''
  moderationTarget.value = null
  moderationMessage.value = null
  moderationFormRef.value?.clearValidate()
}

const handleModerationParamChange = () => {
  if (moderationVisible.value && !moderationLoading.value) {
    moderationForm.requestId = ''
  }
}

const openModerationDialog = (
  row: RealtimeConversationPageVO | RealtimeConversationDetailVO,
  moderationType: string,
  message?: ChatMessageVO
) => {
  if (!hasModeratePermission.value) {
    ElMessage.error('无实时会话处置权限')
    return
  }

  if (
    (moderationType === MODERATION_TYPE.HIDE_MESSAGE ||
      moderationType === MODERATION_TYPE.RESTORE_MESSAGE) &&
    !message?.id
  ) {
    ElMessage.warning('请选择要处置的消息')
    return
  }

  moderationTarget.value = row
  moderationMessage.value = message || null
  moderationForm.requestId = createRequestId()
  moderationForm.moderationType = moderationType
  moderationForm.messageId = message?.id
  moderationForm.reason = ''
  moderationVisible.value = true
}

const openMessageModerationDialog = (moderationType: string, message: ChatMessageVO) => {
  if (!messageConversation.value) return
  openModerationDialog(messageConversation.value, moderationType, message)
}

const getModerationConfirmText = () => {
  const label = getModerationTypeText(moderationForm.moderationType)
  if (moderationForm.moderationType === MODERATION_TYPE.CLOSE) {
    return '关闭后会话将不能继续发送消息，请确认已完成监管处置。'
  }
  if (moderationForm.moderationType === MODERATION_TYPE.HIDE_MESSAGE) {
    return '隐藏后普通用户将不再看到该消息，请确认消息确实需要处理。'
  }
  if (moderationForm.moderationType === MODERATION_TYPE.RESTORE_MESSAGE) {
    return '恢复后该消息会重新进入可见状态，请确认风险已解除。'
  }
  return `确认执行“${label}”操作吗？`
}

const refreshAfterModeration = async () => {
  await loadConversations()

  if (detailVisible.value && currentConversationId.value) {
    await loadConversationDetail(currentConversationId.value)
  }

  if (messageVisible.value && messageConversation.value?.id) {
    await loadMessages(true)
  }
}

const getErrorCode = (error: unknown) => {
  return Number((error as { code?: number })?.code || 0)
}

const submitModeration = async () => {
  if (!moderationTarget.value || moderationLoading.value) return

  await moderationFormRef.value?.validate()

  if (!moderationForm.requestId) {
    moderationForm.requestId = createRequestId()
  }

  await ElMessageBox.confirm(getModerationConfirmText(), '实时会话处置确认', {
    confirmButtonText: '确认处置',
    cancelButtonText: '取消',
    type:
      moderationForm.moderationType === MODERATION_TYPE.CLOSE ||
      moderationForm.moderationType === MODERATION_TYPE.HIDE_MESSAGE
        ? 'warning'
        : 'info'
  })

  moderationLoading.value = true

  try {
    const res = await moderateRealtimeConversation(moderationTarget.value.id, {
      requestId: moderationForm.requestId,
      moderationType: moderationForm.moderationType,
      messageId: moderationForm.messageId,
      reason: moderationForm.reason
    })
    ElMessage.success(res.data?.message || '处置成功')
    moderationForm.requestId = ''
    moderationVisible.value = false
    await refreshAfterModeration()
  } catch (error) {
    const code = getErrorCode(error)
    if (code === MODERATION_NOT_ALLOWED_CODE) {
      ElMessage.warning('当前会话状态已变化，请刷新页面后重试')
    }
    if (PARAM_ERROR_CODES.includes(code)) {
      moderationForm.requestId = ''
    }
  } finally {
    moderationLoading.value = false
  }
}

const getMessageDisplayText = (message: ChatMessageVO) => {
  if (message.messageStatus === MESSAGE_STATUS.RECALLED) return '已撤回'
  if (message.messageStatus === MESSAGE_STATUS.DELETED) return '已删除'
  if (message.messageType === 'IMAGE') return message.fileName || message.content || '[图片]'
  if (message.messageType === 'FILE') return message.fileName || message.content || '[文件]'
  if (message.messageType === 'LOCATION') {
    return (
      message.locationName || `${formatText(message.longitude)}, ${formatText(message.latitude)}`
    )
  }
  return message.content || message.fileName || message.extraJson || '-'
}

const getDeviceId = () => {
  const existing = window.localStorage.getItem(DEVICE_ID_KEY)
  if (existing) return existing

  const deviceId = `admin-web-${createRequestId()}`
  window.localStorage.setItem(DEVICE_ID_KEY, deviceId)
  return deviceId
}

const normalizeWsUrl = (ticket: { wsUrl?: string; wsPath?: string; ticket?: string }) => {
  if (ticket.wsUrl) {
    if (ticket.wsUrl.startsWith('ws://') || ticket.wsUrl.startsWith('wss://')) {
      return ticket.wsUrl
    }

    if (ticket.wsUrl.startsWith('http://') || ticket.wsUrl.startsWith('https://')) {
      return ticket.wsUrl.replace(/^http/, 'ws')
    }

    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
    return `${protocol}//${window.location.host}${ticket.wsUrl}`
  }

  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  const path = ticket.wsPath || `/ws/admin?ticket=${encodeURIComponent(ticket.ticket || '')}`
  return `${protocol}//${window.location.host}${path}`
}

const cleanupWebSocket = () => {
  if (wsReconnectTimer) {
    window.clearTimeout(wsReconnectTimer)
    wsReconnectTimer = undefined
  }

  if (ws) {
    ws.onopen = null
    ws.onmessage = null
    ws.onerror = null
    ws.onclose = null
    ws.close()
    ws = null
  }
}

const scheduleReconnect = () => {
  if (wsClosedByUser) return

  const delay = Math.min(30000, 3000 * Math.max(1, wsReconnectCount.value + 1))
  wsReconnectCount.value += 1
  wsReconnectTimer = window.setTimeout(() => {
    connectAdminWebSocket()
  }, delay)
}

const handleWsMessage = async (event: MessageEvent) => {
  let payload: Record<string, any> | null = null
  try {
    payload = typeof event.data === 'string' ? JSON.parse(event.data) : event.data
  } catch (error) {
    return
  }

  const type = payload?.eventType || payload?.type
  if (
    type === 'CHAT.MESSAGE.STATUS' ||
    type === 'CHAT.MESSAGE.CREATED' ||
    type === 'WS.CONNECTED'
  ) {
    await loadConversations()
    if (messageVisible.value && messageConversation.value?.id) {
      await loadMessages(true)
    }
    if (detailVisible.value && currentConversationId.value) {
      await loadConversationDetail(currentConversationId.value)
    }
  }
}

const connectAdminWebSocket = async () => {
  if (
    !hasQueryPermission.value ||
    wsStatus.value === 'CONNECTING' ||
    wsStatus.value === 'CONNECTED'
  ) {
    return
  }

  wsClosedByUser = false
  wsStatus.value = 'CONNECTING'

  try {
    const res = await createAdminWebSocketTicket({
      requestId: createRequestId(),
      clientType: 'ADMIN_WEB',
      deviceId: getDeviceId()
    })
    const url = normalizeWsUrl(res.data || {})
    cleanupWebSocket()
    ws = new WebSocket(url)

    ws.onopen = () => {
      wsStatus.value = 'CONNECTED'
      wsReconnectCount.value = 0
      ws?.send(
        JSON.stringify({
          eventType: 'PING',
          type: 'PING',
          timestamp: Date.now()
        })
      )
    }
    ws.onmessage = handleWsMessage
    ws.onerror = () => {
      wsStatus.value = 'DISCONNECTED'
    }
    ws.onclose = () => {
      wsStatus.value = 'DISCONNECTED'
      ws = null
      scheduleReconnect()
    }
  } catch (error) {
    wsStatus.value = 'DISCONNECTED'
    scheduleReconnect()
  }
}

const disconnectAdminWebSocket = () => {
  wsClosedByUser = true
  wsStatus.value = 'DISCONNECTED'
  cleanupWebSocket()
}

onMounted(() => {
  loadConversations()
  connectAdminWebSocket()
})

onBeforeUnmount(() => {
  disconnectAdminWebSocket()
})
</script>

<template>
  <div class="realtime-conversation-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="108px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="会话编号">
              <ElInput
                v-model="queryParams.conversationNo"
                clearable
                placeholder="请输入会话编号"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="会话类型">
              <ElSelect v-model="queryParams.conversationType" clearable class="w-[100%]">
                <ElOption
                  v-for="item in CONVERSATION_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="会话状态">
              <ElSelect v-model="queryParams.conversationStatus" clearable class="w-[100%]">
                <ElOption
                  v-for="item in CONVERSATION_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="订单ID">
              <ElInputNumber
                v-model="queryParams.orderId"
                :min="1"
                :controls="false"
                class="w-[100%]"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="订单编号">
              <ElInput
                v-model="queryParams.orderNo"
                clearable
                placeholder="请输入订单编号"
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
                class="w-[100%]"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="关键词">
              <ElInput
                v-model="queryParams.keyword"
                clearable
                placeholder="标题或消息关键词"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="24" :md="12" :lg="8">
            <ElFormItem label="创建时间">
              <ElDatePicker
                v-model="createTimeRange"
                type="datetimerange"
                value-format="YYYY-MM-DD HH:mm:ss"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
                range-separator="至"
                class="w-[100%]"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="24" :md="12" :lg="8">
            <ElFormItem label="最后消息时间">
              <ElDatePicker
                v-model="lastMessageTimeRange"
                type="datetimerange"
                value-format="YYYY-MM-DD HH:mm:ss"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
                range-separator="至"
                class="w-[100%]"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="24" :md="24" :lg="8">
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
          <div>
            <div class="card-title">实时会话监管</div>
            <div class="card-subtitle">后台 WebSocket 仅用于监管状态刷新，不参与聊天发送</div>
          </div>
          <div class="header-actions">
            <ElTag :type="getWsStatusType()" effect="plain">{{ getWsStatusText() }}</ElTag>
            <ElButton v-if="wsStatus !== 'CONNECTED'" @click="connectAdminWebSocket">
              重连实时通道
            </ElButton>
            <ElButton v-else @click="disconnectAdminWebSocket">断开实时通道</ElButton>
            <ElButton @click="loadConversations">刷新</ElButton>
          </div>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="id">
        <ElTableColumn prop="conversationNo" label="会话编号" width="180" fixed="left" />
        <ElTableColumn label="会话类型" width="130">
          <template #default="{ row }">
            {{ getConversationTypeText(row.conversationType, row.conversationTypeText) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="orderNo" label="订单编号" width="170">
          <template #default="{ row }">{{ formatText(row.orderNo) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="title" label="会话标题" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ formatText(row.title) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="userName" label="下单用户" width="140">
          <template #default="{ row }">{{ row.userName || row.userId || '-' }}</template>
        </ElTableColumn>
        <ElTableColumn prop="runnerName" label="跑腿员" width="140">
          <template #default="{ row }">{{ row.runnerName || row.runnerId || '-' }}</template>
        </ElTableColumn>
        <ElTableColumn label="会话状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getConversationStatusTagType(row.conversationStatus)">
              {{ getConversationStatusText(row.conversationStatus, row.conversationStatusText) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn label="最后消息类型" width="130">
          <template #default="{ row }">
            {{ getMessageTypeText(row.lastMessageType, row.lastMessageTypeText) }}
          </template>
        </ElTableColumn>
        <ElTableColumn
          prop="lastMessagePreview"
          label="最后消息预览"
          min-width="240"
          show-overflow-tooltip
        >
          <template #default="{ row }">{{ formatText(row.lastMessagePreview) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="lastMessageTime" label="最后消息时间" width="180">
          <template #default="{ row }">{{ formatTime(row.lastMessageTime) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="userUnreadCount" label="用户未读" width="100" />
        <ElTableColumn prop="runnerUnreadCount" label="跑腿员未读" width="110" />
        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <ElButton v-if="hasQueryPermission" link type="primary" @click="openDetailDrawer(row)">
              详情
            </ElButton>
            <ElButton v-if="hasQueryPermission" link type="primary" @click="openMessageDrawer(row)">
              消息
            </ElButton>
            <ElButton
              v-if="hasModeratePermission && canMuteConversation(row)"
              link
              type="warning"
              @click="openModerationDialog(row, MODERATION_TYPE.MUTE)"
            >
              禁言
            </ElButton>
            <ElButton
              v-if="hasModeratePermission && canUnmuteConversation(row)"
              link
              type="success"
              @click="openModerationDialog(row, MODERATION_TYPE.UNMUTE)"
            >
              解禁
            </ElButton>
            <ElButton
              v-if="hasModeratePermission && canCloseConversation(row)"
              link
              type="danger"
              @click="openModerationDialog(row, MODERATION_TYPE.CLOSE)"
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

    <ElDrawer
      v-model="detailVisible"
      title="实时会话详情"
      size="860px"
      destroy-on-close
      @closed="currentConversation = null"
    >
      <div v-loading="detailLoading" class="drawer-body">
        <ElEmpty v-if="!currentConversation && !detailLoading" description="暂无会话详情" />
        <template v-if="currentConversation">
          <ElDescriptions title="会话基本信息" :column="2" border>
            <ElDescriptionsItem label="会话编号">
              {{ formatText(currentConversation.conversationNo) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="会话状态">
              <ElTag :type="getConversationStatusTagType(currentConversation.conversationStatus)">
                {{
                  getConversationStatusText(
                    currentConversation.conversationStatus,
                    currentConversation.conversationStatusText
                  )
                }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="会话类型">
              {{
                getConversationTypeText(
                  currentConversation.conversationType,
                  currentConversation.conversationTypeText
                )
              }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="会话标题">
              {{ formatText(currentConversation.title) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="最后消息">
              {{ formatText(currentConversation.lastMessagePreview) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="最后消息时间">
              {{ formatTime(currentConversation.lastMessageTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="创建时间">
              {{ formatTime(currentConversation.createTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="更新时间">
              {{ formatTime(currentConversation.updateTime) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElDescriptions title="订单信息" :column="2" border class="section-block">
            <ElDescriptionsItem label="订单ID">
              {{ formatText(currentConversation.orderId) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="订单编号">
              {{ formatText(currentConversation.orderNo) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElDescriptions title="用户和跑腿员" :column="2" border class="section-block">
            <ElDescriptionsItem label="下单用户">
              {{ currentConversation.userName || currentConversation.userId || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="跑腿员">
              {{ currentConversation.runnerName || currentConversation.runnerId || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="用户未读">
              {{ currentConversation.userUnreadCount ?? 0 }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="跑腿员未读">
              {{ currentConversation.runnerUnreadCount ?? 0 }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="禁言原因" :span="2">
              {{ formatText(currentConversation.muteReason) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="禁言人">
              {{ currentConversation.mutedByName || currentConversation.mutedBy || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="禁言时间">
              {{ formatTime(currentConversation.mutedTime) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElCard shadow="never" class="section-block">
            <template #header>
              <div class="card-header">
                <span>参与人</span>
              </div>
            </template>
            <ElTable :data="currentConversation.participants || []" border>
              <ElTableColumn prop="participantTypeText" label="类型" width="110" />
              <ElTableColumn label="参与人" min-width="180">
                <template #default="{ row }">
                  {{ row.participantNameSnapshot || row.participantId || '-' }}
                </template>
              </ElTableColumn>
              <ElTableColumn prop="participantStatusText" label="状态" width="120" />
              <ElTableColumn prop="unreadCount" label="未读数" width="100" />
              <ElTableColumn label="最后已读" width="180">
                <template #default="{ row }">{{ formatTime(row.lastReadTime) }}</template>
              </ElTableColumn>
            </ElTable>
          </ElCard>

          <ElCard shadow="never" class="section-block">
            <template #header>
              <div class="card-header">
                <span>最近消息</span>
                <ElButton type="primary" @click="openMessageDrawer(currentConversation)">
                  查看全部消息
                </ElButton>
              </div>
            </template>
            <ElEmpty
              v-if="!currentConversation.recentMessages?.length"
              description="暂无最近消息"
            />
            <div v-else class="recent-message-list">
              <div
                v-for="item in currentConversation.recentMessages"
                :key="item.id"
                class="recent-message-item"
              >
                <div class="recent-message-head">
                  <span>{{ item.senderNameSnapshot || item.senderTypeText || '-' }}</span>
                  <span>{{ formatTime(item.createTime) }}</span>
                </div>
                <div class="recent-message-content">{{ getMessageDisplayText(item) }}</div>
              </div>
            </div>
          </ElCard>

          <ElCard shadow="never" class="section-block">
            <template #header>
              <div class="card-header">
                <span>处置记录</span>
              </div>
            </template>
            <ElEmpty
              v-if="!currentConversation.moderationRecords?.length"
              description="暂无处置记录"
            />
            <ElTimeline v-else>
              <ElTimelineItem
                v-for="item in currentConversation.moderationRecords"
                :key="item.id"
                :timestamp="formatTime(item.createTime)"
                placement="top"
              >
                <div class="timeline-title">
                  {{ getModerationTypeText(item.moderationType, item.moderationTypeText) }}
                  <span class="muted">/ {{ item.adminNameSnapshot || item.adminId || '-' }}</span>
                </div>
                <div class="timeline-content">{{ formatText(item.reason) }}</div>
                <div class="timeline-meta">
                  {{ formatText(item.beforeStatus) }} → {{ formatText(item.afterStatus) }}
                  <span v-if="item.messageNo"> / 消息 {{ item.messageNo }}</span>
                </div>
              </ElTimelineItem>
            </ElTimeline>
          </ElCard>
        </template>
      </div>
      <template #footer>
        <ElButton @click="detailVisible = false">关闭</ElButton>
        <ElButton @click="loadConversationDetail()">刷新详情</ElButton>
        <ElButton
          v-if="
            currentConversation && hasModeratePermission && canMuteConversation(currentConversation)
          "
          type="warning"
          @click="openModerationDialog(currentConversation, MODERATION_TYPE.MUTE)"
        >
          禁言
        </ElButton>
        <ElButton
          v-if="
            currentConversation &&
            hasModeratePermission &&
            canUnmuteConversation(currentConversation)
          "
          type="success"
          @click="openModerationDialog(currentConversation, MODERATION_TYPE.UNMUTE)"
        >
          解禁
        </ElButton>
        <ElButton
          v-if="
            currentConversation &&
            hasModeratePermission &&
            canCloseConversation(currentConversation)
          "
          type="danger"
          @click="openModerationDialog(currentConversation, MODERATION_TYPE.CLOSE)"
        >
          关闭会话
        </ElButton>
      </template>
    </ElDrawer>

    <ElDrawer
      v-model="messageVisible"
      title="会话消息"
      size="760px"
      destroy-on-close
      @closed="messages = []"
    >
      <div class="message-drawer">
        <div class="message-toolbar">
          <div>
            <div class="message-title">{{ messageConversation?.conversationNo || '-' }}</div>
            <div class="muted">{{ messageConversation?.title || '聊天记录' }}</div>
          </div>
          <ElButton :loading="messageLoading" @click="loadMessages(true)">刷新消息</ElButton>
        </div>

        <div class="load-earlier">
          <ElButton
            v-if="hasMoreMessages"
            :loading="messageMoreLoading"
            @click="loadMessages(false)"
          >
            加载更早消息
          </ElButton>
          <span v-else class="muted">已到最早消息</span>
        </div>

        <div v-loading="messageLoading" class="chat-list">
          <ElEmpty v-if="!messages.length && !messageLoading" description="暂无消息" />
          <div
            v-for="item in messages"
            :key="item.id"
            class="chat-message"
            :class="{
              'is-hidden': item.auditStatus === MESSAGE_AUDIT_STATUS.HIDDEN,
              'is-recalled': item.messageStatus === MESSAGE_STATUS.RECALLED
            }"
          >
            <div class="chat-avatar">
              {{ (item.senderNameSnapshot || item.senderTypeText || '?').slice(0, 1) }}
            </div>
            <div class="chat-main">
              <div class="chat-meta">
                <span>{{ item.senderNameSnapshot || item.senderTypeText || '-' }}</span>
                <span>{{ formatTime(item.createTime) }}</span>
              </div>
              <div class="chat-badges">
                <ElTag size="small" effect="plain">
                  {{ getMessageTypeText(item.messageType, item.messageTypeText) }}
                </ElTag>
                <ElTag
                  size="small"
                  :type="getMessageStatusTagType(item.messageStatus)"
                  effect="plain"
                >
                  {{ item.messageStatusText || item.messageStatus || '-' }}
                </ElTag>
                <ElTag size="small" :type="getAuditStatusTagType(item.auditStatus)" effect="plain">
                  {{ item.auditStatusText || item.auditStatus || '-' }}
                </ElTag>
              </div>
              <div class="chat-bubble">
                <template v-if="item.messageType === 'IMAGE' && item.fileUrl">
                  <ElImage
                    :src="item.fileUrl"
                    :preview-src-list="[item.fileUrl]"
                    fit="cover"
                    class="message-image"
                  />
                </template>
                <template v-else-if="item.messageType === 'FILE' && item.fileUrl">
                  <a :href="item.fileUrl" target="_blank" rel="noreferrer">
                    {{ item.fileName || item.fileUrl }}
                  </a>
                </template>
                <template v-else>
                  {{ getMessageDisplayText(item) }}
                </template>
              </div>
              <div v-if="item.recallReason" class="message-extra">
                撤回原因：{{ item.recallReason }}
              </div>
              <div v-if="hasMessageAuditPermission" class="message-actions">
                <ElButton
                  v-if="canHideMessage(item)"
                  link
                  type="warning"
                  @click="openMessageModerationDialog(MODERATION_TYPE.HIDE_MESSAGE, item)"
                >
                  隐藏消息
                </ElButton>
                <ElButton
                  v-if="canRestoreMessage(item)"
                  link
                  type="success"
                  @click="openMessageModerationDialog(MODERATION_TYPE.RESTORE_MESSAGE, item)"
                >
                  恢复消息
                </ElButton>
              </div>
            </div>
          </div>
        </div>
      </div>
    </ElDrawer>

    <ElDialog
      v-model="moderationVisible"
      title="实时会话处置"
      width="560px"
      destroy-on-close
      @closed="resetModerationForm"
    >
      <ElForm
        ref="moderationFormRef"
        :model="moderationForm"
        :rules="moderationRules"
        label-width="100px"
      >
        <ElFormItem label="会话编号">
          {{ moderationTarget?.conversationNo || '-' }}
        </ElFormItem>
        <ElFormItem v-if="moderationMessage" label="消息编号">
          {{ moderationMessage.messageNo || moderationMessage.id }}
        </ElFormItem>
        <ElFormItem label="处置类型" prop="moderationType">
          <ElInput :model-value="getModerationTypeText(moderationForm.moderationType)" disabled />
        </ElFormItem>
        <ElFormItem label="处置原因" prop="reason">
          <ElInput
            v-model="moderationForm.reason"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="请输入处置原因"
            @input="handleModerationParamChange"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="moderationLoading" @click="moderationVisible = false">取消</ElButton>
        <ElButton
          type="primary"
          :loading="moderationLoading"
          :disabled="moderationLoading"
          @click="submitModeration"
        >
          确认处置
        </ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.realtime-conversation-page {
  padding: 16px;
}

.query-card {
  margin-bottom: 16px;
}

.card-header,
.header-actions,
.message-toolbar,
.chat-meta,
.chat-badges,
.message-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.card-header,
.message-toolbar,
.chat-meta {
  justify-content: space-between;
}

.card-title,
.message-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.card-subtitle,
.muted,
.timeline-meta,
.message-extra {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.drawer-body {
  min-height: 240px;
}

.section-block {
  margin-top: 16px;
}

.recent-message-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.recent-message-item {
  padding: 10px 12px;
  background: var(--el-fill-color-lighter);
  border-radius: 8px;
}

.recent-message-head {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.recent-message-content,
.timeline-content {
  margin-top: 6px;
  color: var(--el-text-color-primary);
  white-space: pre-wrap;
}

.timeline-title {
  font-weight: 600;
}

.message-drawer {
  display: flex;
  flex-direction: column;
  min-height: calc(100vh - 120px);
}

.load-earlier {
  padding: 12px 0;
  text-align: center;
}

.chat-list {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 14px;
  padding: 8px 0 24px;
}

.chat-message {
  display: flex;
  gap: 10px;
}

.chat-avatar {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  color: #fff;
  background: var(--el-color-primary);
  border-radius: 50%;
}

.chat-main {
  min-width: 0;
  max-width: 620px;
}

.chat-meta {
  margin-bottom: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.chat-badges {
  margin-bottom: 6px;
}

.chat-bubble {
  display: inline-block;
  max-width: 100%;
  padding: 10px 12px;
  line-height: 1.6;
  color: var(--el-text-color-primary);
  word-break: break-word;
  white-space: pre-wrap;
  background: var(--el-fill-color-lighter);
  border-radius: 8px;
}

.is-hidden .chat-bubble {
  color: var(--el-color-danger);
  background: var(--el-color-danger-light-9);
}

.is-recalled .chat-bubble {
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color);
}

.message-image {
  width: 160px;
  height: 120px;
  border-radius: 6px;
}
</style>
