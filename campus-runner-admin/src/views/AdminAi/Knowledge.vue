<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  createKnowledgeDocument,
  deleteKnowledgeDocument,
  getKnowledgeDocumentDetail,
  offlineKnowledgeDocument,
  pageKnowledgeChunks,
  pageKnowledgeDocuments,
  publishKnowledgeDocument,
  reindexKnowledgeDocument,
  testKnowledgeRetrieval,
  updateKnowledgeDocument
} from '@/api/adminAiKnowledge'
import type {
  KnowledgeChunkPageQueryParams,
  KnowledgeChunkVO,
  KnowledgeDocumentDetailVO,
  KnowledgeDocumentPageQueryParams,
  KnowledgeDocumentVO,
  KnowledgeRetrievalTestVO
} from '@/api/adminAiKnowledge/types'
import {
  KNOWLEDGE_CONTENT_TYPE_OPTIONS,
  KNOWLEDGE_DOCUMENT_STATUS_OPTIONS,
  KNOWLEDGE_SCENE_OPTIONS,
  KNOWLEDGE_SOURCE_TYPE_OPTIONS,
  KNOWLEDGE_VECTOR_STATUS_OPTIONS,
  formatJsonText,
  getDocumentStatusTagType,
  getIndexJobStatusTagType,
  getOptionLabel,
  getVectorStatusTagType,
  isEmptyOrValidJson
} from '@/constants/adminAiKnowledge'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

type EditMode = 'create' | 'update'

const loading = ref(false)
const detailLoading = ref(false)
const submitLoading = ref(false)
const chunksLoading = ref(false)
const retrievalLoading = ref(false)

const tableData = ref<KnowledgeDocumentVO[]>([])
const total = ref(0)
const timeRange = ref<[string, string] | []>([])

const detailVisible = ref(false)
const editVisible = ref(false)
const chunksVisible = ref(false)
const retrievalVisible = ref(false)
const editMode = ref<EditMode>('create')
const currentDocument = ref<KnowledgeDocumentDetailVO | null>(null)
const currentDocumentId = ref<number | null>(null)
const editFormRef = ref<FormInstance>()
const retrievalFormRef = ref<FormInstance>()
const pollTimers = new Map<number, number>()

const queryParams = reactive<KnowledgeDocumentPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  documentNo: '',
  title: '',
  category: '',
  sourceType: undefined,
  contentType: undefined,
  documentStatus: undefined,
  beginTime: undefined,
  endTime: undefined
})

const editForm = reactive({
  title: '',
  category: '',
  sourceType: 'MANUAL',
  sourceFileId: undefined as number | undefined,
  sourceOcrJobId: undefined as number | undefined,
  contentType: 'PLAIN_TEXT',
  contentText: '',
  scopeJson: '',
  tagsJson: '',
  remark: '',
  version: undefined as number | undefined
})

const chunkQuery = reactive<KnowledgeChunkPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  versionId: undefined,
  chunkNo: undefined,
  vectorStatus: undefined,
  keyword: ''
})
const chunkRows = ref<KnowledgeChunkVO[]>([])
const chunkTotal = ref(0)
const chunkDocument = ref<KnowledgeDocumentVO | KnowledgeDocumentDetailVO | null>(null)

const retrievalForm = reactive({
  scene: 'CUSTOMER_SERVICE',
  queryText: '',
  topK: 5,
  minScore: 0.35,
  filtersJson: ''
})
const retrievalResult = ref<KnowledgeRetrievalTestVO | null>(null)

const validateJson = (_rule: unknown, value: string, callback: (error?: Error) => void) => {
  if (!isEmptyOrValidJson(value)) {
    callback(new Error('请输入合法 JSON'))
    return
  }
  callback()
}

const editRules: FormRules = {
  title: [{ required: true, message: '标题不能为空', trigger: 'blur' }],
  category: [{ required: true, message: '分类不能为空', trigger: 'blur' }],
  sourceType: [{ required: true, message: '来源类型不能为空', trigger: 'change' }],
  contentType: [{ required: true, message: '内容类型不能为空', trigger: 'change' }],
  contentText: [
    {
      validator: (_rule, value, callback) => {
        if (editForm.sourceType === 'MANUAL' && !String(value || '').trim()) {
          callback(new Error('手动录入时正文不能为空'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  sourceFileId: [
    {
      validator: (_rule, value, callback) => {
        if (editForm.sourceType === 'FILE' && !value) {
          callback(new Error('文件导入时 sourceFileId 必填'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  sourceOcrJobId: [
    {
      validator: (_rule, value, callback) => {
        if (editForm.sourceType === 'OCR' && !value) {
          callback(new Error('OCR导入时 sourceOcrJobId 必填'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  scopeJson: [{ validator: validateJson, trigger: 'blur' }],
  tagsJson: [{ validator: validateJson, trigger: 'blur' }]
}

const retrievalRules: FormRules = {
  queryText: [{ required: true, message: '查询内容不能为空', trigger: 'blur' }],
  topK: [
    {
      required: true,
      type: 'number',
      min: 1,
      max: 20,
      message: 'topK 必须在 1 到 20',
      trigger: 'blur'
    }
  ],
  minScore: [
    {
      validator: (_rule, value, callback) => {
        const score = Number(value)
        if (Number.isNaN(score) || score < 0 || score > 1) {
          callback(new Error('minScore 必须在 0 到 1'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  filtersJson: [{ validator: validateJson, trigger: 'blur' }]
}

const buildRequestId = (prefix: string) => `${prefix}-${createRequestId()}`

const syncTimeRange = () => {
  if (timeRange.value.length === 2) {
    queryParams.beginTime = timeRange.value[0]
    queryParams.endTime = timeRange.value[1]
  } else {
    queryParams.beginTime = undefined
    queryParams.endTime = undefined
  }
}

const loadDocuments = async () => {
  if (!hasPermission('ai-knowledge:document:query')) {
    ElMessage.error('无知识文档查询权限')
    return
  }

  syncTimeRange()
  loading.value = true
  try {
    const res = await pageKnowledgeDocuments(queryParams)
    tableData.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const loadDetail = async (documentId: number) => {
  detailLoading.value = true
  try {
    const res = await getKnowledgeDocumentDetail(documentId)
    currentDocument.value = res.data
    currentDocumentId.value = documentId
    return res.data
  } finally {
    detailLoading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadDocuments()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.documentNo = ''
  queryParams.title = ''
  queryParams.category = ''
  queryParams.sourceType = undefined
  queryParams.contentType = undefined
  queryParams.documentStatus = undefined
  queryParams.sourceFileId = undefined
  queryParams.sourceOcrJobId = undefined
  timeRange.value = []
  loadDocuments()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadDocuments()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadDocuments()
}

const openDetail = async (row: KnowledgeDocumentVO) => {
  detailVisible.value = true
  await loadDetail(row.id)
}

const resetEditForm = () => {
  Object.assign(editForm, {
    title: '',
    category: '',
    sourceType: 'MANUAL',
    sourceFileId: undefined,
    sourceOcrJobId: undefined,
    contentType: 'PLAIN_TEXT',
    contentText: '',
    scopeJson: '',
    tagsJson: '',
    remark: '',
    version: undefined
  })
  currentDocument.value = null
  currentDocumentId.value = null
}

const openCreate = () => {
  resetEditForm()
  editMode.value = 'create'
  editVisible.value = true
}

const openEdit = async (row: KnowledgeDocumentVO) => {
  editMode.value = 'update'
  editVisible.value = true
  const detail = await loadDetail(row.id)
  Object.assign(editForm, {
    title: detail.title || '',
    category: detail.category || '',
    sourceType: detail.sourceType || 'MANUAL',
    sourceFileId: detail.sourceFileId,
    sourceOcrJobId: detail.sourceOcrJobId,
    contentType: detail.contentType || 'PLAIN_TEXT',
    contentText: detail.latestVersion?.contentText || '',
    scopeJson: formatJsonText(detail.scopeJson),
    tagsJson: formatJsonText(detail.tagsJson),
    remark: detail.remark || '',
    version: detail.version
  })
}

const buildEditPayload = () => ({
  requestId: buildRequestId(editMode.value === 'create' ? 'kd-create' : 'kd-update'),
  title: editForm.title,
  category: editForm.category,
  sourceType: editForm.sourceType,
  sourceFileId: editForm.sourceType === 'FILE' ? editForm.sourceFileId : undefined,
  sourceOcrJobId: editForm.sourceType === 'OCR' ? editForm.sourceOcrJobId : undefined,
  contentType: editForm.contentType,
  contentText: editForm.contentText || undefined,
  scopeJson: editForm.scopeJson || undefined,
  tagsJson: editForm.tagsJson || undefined,
  remark: editForm.remark || undefined
})

const submitEdit = async () => {
  await editFormRef.value?.validate()

  submitLoading.value = true
  try {
    if (editMode.value === 'create') {
      await createKnowledgeDocument(buildEditPayload())
      ElMessage.success('知识文档草稿创建成功')
    } else if (currentDocumentId.value && editForm.version !== undefined) {
      await updateKnowledgeDocument(currentDocumentId.value, {
        ...buildEditPayload(),
        version: editForm.version
      })
      ElMessage.success('知识文档已保存，并生成新版本')
    }
    editVisible.value = false
    await loadDocuments()
  } finally {
    submitLoading.value = false
  }
}

const promptText = async (title: string, message: string) => {
  const { value } = await ElMessageBox.prompt(message, title, {
    confirmButtonText: '确认',
    cancelButtonText: '取消',
    inputType: 'textarea',
    inputPlaceholder: '请输入原因或备注'
  })
  return value || ''
}

const refreshCurrentDetailIfNeeded = async (documentId: number) => {
  if (detailVisible.value && currentDocumentId.value === documentId) {
    await loadDetail(documentId)
  }
}

const startIndexPolling = (documentId: number) => {
  if (pollTimers.has(documentId)) {
    window.clearInterval(pollTimers.get(documentId))
  }

  let count = 0
  const timer = window.setInterval(async () => {
    count += 1
    try {
      const detail = await getKnowledgeDocumentDetail(documentId)
      if (currentDocumentId.value === documentId) {
        currentDocument.value = detail.data
      }
      await loadDocuments()

      const statusDone =
        detail.data.documentStatus === 2 ||
        detail.data.lastIndexJob?.jobStatus === 2 ||
        detail.data.lastIndexJob?.jobStatusName?.includes('成功')

      if (statusDone || count >= 10) {
        window.clearInterval(timer)
        pollTimers.delete(documentId)
      }
    } catch {
      if (count >= 10) {
        window.clearInterval(timer)
        pollTimers.delete(documentId)
      }
    }
  }, 3000)

  pollTimers.set(documentId, timer)
}

const publishDocument = async (row: KnowledgeDocumentVO) => {
  const publishRemark = await promptText('发布知识文档', '发布会提交异步索引任务，可填写发布备注')
  submitLoading.value = true
  try {
    await publishKnowledgeDocument(row.id, {
      requestId: buildRequestId('kd-publish'),
      versionId: row.latestVersionId,
      forceReindex: 1,
      publishRemark,
      version: row.version
    })
    ElMessage.success('索引任务已提交，请稍后刷新查看结果')
    await loadDocuments()
    await refreshCurrentDetailIfNeeded(row.id)
    startIndexPolling(row.id)
  } finally {
    submitLoading.value = false
  }
}

const reindexDocument = async (row: KnowledgeDocumentVO) => {
  const reindexReason = await promptText(
    '重新索引知识文档',
    '重新索引会提交异步任务，可填写重建原因'
  )
  submitLoading.value = true
  try {
    await reindexKnowledgeDocument(row.id, {
      requestId: buildRequestId('kd-reindex'),
      versionId: row.latestVersionId,
      cleanOldChunks: 1,
      reindexReason,
      version: row.version
    })
    ElMessage.success('索引任务已提交，请稍后刷新查看结果')
    await loadDocuments()
    await refreshCurrentDetailIfNeeded(row.id)
    startIndexPolling(row.id)
  } finally {
    submitLoading.value = false
  }
}

const offlineDocument = async (row: KnowledgeDocumentVO) => {
  const offlineReason = await promptText('下线知识文档', '确认下线该知识文档吗？请填写下线原因')
  submitLoading.value = true
  try {
    await offlineKnowledgeDocument(row.id, {
      requestId: buildRequestId('kd-offline'),
      offlineReason,
      version: row.version
    })
    ElMessage.success('知识文档已下线')
    await loadDocuments()
    await refreshCurrentDetailIfNeeded(row.id)
  } finally {
    submitLoading.value = false
  }
}

const removeDocument = async (row: KnowledgeDocumentVO) => {
  const deleteReason = await promptText('删除知识文档', '仅允许删除未发布文档，请填写删除原因')
  await ElMessageBox.confirm('确认删除该知识文档吗？该操作不可恢复。', '删除确认', {
    confirmButtonText: '确认删除',
    cancelButtonText: '取消',
    type: 'warning'
  })

  submitLoading.value = true
  try {
    await deleteKnowledgeDocument(row.id, {
      requestId: buildRequestId('kd-delete'),
      deleteReason,
      version: row.version
    })
    ElMessage.success('知识文档已删除')
    await loadDocuments()
  } finally {
    submitLoading.value = false
  }
}

const openChunks = async (row: KnowledgeDocumentVO | KnowledgeDocumentDetailVO) => {
  chunkDocument.value = row
  chunksVisible.value = true
  chunkQuery.pageNo = 1
  chunkQuery.pageSize = 10
  chunkQuery.versionId = row.latestVersionId
  chunkQuery.chunkNo = undefined
  chunkQuery.vectorStatus = undefined
  chunkQuery.keyword = ''
  await loadChunks()
}

const loadChunks = async () => {
  if (!chunkDocument.value) return
  chunksLoading.value = true
  try {
    const res = await pageKnowledgeChunks(chunkDocument.value.id, chunkQuery)
    chunkRows.value = res.data.records || []
    chunkTotal.value = res.data.total || 0
  } finally {
    chunksLoading.value = false
  }
}

const handleChunkSearch = () => {
  chunkQuery.pageNo = 1
  loadChunks()
}

const handleChunkSizeChange = (pageSize: number) => {
  chunkQuery.pageSize = pageSize
  chunkQuery.pageNo = 1
  loadChunks()
}

const handleChunkCurrentChange = (pageNo: number) => {
  chunkQuery.pageNo = pageNo
  loadChunks()
}

const openRetrieval = () => {
  retrievalResult.value = null
  retrievalVisible.value = true
}

const submitRetrieval = async () => {
  await retrievalFormRef.value?.validate()
  retrievalLoading.value = true
  try {
    const res = await testKnowledgeRetrieval({
      requestId: buildRequestId('kd-retrieval'),
      scene: retrievalForm.scene,
      queryText: retrievalForm.queryText,
      topK: retrievalForm.topK,
      minScore: retrievalForm.minScore,
      filtersJson: retrievalForm.filtersJson || undefined
    })
    retrievalResult.value = res.data
  } finally {
    retrievalLoading.value = false
  }
}

onMounted(() => {
  loadDocuments()
})

onBeforeUnmount(() => {
  for (const timer of pollTimers.values()) {
    window.clearInterval(timer)
  }
  pollTimers.clear()
})
</script>

<template>
  <div class="admin-ai-knowledge-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="96px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="文档编号">
              <ElInput v-model="queryParams.documentNo" clearable @keyup.enter="handleSearch" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="标题">
              <ElInput v-model="queryParams.title" clearable @keyup.enter="handleSearch" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="分类">
              <ElInput v-model="queryParams.category" clearable @keyup.enter="handleSearch" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="来源类型">
              <ElSelect v-model="queryParams.sourceType" clearable class="w-full">
                <ElOption
                  v-for="item in KNOWLEDGE_SOURCE_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="内容类型">
              <ElSelect v-model="queryParams.contentType" clearable class="w-full">
                <ElOption
                  v-for="item in KNOWLEDGE_CONTENT_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="文档状态">
              <ElSelect v-model="queryParams.documentStatus" clearable class="w-full">
                <ElOption
                  v-for="item in KNOWLEDGE_DOCUMENT_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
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
              <ElButton
                v-if="hasPermission('ai-knowledge:document:create')"
                type="success"
                @click="openCreate"
              >
                新增知识文档
              </ElButton>
              <ElButton
                v-if="hasPermission('ai-knowledge:retrieval:test')"
                type="warning"
                @click="openRetrieval"
              >
                召回测试
              </ElButton>
            </ElFormItem>
          </ElCol>
        </ElRow>
      </ElForm>
    </ElCard>

    <ElCard shadow="never">
      <ElTable v-loading="loading" :data="tableData" border>
        <ElTableColumn prop="documentNo" label="文档编号" width="180" show-overflow-tooltip />
        <ElTableColumn prop="title" label="标题" min-width="220" show-overflow-tooltip />
        <ElTableColumn prop="category" label="分类" width="140" show-overflow-tooltip />
        <ElTableColumn prop="sourceTypeName" label="来源类型" width="120">
          <template #default="{ row }">
            {{
              row.sourceTypeName || getOptionLabel(KNOWLEDGE_SOURCE_TYPE_OPTIONS, row.sourceType)
            }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="contentTypeName" label="内容类型" width="130">
          <template #default="{ row }">
            {{
              row.contentTypeName || getOptionLabel(KNOWLEDGE_CONTENT_TYPE_OPTIONS, row.contentType)
            }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="documentStatusName" label="文档状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getDocumentStatusTagType(row.documentStatus)">
              {{
                row.documentStatusName ||
                getOptionLabel(KNOWLEDGE_DOCUMENT_STATUS_OPTIONS, row.documentStatus)
              }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="latestVersionNo" label="最新版本" width="100" />
        <ElTableColumn prop="chunkCount" label="切片数" width="90" />
        <ElTableColumn prop="tokenCount" label="Token数" width="100" />
        <ElTableColumn prop="lastIndexJobStatusName" label="最近索引任务" width="130">
          <template #default="{ row }">
            <ElTag :type="getIndexJobStatusTagType(row.lastIndexJobStatusName)">
              {{ row.lastIndexJobStatusName || '-' }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="publishedTime" label="发布时间" width="180">
          <template #default="{ row }">{{ formatToDateTime(row.publishedTime) || '-' }}</template>
        </ElTableColumn>
        <ElTableColumn prop="offlineTime" label="下线时间" width="180">
          <template #default="{ row }">{{ formatToDateTime(row.offlineTime) || '-' }}</template>
        </ElTableColumn>
        <ElTableColumn prop="updateTime" label="更新时间" width="180">
          <template #default="{ row }">{{ formatToDateTime(row.updateTime) || '-' }}</template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="360" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('ai-knowledge:document:query')"
              link
              type="primary"
              @click="openDetail(row)"
            >
              详情
            </ElButton>
            <ElButton
              v-if="hasPermission('ai-knowledge:document:update')"
              link
              type="primary"
              @click="openEdit(row)"
            >
              编辑
            </ElButton>
            <ElButton
              v-if="hasPermission('ai-knowledge:document:publish')"
              link
              type="success"
              @click="publishDocument(row)"
            >
              发布
            </ElButton>
            <ElButton
              v-if="hasPermission('ai-knowledge:document:reindex')"
              link
              type="warning"
              @click="reindexDocument(row)"
            >
              重新索引
            </ElButton>
            <ElButton
              v-if="hasPermission('ai-knowledge:chunk:query')"
              link
              type="primary"
              @click="openChunks(row)"
            >
              查询切片
            </ElButton>
            <ElButton
              v-if="hasPermission('ai-knowledge:document:offline')"
              link
              type="warning"
              @click="offlineDocument(row)"
            >
              下线
            </ElButton>
            <ElButton
              v-if="hasPermission('ai-knowledge:document:delete')"
              link
              type="danger"
              @click="removeDocument(row)"
            >
              删除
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

    <ElDialog
      v-model="editVisible"
      :title="editMode === 'create' ? '新增知识文档' : '编辑知识文档并生成新版本'"
      width="980px"
      destroy-on-close
    >
      <ElForm ref="editFormRef" :model="editForm" :rules="editRules" label-width="120px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :md="12">
            <ElFormItem label="标题" prop="title">
              <ElInput v-model="editForm.title" maxlength="200" show-word-limit />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="分类" prop="category">
              <ElInput v-model="editForm.category" maxlength="64" show-word-limit />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="来源类型" prop="sourceType">
              <ElSelect v-model="editForm.sourceType" class="w-full">
                <ElOption
                  v-for="item in KNOWLEDGE_SOURCE_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="内容类型" prop="contentType">
              <ElSelect v-model="editForm.contentType" class="w-full">
                <ElOption
                  v-for="item in KNOWLEDGE_CONTENT_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol v-if="editForm.sourceType === 'FILE'" :xs="24" :md="12">
            <ElFormItem label="sourceFileId" prop="sourceFileId">
              <ElInputNumber v-model="editForm.sourceFileId" :min="1" class="w-full" />
            </ElFormItem>
          </ElCol>
          <ElCol v-if="editForm.sourceType === 'OCR'" :xs="24" :md="12">
            <ElFormItem label="sourceOcrJobId" prop="sourceOcrJobId">
              <ElInputNumber v-model="editForm.sourceOcrJobId" :min="1" class="w-full" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24">
            <ElFormItem label="正文" prop="contentText">
              <ElInput
                v-model="editForm.contentText"
                type="textarea"
                :rows="10"
                placeholder="MANUAL 手动录入时必填；FILE/OCR 可由后端从文件或OCR结果解析"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="scopeJson" prop="scopeJson">
              <ElInput v-model="editForm.scopeJson" type="textarea" :rows="5" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="tagsJson" prop="tagsJson">
              <ElInput v-model="editForm.tagsJson" type="textarea" :rows="5" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24">
            <ElFormItem label="备注">
              <ElInput
                v-model="editForm.remark"
                type="textarea"
                :rows="3"
                maxlength="512"
                show-word-limit
              />
            </ElFormItem>
          </ElCol>
        </ElRow>
      </ElForm>

      <template #footer>
        <ElButton :disabled="submitLoading" @click="editVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="submitLoading" @click="submitEdit">保存</ElButton>
      </template>
    </ElDialog>

    <ElDrawer v-model="detailVisible" title="知识文档详情" size="60%">
      <ElSkeleton :loading="detailLoading && !currentDocument" animated :rows="8">
        <template v-if="currentDocument">
          <ElDescriptions :column="2" border class="mb-16px">
            <ElDescriptionsItem label="文档编号">{{
              currentDocument.documentNo || '-'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="标题">{{ currentDocument.title || '-' }}</ElDescriptionsItem>
            <ElDescriptionsItem label="分类">{{
              currentDocument.category || '-'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="状态">{{
              currentDocument.documentStatusName || '-'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="来源类型">{{
              currentDocument.sourceTypeName || '-'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="内容类型">{{
              currentDocument.contentTypeName || '-'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="activeVersionId">
              {{ currentDocument.activeVersionId || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="latestVersionId">
              {{ currentDocument.latestVersionId || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="切片/Token">
              {{ currentDocument.chunkCount || 0 }} / {{ currentDocument.tokenCount || 0 }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="发布时间">
              {{ formatToDateTime(currentDocument.publishedTime) || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="下线时间">
              {{ formatToDateTime(currentDocument.offlineTime) || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="备注">{{
              currentDocument.remark || '-'
            }}</ElDescriptionsItem>
          </ElDescriptions>

          <ElCard shadow="never" class="mb-16px">
            <template #header>最新版本信息</template>
            <ElDescriptions :column="2" border>
              <ElDescriptionsItem label="versionNo">
                {{ currentDocument.latestVersion?.versionNo || '-' }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="状态">
                {{ currentDocument.latestVersion?.versionStatusName || '-' }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="contentHash">
                {{ currentDocument.latestVersion?.contentHash || '-' }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="切片/Token">
                {{ currentDocument.latestVersion?.chunkCount || 0 }} /
                {{ currentDocument.latestVersion?.tokenCount || 0 }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="索引时间">
                {{ formatToDateTime(currentDocument.latestVersion?.indexedTime) || '-' }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="发布时间">
                {{ formatToDateTime(currentDocument.latestVersion?.publishedTime) || '-' }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="失败原因" :span="2">
                {{ currentDocument.latestVersion?.failReason || '-' }}
              </ElDescriptionsItem>
            </ElDescriptions>
          </ElCard>

          <ElCard shadow="never" class="mb-16px">
            <template #header>最近索引任务</template>
            <ElDescriptions :column="2" border>
              <ElDescriptionsItem label="任务编号">
                {{ currentDocument.lastIndexJob?.jobNo || '-' }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="任务类型">
                {{ currentDocument.lastIndexJob?.jobTypeName || '-' }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="任务状态">
                {{ currentDocument.lastIndexJob?.jobStatusName || '-' }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="切片进度">
                {{ currentDocument.lastIndexJob?.successChunks || 0 }} /
                {{ currentDocument.lastIndexJob?.totalChunks || 0 }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="失败切片">
                {{ currentDocument.lastIndexJob?.failedChunks || 0 }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="开始时间">
                {{ formatToDateTime(currentDocument.lastIndexJob?.startTime) || '-' }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="完成时间">
                {{ formatToDateTime(currentDocument.lastIndexJob?.finishTime) || '-' }}
              </ElDescriptionsItem>
              <ElDescriptionsItem label="错误信息" :span="2">
                {{ currentDocument.lastIndexJob?.errorMessage || '-' }}
              </ElDescriptionsItem>
            </ElDescriptions>
          </ElCard>

          <ElCard shadow="never">
            <template #header>正文内容</template>
            <pre class="content-block">{{ currentDocument.latestVersion?.contentText || '-' }}</pre>
          </ElCard>
        </template>
      </ElSkeleton>
    </ElDrawer>

    <ElDrawer v-model="chunksVisible" title="知识切片" size="70%">
      <ElForm :model="chunkQuery" label-width="90px" class="mb-16px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :md="6">
            <ElFormItem label="versionId">
              <ElInputNumber v-model="chunkQuery.versionId" :min="1" class="w-full" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="6">
            <ElFormItem label="chunkNo">
              <ElInputNumber v-model="chunkQuery.chunkNo" :min="1" class="w-full" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="6">
            <ElFormItem label="向量状态">
              <ElSelect v-model="chunkQuery.vectorStatus" clearable class="w-full">
                <ElOption
                  v-for="item in KNOWLEDGE_VECTOR_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="6">
            <ElFormItem label="关键词">
              <ElInput v-model="chunkQuery.keyword" clearable @keyup.enter="handleChunkSearch" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24">
            <ElFormItem>
              <ElButton type="primary" :loading="chunksLoading" @click="handleChunkSearch"
                >查询</ElButton
              >
            </ElFormItem>
          </ElCol>
        </ElRow>
      </ElForm>

      <ElTable v-loading="chunksLoading" :data="chunkRows" border>
        <ElTableColumn prop="chunkNo" label="序号" width="80" />
        <ElTableColumn prop="vectorStatusName" label="向量状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getVectorStatusTagType(row.vectorStatus)">
              {{
                row.vectorStatusName ||
                getOptionLabel(KNOWLEDGE_VECTOR_STATUS_OPTIONS, row.vectorStatus)
              }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="tokenCount" label="Token" width="90" />
        <ElTableColumn
          prop="embeddingModel"
          label="Embedding模型"
          min-width="140"
          show-overflow-tooltip
        />
        <ElTableColumn
          prop="vectorCollection"
          label="Collection"
          min-width="140"
          show-overflow-tooltip
        />
        <ElTableColumn prop="vectorPointId" label="PointId" min-width="180" show-overflow-tooltip />
        <ElTableColumn prop="indexedTime" label="索引时间" width="180">
          <template #default="{ row }">{{ formatToDateTime(row.indexedTime) || '-' }}</template>
        </ElTableColumn>
        <ElTableColumn prop="errorMessage" label="错误信息" min-width="160" show-overflow-tooltip />
        <ElTableColumn prop="chunkContent" label="切片内容" min-width="280" show-overflow-tooltip />
      </ElTable>

      <div class="pagination-wrapper">
        <ElPagination
          v-model:current-page="chunkQuery.pageNo"
          v-model:page-size="chunkQuery.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="chunkTotal"
          @size-change="handleChunkSizeChange"
          @current-change="handleChunkCurrentChange"
        />
      </div>
    </ElDrawer>

    <ElDialog v-model="retrievalVisible" title="知识库召回测试" width="980px">
      <ElForm
        ref="retrievalFormRef"
        :model="retrievalForm"
        :rules="retrievalRules"
        label-width="100px"
      >
        <ElRow :gutter="16">
          <ElCol :xs="24" :md="8">
            <ElFormItem label="scene">
              <ElSelect v-model="retrievalForm.scene" class="w-full">
                <ElOption
                  v-for="item in KNOWLEDGE_SCENE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="8">
            <ElFormItem label="topK" prop="topK">
              <ElInputNumber v-model="retrievalForm.topK" :min="1" :max="20" class="w-full" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="8">
            <ElFormItem label="minScore" prop="minScore">
              <ElInputNumber
                v-model="retrievalForm.minScore"
                :min="0"
                :max="1"
                :precision="2"
                :step="0.05"
                class="w-full"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24">
            <ElFormItem label="查询内容" prop="queryText">
              <ElInput
                v-model="retrievalForm.queryText"
                type="textarea"
                :rows="4"
                maxlength="1000"
                show-word-limit
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24">
            <ElFormItem label="filtersJson" prop="filtersJson">
              <ElInput v-model="retrievalForm.filtersJson" type="textarea" :rows="3" />
            </ElFormItem>
          </ElCol>
        </ElRow>
      </ElForm>

      <ElDivider v-if="retrievalResult" />
      <template v-if="retrievalResult">
        <ElDescriptions :column="3" border class="mb-16px">
          <ElDescriptionsItem label="retrievalNo">{{
            retrievalResult.retrievalNo || '-'
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="命中数">{{
            retrievalResult.hitCount ?? '-'
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="耗时"
            >{{ retrievalResult.durationMs ?? '-' }} ms</ElDescriptionsItem
          >
          <ElDescriptionsItem label="traceId" :span="3">{{
            retrievalResult.traceId || '-'
          }}</ElDescriptionsItem>
        </ElDescriptions>

        <ElTable :data="retrievalResult.hits || []" border>
          <ElTableColumn prop="score" label="score" width="100" />
          <ElTableColumn
            prop="documentTitle"
            label="文档标题"
            min-width="180"
            show-overflow-tooltip
          />
          <ElTableColumn prop="documentNo" label="文档编号" width="180" show-overflow-tooltip />
          <ElTableColumn prop="chunkNo" label="chunkNo" width="100" />
          <ElTableColumn
            prop="chunkContent"
            label="切片内容"
            min-width="280"
            show-overflow-tooltip
          />
          <ElTableColumn
            prop="vectorPointId"
            label="PointId"
            min-width="180"
            show-overflow-tooltip
          />
        </ElTable>
      </template>

      <template #footer>
        <ElButton :disabled="retrievalLoading" @click="retrievalVisible = false">关闭</ElButton>
        <ElButton type="primary" :loading="retrievalLoading" @click="submitRetrieval"
          >开始测试</ElButton
        >
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.admin-ai-knowledge-page {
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

.content-block {
  max-height: 420px;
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
