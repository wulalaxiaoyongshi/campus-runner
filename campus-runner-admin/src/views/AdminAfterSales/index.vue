<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  addAfterSalesNote,
  assignAfterSalesCase,
  closeAfterSalesCase,
  getAfterSalesCaseDetail,
  pageAfterSalesCases
} from '@/api/adminAfterSales'
import type {
  AfterSalesAssignRequest,
  AfterSalesCaseDetailVO,
  AfterSalesCasePageQueryParams,
  AfterSalesCasePageVO,
  AfterSalesCloseRequest,
  AfterSalesNoteRequest,
  AfterSalesNoteVO,
  AfterSalesTimelineVO
} from '@/api/adminAfterSales/types'
import {
  AFTER_SALES_CASE_STATUS_OPTIONS,
  AFTER_SALES_CASE_TYPE_OPTIONS,
  AFTER_SALES_CLOSE_STATUS_OPTIONS,
  AFTER_SALES_NOTE_TYPE_OPTIONS,
  AFTER_SALES_NOTE_VISIBILITY_OPTIONS,
  AFTER_SALES_PRIORITY_OPTIONS,
  AFTER_SALES_SOURCE_TYPE_OPTIONS,
  canAddAfterSalesNote,
  canAssignAfterSalesCase,
  canCloseAfterSalesCase,
  getAfterSalesCaseStatusTagType,
  getAfterSalesCaseStatusText,
  getAfterSalesCaseTypeText,
  getAfterSalesNoteVisibilityText,
  getAfterSalesPriorityTagType,
  getAfterSalesPriorityText,
  getAfterSalesSourceTypeText
} from '@/constants/adminAfterSales'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const CASE_CHANGED_CODE = 62003
const PARAM_ERROR_CODES = [10001, 10002, 62008, 62009]

const loading = ref(false)
const detailLoading = ref(false)
const assignLoading = ref(false)
const noteLoading = ref(false)
const closeLoading = ref(false)

const tableData = ref<AfterSalesCasePageVO[]>([])
const total = ref(0)
const createTimeRange = ref<[string, string] | []>([])

const detailVisible = ref(false)
const assignVisible = ref(false)
const noteVisible = ref(false)
const closeVisible = ref(false)

const currentCaseId = ref<number | null>(null)
const currentCase = ref<AfterSalesCaseDetailVO | null>(null)
const actionTarget = ref<AfterSalesCasePageVO | AfterSalesCaseDetailVO | null>(null)

const assignFormRef = ref<FormInstance>()
const noteFormRef = ref<FormInstance>()
const closeFormRef = ref<FormInstance>()

const queryParams = reactive<AfterSalesCasePageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  caseNo: '',
  caseType: undefined,
  sourceType: undefined,
  sourceNo: '',
  orderNo: '',
  applicantId: undefined,
  respondentId: undefined,
  caseStatus: undefined,
  priority: undefined,
  assigneeAdminId: undefined,
  onlyMine: undefined,
  beginTime: undefined,
  endTime: undefined
})

const assignForm = reactive<AfterSalesAssignRequest>({
  requestId: '',
  assigneeAdminId: undefined as unknown as number,
  remark: ''
})

const noteForm = reactive<AfterSalesNoteRequest>({
  requestId: '',
  noteType: 1,
  visibility: 0,
  content: ''
})

const closeForm = reactive<AfterSalesCloseRequest>({
  requestId: '',
  closeStatus: 4,
  closeReason: '',
  visibleToUser: true
})

const assignRules: FormRules = {
  assigneeAdminId: [{ required: true, message: '请输入负责人管理员ID', trigger: 'blur' }],
  remark: [{ max: 500, message: '分派备注不能超过 500 个字符', trigger: 'blur' }]
}

const noteRules: FormRules = {
  noteType: [{ required: true, message: '请选择备注类型', trigger: 'change' }],
  visibility: [{ required: true, message: '请选择可见性', trigger: 'change' }],
  content: [
    { required: true, message: '请输入备注内容', trigger: 'blur' },
    { max: 1000, message: '备注内容不能超过 1000 个字符', trigger: 'blur' }
  ]
}

const closeRules: FormRules = {
  closeStatus: [{ required: true, message: '请选择关闭后状态', trigger: 'change' }],
  closeReason: [
    { required: true, message: '请输入关闭原因', trigger: 'blur' },
    { max: 500, message: '关闭原因不能超过 500 个字符', trigger: 'blur' }
  ]
}

const sourceDetailText = computed(() => {
  if (!currentCase.value?.sourceDetail) return ''

  try {
    return JSON.stringify(currentCase.value.sourceDetail, null, 2)
  } catch (error) {
    return String(currentCase.value.sourceDetail)
  }
})

const sortedTimelines = computed(() => {
  const timelines = currentCase.value?.timelines || []
  return timelines.slice().sort((a, b) => {
    return String(a.createTime || '').localeCompare(String(b.createTime || ''))
  })
})

const sortedNotes = computed(() => {
  const notes = currentCase.value?.notes || []
  return notes.slice().sort((a, b) => {
    return String(a.createTime || '').localeCompare(String(b.createTime || ''))
  })
})

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const formatText = (value?: string | number | null) => {
  if (value === undefined || value === null || value === '') return '-'
  return String(value)
}

const getErrorCode = (error: unknown) => {
  return Number((error as { code?: number })?.code || 0)
}

const handleBusinessError = (error: unknown) => {
  const code = getErrorCode(error)
  if (code === CASE_CHANGED_CODE) {
    ElMessage.warning('售后案件已发生变化，请刷新页面后重试')
  }
  return code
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

const loadAfterSalesCases = async () => {
  if (!hasPermission('after-sales:query')) {
    ElMessage.error('无售后查询权限')
    return
  }

  syncTimeRangeToQuery()
  loading.value = true

  try {
    const res = await pageAfterSalesCases({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      caseNo: queryParams.caseNo,
      caseType: queryParams.caseType,
      sourceType: queryParams.sourceType,
      sourceNo: queryParams.sourceNo,
      orderNo: queryParams.orderNo,
      applicantId: queryParams.applicantId,
      respondentId: queryParams.respondentId,
      caseStatus: queryParams.caseStatus,
      priority: queryParams.priority,
      assigneeAdminId: queryParams.assigneeAdminId,
      onlyMine: queryParams.onlyMine,
      beginTime: queryParams.beginTime,
      endTime: queryParams.endTime
    })

    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const loadAfterSalesDetail = async (caseId = currentCaseId.value) => {
  if (!caseId) return null

  if (!hasPermission('after-sales:query')) {
    ElMessage.error('无售后详情权限')
    return null
  }

  detailLoading.value = true

  try {
    const res = await getAfterSalesCaseDetail(caseId)
    currentCase.value = res.data || null
    currentCaseId.value = caseId
    return currentCase.value
  } finally {
    detailLoading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadAfterSalesCases()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.caseNo = ''
  queryParams.caseType = undefined
  queryParams.sourceType = undefined
  queryParams.sourceNo = ''
  queryParams.orderNo = ''
  queryParams.applicantId = undefined
  queryParams.respondentId = undefined
  queryParams.caseStatus = undefined
  queryParams.priority = undefined
  queryParams.assigneeAdminId = undefined
  queryParams.onlyMine = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  createTimeRange.value = []
  loadAfterSalesCases()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadAfterSalesCases()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadAfterSalesCases()
}

const handleViewDetail = async (row: AfterSalesCasePageVO) => {
  detailVisible.value = true
  currentCase.value = null
  currentCaseId.value = row.id
  await loadAfterSalesDetail(row.id)
}

const openAssignDialog = (row: AfterSalesCasePageVO | AfterSalesCaseDetailVO) => {
  if (!hasPermission('after-sales:assign')) {
    ElMessage.error('无售后分派权限')
    return
  }

  if (!canAssignAfterSalesCase(row)) {
    ElMessage.warning('当前案件状态不允许分派，请刷新后重试')
    return
  }

  actionTarget.value = row
  assignForm.requestId = createRequestId()
  assignForm.assigneeAdminId = row.assigneeAdminId || (undefined as unknown as number)
  assignForm.remark = ''
  assignVisible.value = true
}

const openNoteDialog = (row: AfterSalesCasePageVO | AfterSalesCaseDetailVO) => {
  if (!hasPermission('after-sales:handle')) {
    ElMessage.error('无售后处理权限')
    return
  }

  if (!canAddAfterSalesNote(row)) {
    ElMessage.warning('终态案件不能继续添加备注')
    return
  }

  actionTarget.value = row
  noteForm.requestId = createRequestId()
  noteForm.noteType = 1
  noteForm.visibility = 0
  noteForm.content = ''
  noteVisible.value = true
}

const openCloseDialog = (row: AfterSalesCasePageVO | AfterSalesCaseDetailVO) => {
  if (!hasPermission('after-sales:handle')) {
    ElMessage.error('无售后处理权限')
    return
  }

  if (!canCloseAfterSalesCase(row)) {
    ElMessage.warning('当前案件状态不允许关闭，请刷新后重试')
    return
  }

  actionTarget.value = row
  closeForm.requestId = createRequestId()
  closeForm.closeStatus = 4
  closeForm.closeReason = ''
  closeForm.visibleToUser = true
  closeVisible.value = true
}

const resetAssignForm = () => {
  assignForm.requestId = ''
  assignForm.assigneeAdminId = undefined as unknown as number
  assignForm.remark = ''
  actionTarget.value = null
  assignFormRef.value?.clearValidate()
}

const resetNoteForm = () => {
  noteForm.requestId = ''
  noteForm.noteType = 1
  noteForm.visibility = 0
  noteForm.content = ''
  actionTarget.value = null
  noteFormRef.value?.clearValidate()
}

const resetCloseForm = () => {
  closeForm.requestId = ''
  closeForm.closeStatus = 4
  closeForm.closeReason = ''
  closeForm.visibleToUser = true
  actionTarget.value = null
  closeFormRef.value?.clearValidate()
}

const handleAssignParamChange = () => {
  if (assignVisible.value && !assignLoading.value) {
    assignForm.requestId = ''
  }
}

const handleNoteParamChange = () => {
  if (noteVisible.value && !noteLoading.value) {
    noteForm.requestId = ''
  }
}

const handleCloseParamChange = () => {
  if (closeVisible.value && !closeLoading.value) {
    closeForm.requestId = ''
  }
}

const refreshAfterWrite = async (refreshDetail = false) => {
  await loadAfterSalesCases()

  if (refreshDetail && detailVisible.value && currentCaseId.value) {
    await loadAfterSalesDetail(currentCaseId.value)
  }
}

const submitAssign = async () => {
  if (!actionTarget.value || assignLoading.value) return

  await assignFormRef.value?.validate()

  if (!assignForm.requestId) {
    assignForm.requestId = createRequestId()
  }

  assignLoading.value = true

  try {
    await assignAfterSalesCase(actionTarget.value.id, {
      requestId: assignForm.requestId,
      assigneeAdminId: assignForm.assigneeAdminId,
      remark: assignForm.remark || undefined
    })

    ElMessage.success('售后案件分派成功')
    assignForm.requestId = ''
    assignVisible.value = false
    await refreshAfterWrite(detailVisible.value)
  } catch (error) {
    const code = handleBusinessError(error)
    if (PARAM_ERROR_CODES.includes(code)) {
      assignForm.requestId = ''
    }
  } finally {
    assignLoading.value = false
  }
}

const submitNote = async () => {
  if (!actionTarget.value || noteLoading.value) return

  await noteFormRef.value?.validate()

  if (!noteForm.requestId) {
    noteForm.requestId = createRequestId()
  }

  noteLoading.value = true

  try {
    await addAfterSalesNote(actionTarget.value.id, {
      requestId: noteForm.requestId,
      noteType: noteForm.noteType,
      visibility: noteForm.visibility,
      content: noteForm.content
    })

    ElMessage.success('售后备注添加成功')
    noteForm.requestId = ''
    noteVisible.value = false
    await refreshAfterWrite(true)
  } catch (error) {
    const code = handleBusinessError(error)
    if (PARAM_ERROR_CODES.includes(code)) {
      noteForm.requestId = ''
    }
  } finally {
    noteLoading.value = false
  }
}

const submitClose = async () => {
  if (!actionTarget.value || closeLoading.value) return

  await closeFormRef.value?.validate()

  if (!closeForm.requestId) {
    closeForm.requestId = createRequestId()
  }

  await ElMessageBox.confirm(
    '关闭后案件将进入终态或等待用户确认状态，请确认处理结果和用户可见性。',
    '关闭售后案件',
    {
      confirmButtonText: '确认关闭',
      cancelButtonText: '取消',
      type: closeForm.closeStatus === 6 ? 'warning' : 'error'
    }
  )

  closeLoading.value = true

  try {
    await closeAfterSalesCase(actionTarget.value.id, {
      requestId: closeForm.requestId,
      closeStatus: closeForm.closeStatus,
      closeReason: closeForm.closeReason,
      visibleToUser: closeForm.visibleToUser
    })

    ElMessage.success('售后案件关闭成功')
    closeForm.requestId = ''
    closeVisible.value = false
    await refreshAfterWrite(detailVisible.value)
  } catch (error) {
    const code = handleBusinessError(error)
    if (PARAM_ERROR_CODES.includes(code)) {
      closeForm.requestId = ''
    }
  } finally {
    closeLoading.value = false
  }
}

const getTimelineVisibilityTag = (timeline: AfterSalesTimelineVO) => {
  const visible = timeline.visibleToUser === 1 || timeline.userVisible === true
  return {
    type: visible ? 'success' : 'info',
    text: visible ? '用户可见' : '后台内部'
  } as const
}

const getNoteVisibilityTag = (note: AfterSalesNoteVO) => {
  return {
    type: note.visibility === 1 ? 'success' : 'info',
    text: getAfterSalesNoteVisibilityText(note.visibility, note.visibilityText)
  } as const
}

onMounted(() => {
  loadAfterSalesCases()
})
</script>

<template>
  <div class="admin-after-sales-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="96px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="案件编号">
              <ElInput
                v-model="queryParams.caseNo"
                clearable
                placeholder="请输入案件编号"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="案件类型">
              <ElSelect
                v-model="queryParams.caseType"
                clearable
                placeholder="请选择案件类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in AFTER_SALES_CASE_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="来源类型">
              <ElSelect
                v-model="queryParams.sourceType"
                clearable
                placeholder="请选择来源类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in AFTER_SALES_SOURCE_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="来源编号">
              <ElInput
                v-model="queryParams.sourceNo"
                clearable
                placeholder="请输入来源编号"
                @keyup.enter="handleSearch"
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
            <ElFormItem label="申请人ID">
              <ElInputNumber
                v-model="queryParams.applicantId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入申请人ID"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="被处理ID">
              <ElInputNumber
                v-model="queryParams.respondentId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入被处理对象ID"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="案件状态">
              <ElSelect
                v-model="queryParams.caseStatus"
                clearable
                placeholder="请选择案件状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in AFTER_SALES_CASE_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="优先级">
              <ElSelect
                v-model="queryParams.priority"
                clearable
                placeholder="请选择优先级"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in AFTER_SALES_PRIORITY_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="负责人ID">
              <ElInputNumber
                v-model="queryParams.assigneeAdminId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入负责人ID"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="只看我的">
              <ElSelect
                v-model="queryParams.onlyMine"
                clearable
                placeholder="请选择"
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
          <span>统一售后管理</span>
          <ElButton @click="loadAfterSalesCases">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="id">
        <ElTableColumn prop="caseNo" label="案件编号" width="170" fixed="left" />
        <ElTableColumn label="案件类型" width="120">
          <template #default="{ row }">
            {{ getAfterSalesCaseTypeText(row) }}
          </template>
        </ElTableColumn>
        <ElTableColumn label="来源类型" width="140">
          <template #default="{ row }">
            {{ getAfterSalesSourceTypeText(row) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="sourceNo" label="来源编号" width="170">
          <template #default="{ row }">
            {{ formatText(row.sourceNo) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="orderNo" label="订单编号" width="170">
          <template #default="{ row }">
            {{ formatText(row.orderNo) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="applicantName" label="申请人" width="150">
          <template #default="{ row }">
            {{ row.applicantName || row.applicantId || '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="respondentName" label="被处理对象" width="150">
          <template #default="{ row }">
            {{ row.respondentName || row.respondentId || '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="title" label="案件标题" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            {{ formatText(row.title) }}
          </template>
        </ElTableColumn>
        <ElTableColumn label="案件状态" width="130">
          <template #default="{ row }">
            <ElTag :type="getAfterSalesCaseStatusTagType(row.caseStatus)">
              {{ getAfterSalesCaseStatusText(row) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn label="优先级" width="100">
          <template #default="{ row }">
            <ElTag :type="getAfterSalesPriorityTagType(row.priority)" effect="plain">
              {{ getAfterSalesPriorityText(row) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="assigneeAdminName" label="负责人" width="140">
          <template #default="{ row }">
            {{ row.assigneeAdminName || row.assigneeAdminId || '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="lastEventType" label="最近事件" width="150">
          <template #default="{ row }">
            {{ formatText(row.lastEventType) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="lastEventTime" label="最近事件时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.lastEventTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.createTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('after-sales:query')"
              link
              type="primary"
              @click="handleViewDetail(row)"
            >
              详情
            </ElButton>
            <ElButton
              v-if="hasPermission('after-sales:assign')"
              link
              type="primary"
              :disabled="!canAssignAfterSalesCase(row)"
              @click="openAssignDialog(row)"
            >
              分派
            </ElButton>
            <ElButton
              v-if="hasPermission('after-sales:handle')"
              link
              type="primary"
              :disabled="!canAddAfterSalesNote(row)"
              @click="openNoteDialog(row)"
            >
              备注
            </ElButton>
            <ElButton
              v-if="hasPermission('after-sales:handle')"
              link
              type="danger"
              :disabled="!canCloseAfterSalesCase(row)"
              @click="openCloseDialog(row)"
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
      title="售后案件详情"
      size="760px"
      destroy-on-close
      @closed="currentCase = null"
    >
      <div v-loading="detailLoading">
        <template v-if="currentCase">
          <ElDescriptions title="基本信息" :column="2" border>
            <ElDescriptionsItem label="案件编号">
              {{ currentCase.caseNo }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="案件状态">
              <ElTag :type="getAfterSalesCaseStatusTagType(currentCase.caseStatus)">
                {{ getAfterSalesCaseStatusText(currentCase) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="案件类型">
              {{ getAfterSalesCaseTypeText(currentCase) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="来源类型">
              {{ getAfterSalesSourceTypeText(currentCase) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="来源编号">
              {{ formatText(currentCase.sourceNo) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="订单编号">
              {{ formatText(currentCase.orderNo) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="申请人">
              {{ currentCase.applicantName || currentCase.applicantId || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="被处理对象">
              {{ currentCase.respondentName || currentCase.respondentId || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="优先级">
              <ElTag :type="getAfterSalesPriorityTagType(currentCase.priority)" effect="plain">
                {{ getAfterSalesPriorityText(currentCase) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="负责人">
              {{ currentCase.assigneeAdminName || currentCase.assigneeAdminId || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="案件标题" :span="2">
              {{ formatText(currentCase.title) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="案件描述" :span="2">
              {{ formatText(currentCase.description) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="创建时间">
              {{ formatTime(currentCase.createTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="更新时间">
              {{ formatTime(currentCase.updateTime) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="关闭原因" :span="2">
              {{ formatText(currentCase.closeReason) }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <ElCard shadow="never" class="mt-16px">
            <template #header>
              <div class="card-header">
                <span>来源业务详情</span>
              </div>
            </template>
            <ElEmpty v-if="!sourceDetailText" description="暂无来源业务详情" />
            <pre v-else class="source-json">{{ sourceDetailText }}</pre>
          </ElCard>

          <ElCard shadow="never" class="mt-16px">
            <template #header>
              <div class="card-header">
                <span>时间线</span>
              </div>
            </template>
            <ElEmpty v-if="sortedTimelines.length === 0" description="暂无时间线" />
            <ElTimeline v-else>
              <ElTimelineItem
                v-for="item in sortedTimelines"
                :key="item.id"
                :timestamp="formatTime(item.createTime)"
                placement="top"
              >
                <div class="timeline-title">
                  <span>{{ item.eventTitle || item.eventType || '-' }}</span>
                  <ElTag size="small" :type="getTimelineVisibilityTag(item).type" effect="plain">
                    {{ getTimelineVisibilityTag(item).text }}
                  </ElTag>
                </div>
                <div class="timeline-content">{{ item.eventContent || '-' }}</div>
                <div class="timeline-meta">
                  {{ item.fromStatusText || '-' }} → {{ item.toStatusText || '-' }} /
                  {{ item.operatorTypeText || '-' }}
                  {{ item.operatorNameSnapshot || item.operatorId || '' }}
                </div>
              </ElTimelineItem>
            </ElTimeline>
          </ElCard>

          <ElCard shadow="never" class="mt-16px">
            <template #header>
              <div class="card-header">
                <span>后台备注</span>
                <ElButton
                  v-if="hasPermission('after-sales:handle') && canAddAfterSalesNote(currentCase)"
                  type="primary"
                  @click="openNoteDialog(currentCase)"
                >
                  添加备注
                </ElButton>
              </div>
            </template>
            <ElEmpty v-if="sortedNotes.length === 0" description="暂无后台备注" />
            <div v-else class="note-list">
              <div v-for="item in sortedNotes" :key="item.id" class="note-item">
                <div class="note-header">
                  <div>
                    <span class="note-type">{{ item.noteTypeText || item.noteType || '-' }}</span>
                    <span class="note-admin">{{ item.adminName || item.adminId || '-' }}</span>
                  </div>
                  <ElTag size="small" :type="getNoteVisibilityTag(item).type" effect="plain">
                    {{ getNoteVisibilityTag(item).text }}
                  </ElTag>
                </div>
                <div class="note-content">{{ item.content || '-' }}</div>
                <div class="note-time">{{ formatTime(item.createTime) }}</div>
              </div>
            </div>
          </ElCard>
        </template>

        <ElEmpty v-else-if="!detailLoading" description="暂无详情" />
      </div>

      <template #footer>
        <ElButton @click="detailVisible = false">关闭</ElButton>
        <ElButton @click="loadAfterSalesDetail()">刷新详情</ElButton>
        <ElButton
          v-if="currentCase && hasPermission('after-sales:assign')"
          type="primary"
          :disabled="!canAssignAfterSalesCase(currentCase)"
          @click="openAssignDialog(currentCase)"
        >
          分派
        </ElButton>
        <ElButton
          v-if="currentCase && hasPermission('after-sales:handle')"
          type="danger"
          :disabled="!canCloseAfterSalesCase(currentCase)"
          @click="openCloseDialog(currentCase)"
        >
          关闭案件
        </ElButton>
      </template>
    </ElDrawer>

    <ElDialog
      v-model="assignVisible"
      title="分派售后案件"
      width="520px"
      destroy-on-close
      @closed="resetAssignForm"
    >
      <ElForm ref="assignFormRef" :model="assignForm" :rules="assignRules" label-width="120px">
        <ElFormItem label="负责人ID" prop="assigneeAdminId">
          <ElInputNumber
            v-model="assignForm.assigneeAdminId"
            :min="1"
            :controls="false"
            class="w-[100%]"
            placeholder="请输入管理员ID"
            @change="handleAssignParamChange"
          />
        </ElFormItem>
        <ElFormItem label="分派备注" prop="remark">
          <ElInput
            v-model="assignForm.remark"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="可选，填写分派说明"
            @input="handleAssignParamChange"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="assignLoading" @click="assignVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="assignLoading" @click="submitAssign">确认分派</ElButton>
      </template>
    </ElDialog>

    <ElDialog
      v-model="noteVisible"
      title="添加售后备注"
      width="560px"
      destroy-on-close
      @closed="resetNoteForm"
    >
      <ElForm ref="noteFormRef" :model="noteForm" :rules="noteRules" label-width="120px">
        <ElFormItem label="备注类型" prop="noteType">
          <ElSelect v-model="noteForm.noteType" class="w-[100%]" @change="handleNoteParamChange">
            <ElOption
              v-for="item in AFTER_SALES_NOTE_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="可见性" prop="visibility">
          <ElRadioGroup v-model="noteForm.visibility" @change="handleNoteParamChange">
            <ElRadioButton
              v-for="item in AFTER_SALES_NOTE_VISIBILITY_OPTIONS"
              :key="item.value"
              :label="item.value"
            >
              {{ item.label }}
            </ElRadioButton>
          </ElRadioGroup>
        </ElFormItem>
        <ElFormItem label="备注内容" prop="content">
          <ElInput
            v-model="noteForm.content"
            type="textarea"
            :rows="5"
            maxlength="1000"
            show-word-limit
            placeholder="请输入备注内容"
            @input="handleNoteParamChange"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="noteLoading" @click="noteVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="noteLoading" @click="submitNote">提交备注</ElButton>
      </template>
    </ElDialog>

    <ElDialog
      v-model="closeVisible"
      title="关闭售后案件"
      width="560px"
      destroy-on-close
      @closed="resetCloseForm"
    >
      <ElAlert
        title="关闭案件前请确认处理结论。已解决、已关闭、已驳回均会改变案件状态。"
        type="warning"
        show-icon
        :closable="false"
        class="mb-16px"
      />
      <ElForm ref="closeFormRef" :model="closeForm" :rules="closeRules" label-width="120px">
        <ElFormItem label="关闭状态" prop="closeStatus">
          <ElSelect
            v-model="closeForm.closeStatus"
            class="w-[100%]"
            @change="handleCloseParamChange"
          >
            <ElOption
              v-for="item in AFTER_SALES_CLOSE_STATUS_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="用户可见">
          <ElSwitch
            v-model="closeForm.visibleToUser"
            active-text="生成用户可见时间线"
            inactive-text="仅后台记录"
            @change="handleCloseParamChange"
          />
        </ElFormItem>
        <ElFormItem label="关闭原因" prop="closeReason">
          <ElInput
            v-model="closeForm.closeReason"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="请输入关闭原因"
            @input="handleCloseParamChange"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="closeLoading" @click="closeVisible = false">取消</ElButton>
        <ElButton type="danger" :loading="closeLoading" @click="submitClose">确认关闭</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.admin-after-sales-page {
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
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.source-json {
  max-height: 320px;
  padding: 12px;
  margin: 0;
  overflow: auto;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-regular);
  background: var(--el-fill-color-lighter);
  border-radius: 6px;
}

.timeline-title {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.timeline-content {
  margin-top: 6px;
  color: var(--el-text-color-primary);
  white-space: pre-wrap;
}

.timeline-meta {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.note-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.note-item {
  padding: 12px;
  background: var(--el-fill-color-lighter);
  border-radius: 8px;
}

.note-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.note-type {
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.note-admin {
  margin-left: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.note-content {
  margin-top: 8px;
  color: var(--el-text-color-regular);
  white-space: pre-wrap;
}

.note-time {
  margin-top: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
