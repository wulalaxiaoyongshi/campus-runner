<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  assignRiskCase,
  createRiskBlacklist,
  createRiskRule,
  deleteRiskRule,
  getRiskCaseDetail,
  getRiskEventDetail,
  getRiskStatistics,
  handleRiskCase,
  pageRiskBlacklists,
  pageRiskCases,
  pageRiskEvents,
  pageRiskRules,
  removeRiskBlacklist,
  updateRiskRule
} from '@/api/adminRisk'
import type {
  RiskBlacklistCreateRequest,
  RiskBlacklistPageQueryParams,
  RiskBlacklistVO,
  RiskCaseAssignRequest,
  RiskCaseDetailVO,
  RiskCaseHandleRequest,
  RiskCasePageQueryParams,
  RiskCaseVO,
  RiskEventPageQueryParams,
  RiskEventVO,
  RiskRuleCreateRequest,
  RiskRulePageQueryParams,
  RiskRuleUpdateRequest,
  RiskRuleVO,
  RiskStatisticsQueryParams,
  RiskStatisticsVO
} from '@/api/adminRisk/types'
import {
  RISK_AUTO_CREATE_CASE_OPTIONS,
  RISK_BLACKLIST_LEVEL_OPTIONS,
  RISK_BLACKLIST_STATUS_OPTIONS,
  RISK_BLACKLIST_SUBJECT_TYPE_OPTIONS,
  RISK_CASE_PRIORITY_OPTIONS,
  RISK_CASE_STATUS_OPTIONS,
  RISK_EVENT_STATUS_OPTIONS,
  RISK_HANDLE_ACTION_OPTIONS,
  RISK_LEVEL_OPTIONS,
  RISK_RULE_CATEGORY_OPTIONS,
  RISK_RULE_STATUS_OPTIONS,
  RISK_SUBJECT_TYPE_OPTIONS,
  RISK_TRIGGER_EVENT_TYPE_OPTIONS,
  canDeleteRiskRule,
  canHandleRiskCase,
  getBlacklistLevelTagType,
  getBlacklistStatusTagType,
  getCasePriorityTagType,
  getCaseStatusTagType,
  getEventStatusTagType,
  getRiskLevelTagType,
  getRuleStatusTagType
} from '@/constants/adminRisk'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

type TabName = 'overview' | 'blacklist' | 'case' | 'event' | 'rule'

const DATA_CHANGED_CODES = [62003, 10001, 10002]

const activeTab = ref<TabName>('overview')

const statisticsLoading = ref(false)
const blacklistLoading = ref(false)
const caseLoading = ref(false)
const caseDetailLoading = ref(false)
const eventLoading = ref(false)
const eventDetailLoading = ref(false)
const ruleLoading = ref(false)

const blacklistSubmitting = ref(false)
const blacklistRemoveSubmitting = ref(false)
const caseAssignSubmitting = ref(false)
const caseHandleSubmitting = ref(false)
const ruleSubmitting = ref(false)
const ruleDeleteSubmitting = ref(false)

const statistics = ref<RiskStatisticsVO | null>(null)
const blacklistList = ref<RiskBlacklistVO[]>([])
const caseList = ref<RiskCaseVO[]>([])
const eventList = ref<RiskEventVO[]>([])
const ruleList = ref<RiskRuleVO[]>([])
const blacklistTotal = ref(0)
const caseTotal = ref(0)
const eventTotal = ref(0)
const ruleTotal = ref(0)

const statisticsTimeRange = ref<[string, string] | []>([])
const blacklistTimeRange = ref<[string, string] | []>([])
const caseTimeRange = ref<[string, string] | []>([])
const eventTimeRange = ref<[string, string] | []>([])

const blacklistDialogVisible = ref(false)
const caseDetailVisible = ref(false)
const eventDetailVisible = ref(false)
const assignDialogVisible = ref(false)
const handleDialogVisible = ref(false)
const ruleDialogVisible = ref(false)

const currentBlacklist = ref<RiskBlacklistVO | null>(null)
const currentCase = ref<RiskCaseVO | null>(null)
const currentCaseDetail = ref<RiskCaseDetailVO | null>(null)
const currentEvent = ref<RiskEventVO | null>(null)
const currentRule = ref<RiskRuleVO | null>(null)
const ruleDialogMode = ref<'create' | 'edit'>('create')

const blacklistFormRef = ref<FormInstance>()
const assignFormRef = ref<FormInstance>()
const handleFormRef = ref<FormInstance>()
const ruleFormRef = ref<FormInstance>()

const statisticsQuery = reactive<RiskStatisticsQueryParams>({
  beginTime: undefined,
  endTime: undefined,
  userId: undefined,
  runnerId: undefined,
  deviceFingerprint: ''
})

const blacklistQuery = reactive<RiskBlacklistPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  subjectType: undefined,
  subjectValue: '',
  userId: undefined,
  runnerId: undefined,
  deviceFingerprint: '',
  phone: '',
  blacklistLevel: undefined,
  blacklistStatus: undefined,
  beginTime: undefined,
  endTime: undefined
})

const caseQuery = reactive<RiskCasePageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  caseNo: '',
  sourceEventNo: '',
  subjectType: undefined,
  userId: undefined,
  runnerId: undefined,
  orderId: undefined,
  orderNo: '',
  deviceFingerprint: '',
  riskLevel: undefined,
  casePriority: undefined,
  caseStatus: undefined,
  assignedAdminId: undefined,
  beginTime: undefined,
  endTime: undefined
})

const eventQuery = reactive<RiskEventPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  eventNo: '',
  eventType: '',
  subjectType: undefined,
  userId: undefined,
  runnerId: undefined,
  orderId: undefined,
  orderNo: '',
  deviceFingerprint: '',
  riskLevel: undefined,
  eventStatus: undefined,
  ruleCode: '',
  beginTime: undefined,
  endTime: undefined
})

const ruleQuery = reactive<RiskRulePageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  ruleCode: '',
  ruleName: '',
  ruleCategory: '',
  triggerEventType: '',
  ruleStatus: undefined,
  riskLevel: undefined
})

const blacklistForm = reactive<RiskBlacklistCreateRequest>({
  requestId: '',
  subjectType: 1,
  subjectId: undefined,
  subjectValue: '',
  userId: undefined,
  runnerId: undefined,
  deviceFingerprint: '',
  phone: '',
  blacklistLevel: 2,
  reasonType: '',
  reasonText: '',
  expireTime: undefined
})

const assignForm = reactive<RiskCaseAssignRequest>({
  requestId: '',
  assignedAdminId: undefined as unknown as number,
  assignReason: '',
  version: undefined as unknown as number
})

const handleForm = reactive<RiskCaseHandleRequest>({
  requestId: '',
  handleAction: 'WARN',
  handleResult: '',
  addBlacklistFlag: false,
  blacklistLevel: undefined,
  blacklistExpireTime: undefined,
  version: undefined as unknown as number
})

const ruleForm = reactive<RiskRuleCreateRequest & { version?: number }>({
  requestId: '',
  ruleCode: '',
  ruleName: '',
  ruleCategory: 'ORDER',
  triggerEventType: 'ORDER_CREATED',
  riskLevel: 2,
  riskScore: 50,
  ruleStatus: 0,
  conditionJson: '{}',
  actionJson: '{}',
  autoCreateCase: 1,
  casePriority: 2,
  remark: '',
  version: undefined
})

const hasAnyPermission = computed(() => {
  return [
    'risk:manage',
    'risk:statistics:query',
    'risk:blacklist:query',
    'risk:case:query',
    'risk:event:query',
    'risk:rule:query'
  ].some((permission) => hasPermission(permission))
})

const ruleDialogTitle = computed(() =>
  ruleDialogMode.value === 'create' ? '新增风控规则' : '编辑风控规则'
)

const formatText = (value?: string | number | null) => {
  return value === undefined || value === null || value === '' ? '-' : String(value)
}

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const generateRequestId = (prefix: string) => {
  return `${prefix}-${createRequestId()}`
}

const getErrorCode = (error: unknown) => {
  return Number((error as { code?: number })?.code || 0)
}

const handleBusinessError = (error: unknown) => {
  if (DATA_CHANGED_CODES.includes(getErrorCode(error))) {
    ElMessage.warning('数据已变化，请刷新后重试')
  }
}

const hasVersion = (version: unknown) => {
  return version !== undefined && version !== null && version !== ''
}

const normalizeParams = <T extends Record<string, unknown>>(params: T) => {
  const next = { ...params }
  Object.keys(next).forEach((key) => {
    if (next[key] === '' || next[key] === null) {
      delete next[key]
    }
  })
  return next
}

const syncRange = (
  target: { beginTime?: string; endTime?: string },
  range: [string, string] | []
) => {
  if (Array.isArray(range) && range.length === 2) {
    target.beginTime = range[0]
    target.endTime = range[1]
  } else {
    target.beginTime = undefined
    target.endTime = undefined
  }
}

const formatJson = (value?: string | null) => {
  if (!value) return '-'
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch (error) {
    return value
  }
}

const validateJson = (_rule: unknown, value: string, callback: (error?: Error) => void) => {
  if (!value || !value.trim()) {
    callback(new Error('JSON 不能为空'))
    return
  }

  try {
    JSON.parse(value)
    callback()
  } catch (error) {
    callback(new Error('请输入合法 JSON 字符串'))
  }
}

const blacklistRules: FormRules = {
  subjectType: [{ required: true, message: '请选择主体类型', trigger: 'change' }],
  subjectValue: [
    { required: true, message: '请输入主体值', trigger: 'blur' },
    { max: 128, message: '主体值不能超过 128 个字符', trigger: 'blur' }
  ],
  blacklistLevel: [{ required: true, message: '请选择名单等级', trigger: 'change' }],
  reasonType: [{ max: 64, message: '原因类型不能超过 64 个字符', trigger: 'blur' }],
  reasonText: [
    { required: true, message: '请输入原因说明', trigger: 'blur' },
    { max: 500, message: '原因说明不能超过 500 个字符', trigger: 'blur' }
  ]
}

const assignRules: FormRules = {
  assignedAdminId: [{ required: true, message: '请输入分派管理员 ID', trigger: 'blur' }],
  assignReason: [{ max: 500, message: '分派原因不能超过 500 个字符', trigger: 'blur' }]
}

const handleRules: FormRules = {
  handleAction: [{ required: true, message: '请选择处理动作', trigger: 'change' }],
  handleResult: [
    { required: true, message: '请输入处理结果', trigger: 'blur' },
    { max: 1000, message: '处理结果不能超过 1000 个字符', trigger: 'blur' }
  ]
}

const ruleRules: FormRules = {
  ruleCode: [
    { required: true, message: '请输入规则编码', trigger: 'blur' },
    { max: 64, message: '规则编码不能超过 64 个字符', trigger: 'blur' }
  ],
  ruleName: [
    { required: true, message: '请输入规则名称', trigger: 'blur' },
    { max: 128, message: '规则名称不能超过 128 个字符', trigger: 'blur' }
  ],
  ruleCategory: [{ required: true, message: '请选择规则分类', trigger: 'change' }],
  triggerEventType: [{ required: true, message: '请选择触发事件', trigger: 'change' }],
  riskLevel: [{ required: true, message: '请选择风险等级', trigger: 'change' }],
  riskScore: [
    { required: true, message: '请输入风险分值', trigger: 'blur' },
    { type: 'number', min: 0, max: 100, message: '风险分值范围为 0-100', trigger: 'blur' }
  ],
  ruleStatus: [{ required: true, message: '请选择规则状态', trigger: 'change' }],
  conditionJson: [{ validator: validateJson, trigger: 'blur' }],
  actionJson: [{ validator: validateJson, trigger: 'blur' }],
  autoCreateCase: [{ required: true, message: '请选择是否自动创建案件', trigger: 'change' }],
  casePriority: [{ required: true, message: '请选择案件优先级', trigger: 'change' }],
  remark: [{ max: 500, message: '备注不能超过 500 个字符', trigger: 'blur' }]
}

const statisticsCards = computed(() => [
  { label: '风险事件总数', value: statistics.value?.eventCount ?? 0 },
  { label: '待处理风险事件', value: statistics.value?.pendingEventCount ?? 0 },
  { label: '高风险事件', value: statistics.value?.highRiskEventCount ?? 0 },
  { label: '风控案件总数', value: statistics.value?.caseCount ?? 0 },
  { label: '待处理案件', value: statistics.value?.pendingCaseCount ?? 0 },
  { label: '生效风险名单', value: statistics.value?.activeBlacklistCount ?? 0 },
  { label: '待处理申诉', value: statistics.value?.pendingAppealCount ?? 0 },
  { label: '设备上下文上报', value: statistics.value?.deviceContextCount ?? 0 }
])

const loadStatistics = async () => {
  if (!hasPermission('risk:statistics:query')) return
  syncRange(statisticsQuery, statisticsTimeRange.value)
  statisticsLoading.value = true
  try {
    const res = await getRiskStatistics(normalizeParams(statisticsQuery))
    statistics.value = res.data || null
  } finally {
    statisticsLoading.value = false
  }
}

const loadBlacklists = async () => {
  if (!hasPermission('risk:blacklist:query')) return
  syncRange(blacklistQuery, blacklistTimeRange.value)
  blacklistLoading.value = true
  try {
    const res = await pageRiskBlacklists(normalizeParams(blacklistQuery))
    blacklistList.value = res.data?.records || []
    blacklistTotal.value = res.data?.total || 0
  } finally {
    blacklistLoading.value = false
  }
}

const loadCases = async () => {
  if (!hasPermission('risk:case:query')) return
  syncRange(caseQuery, caseTimeRange.value)
  caseLoading.value = true
  try {
    const res = await pageRiskCases(normalizeParams(caseQuery))
    caseList.value = res.data?.records || []
    caseTotal.value = res.data?.total || 0
  } finally {
    caseLoading.value = false
  }
}

const loadEvents = async () => {
  if (!hasPermission('risk:event:query')) return
  syncRange(eventQuery, eventTimeRange.value)
  eventLoading.value = true
  try {
    const res = await pageRiskEvents(normalizeParams(eventQuery))
    eventList.value = res.data?.records || []
    eventTotal.value = res.data?.total || 0
  } finally {
    eventLoading.value = false
  }
}

const loadRules = async () => {
  if (!hasPermission('risk:rule:query')) return
  ruleLoading.value = true
  try {
    const res = await pageRiskRules(normalizeParams(ruleQuery))
    ruleList.value = res.data?.records || []
    ruleTotal.value = res.data?.total || 0
  } finally {
    ruleLoading.value = false
  }
}

const loadCaseDetail = async (caseId: number) => {
  caseDetailLoading.value = true
  try {
    const res = await getRiskCaseDetail(caseId)
    currentCaseDetail.value = res.data || null
    return currentCaseDetail.value
  } finally {
    caseDetailLoading.value = false
  }
}

const handleSearch = (type: TabName) => {
  if (type === 'overview') loadStatistics()
  if (type === 'blacklist') {
    blacklistQuery.pageNo = 1
    loadBlacklists()
  }
  if (type === 'case') {
    caseQuery.pageNo = 1
    loadCases()
  }
  if (type === 'event') {
    eventQuery.pageNo = 1
    loadEvents()
  }
  if (type === 'rule') {
    ruleQuery.pageNo = 1
    loadRules()
  }
}

const handleReset = (type: TabName) => {
  if (type === 'overview') {
    Object.assign(statisticsQuery, {
      beginTime: undefined,
      endTime: undefined,
      userId: undefined,
      runnerId: undefined,
      deviceFingerprint: ''
    })
    statisticsTimeRange.value = []
    loadStatistics()
  }

  if (type === 'blacklist') {
    Object.assign(blacklistQuery, {
      pageNo: 1,
      pageSize: 10,
      subjectType: undefined,
      subjectValue: '',
      userId: undefined,
      runnerId: undefined,
      deviceFingerprint: '',
      phone: '',
      blacklistLevel: undefined,
      blacklistStatus: undefined,
      beginTime: undefined,
      endTime: undefined
    })
    blacklistTimeRange.value = []
    loadBlacklists()
  }

  if (type === 'case') {
    Object.assign(caseQuery, {
      pageNo: 1,
      pageSize: 10,
      caseNo: '',
      sourceEventNo: '',
      subjectType: undefined,
      userId: undefined,
      runnerId: undefined,
      orderId: undefined,
      orderNo: '',
      deviceFingerprint: '',
      riskLevel: undefined,
      casePriority: undefined,
      caseStatus: undefined,
      assignedAdminId: undefined,
      beginTime: undefined,
      endTime: undefined
    })
    caseTimeRange.value = []
    loadCases()
  }

  if (type === 'event') {
    Object.assign(eventQuery, {
      pageNo: 1,
      pageSize: 10,
      eventNo: '',
      eventType: '',
      subjectType: undefined,
      userId: undefined,
      runnerId: undefined,
      orderId: undefined,
      orderNo: '',
      deviceFingerprint: '',
      riskLevel: undefined,
      eventStatus: undefined,
      ruleCode: '',
      beginTime: undefined,
      endTime: undefined
    })
    eventTimeRange.value = []
    loadEvents()
  }

  if (type === 'rule') {
    Object.assign(ruleQuery, {
      pageNo: 1,
      pageSize: 10,
      ruleCode: '',
      ruleName: '',
      ruleCategory: '',
      triggerEventType: '',
      ruleStatus: undefined,
      riskLevel: undefined
    })
    loadRules()
  }
}

const handleTabChange = (name: TabName) => {
  if (name === 'overview' && !statistics.value) loadStatistics()
  if (name === 'blacklist' && blacklistList.value.length === 0) loadBlacklists()
  if (name === 'case' && caseList.value.length === 0) loadCases()
  if (name === 'event' && eventList.value.length === 0) loadEvents()
  if (name === 'rule' && ruleList.value.length === 0) loadRules()
}

const openCreateBlacklist = () => {
  Object.assign(blacklistForm, {
    requestId: '',
    subjectType: 1,
    subjectId: undefined,
    subjectValue: '',
    userId: undefined,
    runnerId: undefined,
    deviceFingerprint: '',
    phone: '',
    blacklistLevel: 2,
    reasonType: '',
    reasonText: '',
    expireTime: undefined
  })
  blacklistDialogVisible.value = true
}

const syncBlacklistSubjectValue = () => {
  if (blacklistForm.subjectType === 1 && blacklistForm.userId) {
    blacklistForm.subjectId = blacklistForm.userId
    blacklistForm.subjectValue = String(blacklistForm.userId)
  } else if (blacklistForm.subjectType === 2 && blacklistForm.runnerId) {
    blacklistForm.subjectId = blacklistForm.runnerId
    blacklistForm.subjectValue = String(blacklistForm.runnerId)
  } else if (blacklistForm.subjectType === 3 && blacklistForm.deviceFingerprint) {
    blacklistForm.subjectId = undefined
    blacklistForm.subjectValue = blacklistForm.deviceFingerprint
  } else if (blacklistForm.subjectType === 4 && blacklistForm.phone) {
    blacklistForm.subjectId = undefined
    blacklistForm.subjectValue = blacklistForm.phone
  }
}

const submitBlacklist = async () => {
  if (!blacklistFormRef.value) return
  syncBlacklistSubjectValue()
  const valid = await blacklistFormRef.value.validate()
  if (!valid) return
  blacklistSubmitting.value = true
  blacklistForm.requestId = generateRequestId('risk-blacklist-add')
  try {
    await createRiskBlacklist({ ...blacklistForm })
    ElMessage.success('新增风险名单成功')
    blacklistDialogVisible.value = false
    loadBlacklists()
  } catch (error) {
    handleBusinessError(error)
  } finally {
    blacklistSubmitting.value = false
  }
}

const removeBlacklistRow = async (row: RiskBlacklistVO) => {
  if (!hasVersion(row.version)) {
    ElMessage.error('缺少名单版本号，请刷新后重试')
    return
  }

  try {
    const { value } = await ElMessageBox.prompt('请输入移除原因', '移除风险名单', {
      confirmButtonText: '确认移除',
      cancelButtonText: '取消',
      inputPattern: /.+/,
      inputErrorMessage: '移除原因不能为空',
      type: 'warning'
    })
    blacklistRemoveSubmitting.value = true
    currentBlacklist.value = row
    await removeRiskBlacklist(row.id, {
      requestId: generateRequestId('risk-blacklist-remove'),
      removeReason: value,
      version: row.version as number
    })
    ElMessage.success('移除风险名单成功')
    loadBlacklists()
  } catch (error) {
    if (error !== 'cancel') handleBusinessError(error)
  } finally {
    blacklistRemoveSubmitting.value = false
    currentBlacklist.value = null
  }
}

const openCaseDetail = async (row: RiskCaseVO) => {
  currentCase.value = row
  currentCaseDetail.value = null
  caseDetailVisible.value = true
  await loadCaseDetail(row.id)
}

const openCaseFromEvent = async (caseId?: number) => {
  if (!caseId) return
  currentCase.value = { id: caseId } as RiskCaseVO
  currentCaseDetail.value = null
  caseDetailVisible.value = true
  await loadCaseDetail(caseId)
}

const openAssignCase = (row: RiskCaseVO) => {
  if (!hasVersion(row.version)) {
    ElMessage.error('缺少案件版本号，请刷新后重试')
    return
  }
  currentCase.value = row
  Object.assign(assignForm, {
    requestId: '',
    assignedAdminId: undefined,
    assignReason: '',
    version: row.version
  })
  assignDialogVisible.value = true
}

const submitAssignCase = async () => {
  if (!assignFormRef.value || !currentCase.value) return
  const valid = await assignFormRef.value.validate()
  if (!valid) return
  caseAssignSubmitting.value = true
  assignForm.requestId = generateRequestId('risk-case-assign')
  try {
    await assignRiskCase(currentCase.value.id, { ...assignForm })
    ElMessage.success('分派成功')
    assignDialogVisible.value = false
    loadCases()
  } catch (error) {
    handleBusinessError(error)
  } finally {
    caseAssignSubmitting.value = false
  }
}

const openHandleCase = (row: RiskCaseVO) => {
  if (!canHandleRiskCase(row.caseStatus)) {
    ElMessage.warning('当前案件状态不允许处理')
    return
  }
  if (!hasVersion(row.version)) {
    ElMessage.error('缺少案件版本号，请刷新后重试')
    return
  }
  currentCase.value = row
  Object.assign(handleForm, {
    requestId: '',
    handleAction: 'WARN',
    handleResult: '',
    addBlacklistFlag: false,
    blacklistLevel: undefined,
    blacklistExpireTime: undefined,
    version: row.version
  })
  handleDialogVisible.value = true
}

const submitHandleCase = async () => {
  if (!handleFormRef.value || !currentCase.value) return
  const valid = await handleFormRef.value.validate()
  if (!valid) return
  if (handleForm.addBlacklistFlag && !handleForm.blacklistLevel) {
    ElMessage.error('加入风险名单时必须选择名单等级')
    return
  }
  caseHandleSubmitting.value = true
  handleForm.requestId = generateRequestId('risk-case-handle')
  try {
    await handleRiskCase(currentCase.value.id, { ...handleForm })
    ElMessage.success('处理成功')
    handleDialogVisible.value = false
    await loadCases()
    if (caseDetailVisible.value && currentCaseDetail.value?.riskCase?.id === currentCase.value.id) {
      await loadCaseDetail(currentCase.value.id)
    }
  } catch (error) {
    handleBusinessError(error)
  } finally {
    caseHandleSubmitting.value = false
  }
}

const openEventDetail = async (row: RiskEventVO) => {
  currentEvent.value = row
  eventDetailVisible.value = true
  eventDetailLoading.value = true
  try {
    const res = await getRiskEventDetail(row.id)
    currentEvent.value = res.data || row
  } finally {
    eventDetailLoading.value = false
  }
}

const openCreateRule = () => {
  ruleDialogMode.value = 'create'
  currentRule.value = null
  Object.assign(ruleForm, {
    requestId: '',
    ruleCode: '',
    ruleName: '',
    ruleCategory: 'ORDER',
    triggerEventType: 'ORDER_CREATED',
    riskLevel: 2,
    riskScore: 50,
    ruleStatus: 0,
    conditionJson: '{}',
    actionJson: '{}',
    autoCreateCase: 1,
    casePriority: 2,
    remark: '',
    version: undefined
  })
  ruleDialogVisible.value = true
}

const openEditRule = (row: RiskRuleVO) => {
  if (!hasVersion(row.version)) {
    ElMessage.error('缺少规则版本号，请刷新后重试')
    return
  }
  ruleDialogMode.value = 'edit'
  currentRule.value = row
  Object.assign(ruleForm, {
    requestId: '',
    ruleCode: row.ruleCode || '',
    ruleName: row.ruleName || '',
    ruleCategory: row.ruleCategory || 'ORDER',
    triggerEventType: row.triggerEventType || 'ORDER_CREATED',
    riskLevel: row.riskLevel ?? 2,
    riskScore: row.riskScore ?? 50,
    ruleStatus: row.ruleStatus ?? 0,
    conditionJson: row.conditionJson || '{}',
    actionJson: row.actionJson || '{}',
    autoCreateCase: row.autoCreateCase ?? 1,
    casePriority: row.casePriority ?? 2,
    remark: row.remark || '',
    version: row.version
  })
  ruleDialogVisible.value = true
}

const submitRule = async () => {
  if (!ruleFormRef.value) return
  const valid = await ruleFormRef.value.validate()
  if (!valid) return
  ruleSubmitting.value = true
  ruleForm.requestId = generateRequestId(
    ruleDialogMode.value === 'create' ? 'risk-rule-create' : 'risk-rule-update'
  )
  try {
    if (ruleDialogMode.value === 'create') {
      await createRiskRule({ ...(ruleForm as RiskRuleCreateRequest) })
      ElMessage.success('新增风控规则成功')
    } else {
      if (!currentRule.value || !hasVersion(ruleForm.version)) {
        ElMessage.error('缺少规则版本号，请刷新后重试')
        return
      }
      const payload: RiskRuleUpdateRequest = {
        requestId: ruleForm.requestId,
        ruleName: ruleForm.ruleName,
        ruleCategory: ruleForm.ruleCategory,
        triggerEventType: ruleForm.triggerEventType,
        riskLevel: ruleForm.riskLevel,
        riskScore: ruleForm.riskScore,
        ruleStatus: ruleForm.ruleStatus,
        conditionJson: ruleForm.conditionJson,
        actionJson: ruleForm.actionJson,
        autoCreateCase: ruleForm.autoCreateCase,
        casePriority: ruleForm.casePriority,
        remark: ruleForm.remark,
        version: ruleForm.version as number
      }
      await updateRiskRule(currentRule.value.id, payload)
      ElMessage.success('修改风控规则成功')
    }
    ruleDialogVisible.value = false
    loadRules()
  } catch (error) {
    handleBusinessError(error)
  } finally {
    ruleSubmitting.value = false
  }
}

const deleteRuleRow = async (row: RiskRuleVO) => {
  if (!canDeleteRiskRule(row.ruleStatus)) {
    ElMessage.warning('请先停用规则再删除')
    return
  }
  if (!hasVersion(row.version)) {
    ElMessage.error('缺少规则版本号，请刷新后重试')
    return
  }
  try {
    const { value } = await ElMessageBox.prompt('请输入删除原因', '删除风控规则', {
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    ruleDeleteSubmitting.value = true
    currentRule.value = row
    await deleteRiskRule(row.id, {
      requestId: generateRequestId('risk-rule-delete'),
      deleteReason: value,
      version: row.version as number
    })
    ElMessage.success('删除风控规则成功')
    loadRules()
  } catch (error) {
    if (error !== 'cancel') handleBusinessError(error)
  } finally {
    ruleDeleteSubmitting.value = false
    currentRule.value = null
  }
}

watch(
  () => handleForm.handleAction,
  (action) => {
    if (action === 'BLACKLIST') {
      handleForm.addBlacklistFlag = true
      handleForm.blacklistLevel = handleForm.blacklistLevel || 2
    }
  }
)

watch(
  () => activeTab.value,
  (name) => handleTabChange(name)
)

onMounted(() => {
  if (!hasAnyPermission.value) {
    ElMessage.error('无风控管理访问权限')
    return
  }
  handleTabChange(activeTab.value)
})
</script>

<template>
  <div class="risk-page">
    <ElCard shadow="never">
      <template #header>
        <div class="card-header">
          <span>异常交易与风控</span>
          <ElButton type="primary" @click="handleTabChange(activeTab)">刷新当前页</ElButton>
        </div>
      </template>

      <ElTabs v-model="activeTab">
        <ElTabPane v-if="hasPermission('risk:statistics:query')" label="风控概览" name="overview">
          <ElForm :model="statisticsQuery" inline label-width="90px" class="query-form">
            <ElFormItem label="统计时间">
              <ElDatePicker
                v-model="statisticsTimeRange"
                type="datetimerange"
                value-format="YYYY-MM-DD HH:mm:ss"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
              />
            </ElFormItem>
            <ElFormItem label="用户ID">
              <ElInputNumber v-model="statisticsQuery.userId" :min="1" controls-position="right" />
            </ElFormItem>
            <ElFormItem label="跑腿员ID">
              <ElInputNumber
                v-model="statisticsQuery.runnerId"
                :min="1"
                controls-position="right"
              />
            </ElFormItem>
            <ElFormItem label="设备指纹">
              <ElInput v-model="statisticsQuery.deviceFingerprint" clearable />
            </ElFormItem>
            <ElFormItem>
              <ElButton
                type="primary"
                :loading="statisticsLoading"
                @click="handleSearch('overview')"
              >
                查询
              </ElButton>
              <ElButton @click="handleReset('overview')">重置</ElButton>
            </ElFormItem>
          </ElForm>

          <ElRow :gutter="16" v-loading="statisticsLoading">
            <ElCol v-for="item in statisticsCards" :key="item.label" :xs="12" :sm="6" :md="6">
              <div class="stat-card">
                <div class="stat-label">{{ item.label }}</div>
                <div class="stat-value">{{ item.value }}</div>
              </div>
            </ElCol>
          </ElRow>

          <ElRow :gutter="16" class="mt-16px">
            <ElCol :xs="24" :md="8">
              <ElCard shadow="never">
                <template #header>风险等级统计</template>
                <ElTable :data="statistics?.riskLevelStats || []" border>
                  <ElTableColumn prop="name" label="等级" />
                  <ElTableColumn prop="count" label="数量" width="120" />
                </ElTable>
              </ElCard>
            </ElCol>
            <ElCol :xs="24" :md="8">
              <ElCard shadow="never">
                <template #header>事件类型统计</template>
                <ElTable :data="statistics?.eventTypeStats || []" border>
                  <ElTableColumn prop="name" label="事件类型" />
                  <ElTableColumn prop="count" label="数量" width="120" />
                </ElTable>
              </ElCard>
            </ElCol>
            <ElCol :xs="24" :md="8">
              <ElCard shadow="never">
                <template #header>案件状态统计</template>
                <ElTable :data="statistics?.caseStatusStats || []" border>
                  <ElTableColumn prop="name" label="案件状态" />
                  <ElTableColumn prop="count" label="数量" width="120" />
                </ElTable>
              </ElCard>
            </ElCol>
          </ElRow>
        </ElTabPane>

        <ElTabPane v-if="hasPermission('risk:blacklist:query')" label="风险名单" name="blacklist">
          <ElForm :model="blacklistQuery" inline label-width="90px" class="query-form">
            <ElFormItem label="主体类型">
              <ElSelect v-model="blacklistQuery.subjectType" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_BLACKLIST_SUBJECT_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="主体值">
              <ElInput v-model="blacklistQuery.subjectValue" clearable />
            </ElFormItem>
            <ElFormItem label="用户ID">
              <ElInputNumber v-model="blacklistQuery.userId" :min="1" controls-position="right" />
            </ElFormItem>
            <ElFormItem label="跑腿员ID">
              <ElInputNumber v-model="blacklistQuery.runnerId" :min="1" controls-position="right" />
            </ElFormItem>
            <ElFormItem label="设备指纹">
              <ElInput v-model="blacklistQuery.deviceFingerprint" clearable />
            </ElFormItem>
            <ElFormItem label="手机号">
              <ElInput v-model="blacklistQuery.phone" clearable />
            </ElFormItem>
            <ElFormItem label="名单等级">
              <ElSelect v-model="blacklistQuery.blacklistLevel" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_BLACKLIST_LEVEL_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="名单状态">
              <ElSelect v-model="blacklistQuery.blacklistStatus" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_BLACKLIST_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="创建时间">
              <ElDatePicker
                v-model="blacklistTimeRange"
                type="datetimerange"
                value-format="YYYY-MM-DD HH:mm:ss"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
              />
            </ElFormItem>
            <ElFormItem>
              <ElButton
                type="primary"
                :loading="blacklistLoading"
                @click="handleSearch('blacklist')"
              >
                查询
              </ElButton>
              <ElButton @click="handleReset('blacklist')">重置</ElButton>
              <ElButton
                v-if="hasPermission('risk:blacklist:add')"
                type="success"
                @click="openCreateBlacklist"
              >
                新增风险名单
              </ElButton>
            </ElFormItem>
          </ElForm>

          <ElTable :data="blacklistList" v-loading="blacklistLoading" border>
            <ElTableColumn prop="blacklistNo" label="名单编号" min-width="170" />
            <ElTableColumn label="主体类型" min-width="100">
              <template #default="{ row }">{{ formatText(row.subjectTypeName) }}</template>
            </ElTableColumn>
            <ElTableColumn
              prop="subjectValue"
              label="主体值"
              min-width="160"
              show-overflow-tooltip
            />
            <ElTableColumn prop="userId" label="用户ID" min-width="100" />
            <ElTableColumn prop="runnerId" label="跑腿员ID" min-width="110" />
            <ElTableColumn
              prop="deviceFingerprint"
              label="设备指纹"
              min-width="180"
              show-overflow-tooltip
            />
            <ElTableColumn prop="phone" label="手机号" min-width="130" />
            <ElTableColumn label="等级" min-width="90">
              <template #default="{ row }">
                <ElTag :type="getBlacklistLevelTagType(row.blacklistLevel)">
                  {{ formatText(row.blacklistLevelName) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn label="状态" min-width="100">
              <template #default="{ row }">
                <ElTag :type="getBlacklistStatusTagType(row.blacklistStatus)">
                  {{ formatText(row.blacklistStatusName) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="reasonType" label="原因类型" min-width="120" />
            <ElTableColumn
              prop="reasonText"
              label="原因说明"
              min-width="220"
              show-overflow-tooltip
            />
            <ElTableColumn prop="sourceTypeName" label="来源" min-width="120" />
            <ElTableColumn label="生效时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.effectiveTime) }}</template>
            </ElTableColumn>
            <ElTableColumn label="过期时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.expireTime) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="version" label="版本" width="80" />
            <ElTableColumn label="创建时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </ElTableColumn>
            <ElTableColumn label="操作" fixed="right" width="130">
              <template #default="{ row }">
                <ElButton
                  v-if="hasPermission('risk:blacklist:remove') && row.blacklistStatus === 1"
                  link
                  type="danger"
                  :loading="blacklistRemoveSubmitting && currentBlacklist?.id === row.id"
                  @click="removeBlacklistRow(row)"
                >
                  移除
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
          <div class="pagination">
            <ElPagination
              v-model:current-page="blacklistQuery.pageNo"
              v-model:page-size="blacklistQuery.pageSize"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              :total="blacklistTotal"
              @size-change="loadBlacklists"
              @current-change="loadBlacklists"
            />
          </div>
        </ElTabPane>

        <ElTabPane v-if="hasPermission('risk:case:query')" label="风控案件" name="case">
          <ElForm :model="caseQuery" inline label-width="100px" class="query-form">
            <ElFormItem label="案件编号">
              <ElInput v-model="caseQuery.caseNo" clearable />
            </ElFormItem>
            <ElFormItem label="来源事件">
              <ElInput v-model="caseQuery.sourceEventNo" clearable />
            </ElFormItem>
            <ElFormItem label="主体类型">
              <ElSelect v-model="caseQuery.subjectType" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_SUBJECT_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="用户ID">
              <ElInputNumber v-model="caseQuery.userId" :min="1" controls-position="right" />
            </ElFormItem>
            <ElFormItem label="跑腿员ID">
              <ElInputNumber v-model="caseQuery.runnerId" :min="1" controls-position="right" />
            </ElFormItem>
            <ElFormItem label="订单ID">
              <ElInputNumber v-model="caseQuery.orderId" :min="1" controls-position="right" />
            </ElFormItem>
            <ElFormItem label="订单编号">
              <ElInput v-model="caseQuery.orderNo" clearable />
            </ElFormItem>
            <ElFormItem label="设备指纹">
              <ElInput v-model="caseQuery.deviceFingerprint" clearable />
            </ElFormItem>
            <ElFormItem label="风险等级">
              <ElSelect v-model="caseQuery.riskLevel" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_LEVEL_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="优先级">
              <ElSelect v-model="caseQuery.casePriority" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_CASE_PRIORITY_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="案件状态">
              <ElSelect v-model="caseQuery.caseStatus" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_CASE_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="负责人ID">
              <ElInputNumber
                v-model="caseQuery.assignedAdminId"
                :min="1"
                controls-position="right"
              />
            </ElFormItem>
            <ElFormItem label="创建时间">
              <ElDatePicker
                v-model="caseTimeRange"
                type="datetimerange"
                value-format="YYYY-MM-DD HH:mm:ss"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
              />
            </ElFormItem>
            <ElFormItem>
              <ElButton type="primary" :loading="caseLoading" @click="handleSearch('case')">
                查询
              </ElButton>
              <ElButton @click="handleReset('case')">重置</ElButton>
            </ElFormItem>
          </ElForm>

          <ElTable :data="caseList" v-loading="caseLoading" border>
            <ElTableColumn prop="caseNo" label="案件编号" min-width="170" />
            <ElTableColumn prop="sourceEventNo" label="来源事件" min-width="170" />
            <ElTableColumn prop="subjectTypeName" label="主体" min-width="90" />
            <ElTableColumn prop="userId" label="用户ID" min-width="100" />
            <ElTableColumn prop="runnerId" label="跑腿员ID" min-width="110" />
            <ElTableColumn prop="orderNo" label="订单编号" min-width="160" />
            <ElTableColumn
              prop="deviceFingerprint"
              label="设备指纹"
              min-width="180"
              show-overflow-tooltip
            />
            <ElTableColumn
              prop="caseTitle"
              label="案件标题"
              min-width="200"
              show-overflow-tooltip
            />
            <ElTableColumn label="风险等级" min-width="110">
              <template #default="{ row }">
                <ElTag :type="getRiskLevelTagType(row.riskLevel)">
                  {{ formatText(row.riskLevelName) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="riskScore" label="风险分" min-width="90" />
            <ElTableColumn label="优先级" min-width="90">
              <template #default="{ row }">
                <ElTag :type="getCasePriorityTagType(row.casePriority)">
                  {{ formatText(row.casePriorityName) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn label="状态" min-width="100">
              <template #default="{ row }">
                <ElTag :type="getCaseStatusTagType(row.caseStatus)">
                  {{ formatText(row.caseStatusName) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="assignedAdminId" label="负责人" min-width="100" />
            <ElTableColumn label="分派时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.assignedTime) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="handleAdminId" label="处理人" min-width="100" />
            <ElTableColumn label="处理时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.handleTime) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="version" label="版本" width="80" />
            <ElTableColumn label="创建时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </ElTableColumn>
            <ElTableColumn label="操作" fixed="right" width="210">
              <template #default="{ row }">
                <ElButton link type="primary" @click="openCaseDetail(row)">详情</ElButton>
                <ElButton
                  v-if="hasPermission('risk:case:assign')"
                  link
                  type="primary"
                  @click="openAssignCase(row)"
                >
                  分派
                </ElButton>
                <ElButton
                  v-if="hasPermission('risk:case:handle') && canHandleRiskCase(row.caseStatus)"
                  link
                  type="warning"
                  @click="openHandleCase(row)"
                >
                  处理
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
          <div class="pagination">
            <ElPagination
              v-model:current-page="caseQuery.pageNo"
              v-model:page-size="caseQuery.pageSize"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              :total="caseTotal"
              @size-change="loadCases"
              @current-change="loadCases"
            />
          </div>
        </ElTabPane>

        <ElTabPane v-if="hasPermission('risk:event:query')" label="风险事件" name="event">
          <ElForm :model="eventQuery" inline label-width="100px" class="query-form">
            <ElFormItem label="事件编号">
              <ElInput v-model="eventQuery.eventNo" clearable />
            </ElFormItem>
            <ElFormItem label="事件类型">
              <ElInput v-model="eventQuery.eventType" clearable />
            </ElFormItem>
            <ElFormItem label="主体类型">
              <ElSelect v-model="eventQuery.subjectType" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_SUBJECT_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="用户ID">
              <ElInputNumber v-model="eventQuery.userId" :min="1" controls-position="right" />
            </ElFormItem>
            <ElFormItem label="跑腿员ID">
              <ElInputNumber v-model="eventQuery.runnerId" :min="1" controls-position="right" />
            </ElFormItem>
            <ElFormItem label="订单ID">
              <ElInputNumber v-model="eventQuery.orderId" :min="1" controls-position="right" />
            </ElFormItem>
            <ElFormItem label="订单编号">
              <ElInput v-model="eventQuery.orderNo" clearable />
            </ElFormItem>
            <ElFormItem label="设备指纹">
              <ElInput v-model="eventQuery.deviceFingerprint" clearable />
            </ElFormItem>
            <ElFormItem label="风险等级">
              <ElSelect v-model="eventQuery.riskLevel" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_LEVEL_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="事件状态">
              <ElSelect v-model="eventQuery.eventStatus" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_EVENT_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="规则编码">
              <ElInput v-model="eventQuery.ruleCode" clearable />
            </ElFormItem>
            <ElFormItem label="发生时间">
              <ElDatePicker
                v-model="eventTimeRange"
                type="datetimerange"
                value-format="YYYY-MM-DD HH:mm:ss"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
              />
            </ElFormItem>
            <ElFormItem>
              <ElButton type="primary" :loading="eventLoading" @click="handleSearch('event')">
                查询
              </ElButton>
              <ElButton @click="handleReset('event')">重置</ElButton>
            </ElFormItem>
          </ElForm>

          <ElTable :data="eventList" v-loading="eventLoading" border>
            <ElTableColumn prop="eventNo" label="事件编号" min-width="170" />
            <ElTableColumn prop="eventType" label="事件类型" min-width="170" />
            <ElTableColumn
              prop="eventName"
              label="事件名称"
              min-width="180"
              show-overflow-tooltip
            />
            <ElTableColumn prop="subjectTypeName" label="主体" min-width="90" />
            <ElTableColumn prop="userId" label="用户ID" min-width="100" />
            <ElTableColumn prop="runnerId" label="跑腿员ID" min-width="110" />
            <ElTableColumn prop="orderNo" label="订单编号" min-width="160" />
            <ElTableColumn
              prop="deviceFingerprint"
              label="设备指纹"
              min-width="180"
              show-overflow-tooltip
            />
            <ElTableColumn label="风险等级" min-width="110">
              <template #default="{ row }">
                <ElTag :type="getRiskLevelTagType(row.riskLevel)">
                  {{ formatText(row.riskLevelName) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="riskScore" label="风险分" min-width="90" />
            <ElTableColumn prop="ruleCode" label="规则编码" min-width="150" />
            <ElTableColumn prop="ruleName" label="规则名称" min-width="160" />
            <ElTableColumn label="事件状态" min-width="110">
              <template #default="{ row }">
                <ElTag :type="getEventStatusTagType(row.eventStatus)">
                  {{ formatText(row.eventStatusName) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="caseId" label="案件ID" min-width="90" />
            <ElTableColumn
              prop="eventContent"
              label="事件内容"
              min-width="220"
              show-overflow-tooltip
            />
            <ElTableColumn label="发生时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.occurTime) }}</template>
            </ElTableColumn>
            <ElTableColumn label="操作" fixed="right" width="170">
              <template #default="{ row }">
                <ElButton link type="primary" @click="openEventDetail(row)">详情</ElButton>
                <ElButton
                  v-if="row.caseId && hasPermission('risk:case:query')"
                  link
                  type="primary"
                  @click="openCaseFromEvent(row.caseId)"
                >
                  关联案件
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
          <div class="pagination">
            <ElPagination
              v-model:current-page="eventQuery.pageNo"
              v-model:page-size="eventQuery.pageSize"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              :total="eventTotal"
              @size-change="loadEvents"
              @current-change="loadEvents"
            />
          </div>
        </ElTabPane>

        <ElTabPane v-if="hasPermission('risk:rule:query')" label="风控规则" name="rule">
          <ElForm :model="ruleQuery" inline label-width="100px" class="query-form">
            <ElFormItem label="规则编码">
              <ElInput v-model="ruleQuery.ruleCode" clearable />
            </ElFormItem>
            <ElFormItem label="规则名称">
              <ElInput v-model="ruleQuery.ruleName" clearable />
            </ElFormItem>
            <ElFormItem label="规则分类">
              <ElSelect v-model="ruleQuery.ruleCategory" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_RULE_CATEGORY_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="触发事件">
              <ElSelect v-model="ruleQuery.triggerEventType" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_TRIGGER_EVENT_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="规则状态">
              <ElSelect v-model="ruleQuery.ruleStatus" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_RULE_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="风险等级">
              <ElSelect v-model="ruleQuery.riskLevel" clearable placeholder="全部">
                <ElOption
                  v-for="item in RISK_LEVEL_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem>
              <ElButton type="primary" :loading="ruleLoading" @click="handleSearch('rule')">
                查询
              </ElButton>
              <ElButton @click="handleReset('rule')">重置</ElButton>
              <ElButton
                v-if="hasPermission('risk:rule:create')"
                type="success"
                @click="openCreateRule"
              >
                新增规则
              </ElButton>
            </ElFormItem>
          </ElForm>

          <ElTable :data="ruleList" v-loading="ruleLoading" border>
            <ElTableColumn prop="ruleCode" label="规则编码" min-width="170" />
            <ElTableColumn prop="ruleName" label="规则名称" min-width="180" />
            <ElTableColumn prop="ruleCategoryName" label="规则分类" min-width="120" />
            <ElTableColumn prop="triggerEventTypeName" label="触发事件" min-width="170" />
            <ElTableColumn label="风险等级" min-width="110">
              <template #default="{ row }">
                <ElTag :type="getRiskLevelTagType(row.riskLevel)">
                  {{ formatText(row.riskLevelName) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="riskScore" label="风险分" min-width="90" />
            <ElTableColumn label="状态" min-width="90">
              <template #default="{ row }">
                <ElTag :type="getRuleStatusTagType(row.ruleStatus)">
                  {{ formatText(row.ruleStatusName) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="autoCreateCaseName" label="自动建案" min-width="110" />
            <ElTableColumn prop="casePriorityName" label="案件优先级" min-width="120" />
            <ElTableColumn prop="remark" label="备注" min-width="180" show-overflow-tooltip />
            <ElTableColumn prop="version" label="版本" width="80" />
            <ElTableColumn label="更新时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
            </ElTableColumn>
            <ElTableColumn label="操作" fixed="right" width="160">
              <template #default="{ row }">
                <ElButton
                  v-if="hasPermission('risk:rule:update')"
                  link
                  type="primary"
                  @click="openEditRule(row)"
                >
                  编辑
                </ElButton>
                <ElButton
                  v-if="hasPermission('risk:rule:delete')"
                  link
                  type="danger"
                  :loading="ruleDeleteSubmitting && currentRule?.id === row.id"
                  @click="deleteRuleRow(row)"
                >
                  删除
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
          <div class="pagination">
            <ElPagination
              v-model:current-page="ruleQuery.pageNo"
              v-model:page-size="ruleQuery.pageSize"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              :total="ruleTotal"
              @size-change="loadRules"
              @current-change="loadRules"
            />
          </div>
        </ElTabPane>
      </ElTabs>
    </ElCard>

    <ElDialog v-model="blacklistDialogVisible" title="新增风险名单" width="640px">
      <ElForm
        ref="blacklistFormRef"
        :model="blacklistForm"
        :rules="blacklistRules"
        label-width="110px"
      >
        <ElFormItem label="主体类型" prop="subjectType">
          <ElSelect v-model="blacklistForm.subjectType" @change="syncBlacklistSubjectValue">
            <ElOption
              v-for="item in RISK_BLACKLIST_SUBJECT_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="用户ID">
          <ElInputNumber
            v-model="blacklistForm.userId"
            :min="1"
            controls-position="right"
            @change="syncBlacklistSubjectValue"
          />
        </ElFormItem>
        <ElFormItem label="跑腿员ID">
          <ElInputNumber
            v-model="blacklistForm.runnerId"
            :min="1"
            controls-position="right"
            @change="syncBlacklistSubjectValue"
          />
        </ElFormItem>
        <ElFormItem label="设备指纹">
          <ElInput
            v-model="blacklistForm.deviceFingerprint"
            clearable
            @blur="syncBlacklistSubjectValue"
          />
        </ElFormItem>
        <ElFormItem label="手机号">
          <ElInput v-model="blacklistForm.phone" clearable @blur="syncBlacklistSubjectValue" />
        </ElFormItem>
        <ElFormItem label="主体值" prop="subjectValue">
          <ElInput v-model="blacklistForm.subjectValue" clearable />
        </ElFormItem>
        <ElFormItem label="名单等级" prop="blacklistLevel">
          <ElSelect v-model="blacklistForm.blacklistLevel">
            <ElOption
              v-for="item in RISK_BLACKLIST_LEVEL_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="原因类型" prop="reasonType">
          <ElInput v-model="blacklistForm.reasonType" clearable />
        </ElFormItem>
        <ElFormItem label="原因说明" prop="reasonText">
          <ElInput v-model="blacklistForm.reasonText" type="textarea" :rows="3" />
        </ElFormItem>
        <ElFormItem label="过期时间">
          <ElDatePicker
            v-model="blacklistForm.expireTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="不填表示长期有效"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="blacklistDialogVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="blacklistSubmitting" @click="submitBlacklist">
          提交
        </ElButton>
      </template>
    </ElDialog>

    <ElDrawer v-model="caseDetailVisible" title="风控案件详情" size="60%">
      <div v-loading="caseDetailLoading">
        <ElDescriptions :column="2" border title="基本信息">
          <ElDescriptionsItem label="案件编号">
            {{ formatText(currentCaseDetail?.riskCase?.caseNo) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="案件标题">
            {{ formatText(currentCaseDetail?.riskCase?.caseTitle) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="主体">
            {{ formatText(currentCaseDetail?.riskCase?.subjectTypeName) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="风险等级">
            {{ formatText(currentCaseDetail?.riskCase?.riskLevelName) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="优先级">
            {{ formatText(currentCaseDetail?.riskCase?.casePriorityName) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="状态">
            {{ formatText(currentCaseDetail?.riskCase?.caseStatusName) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="案件描述" :span="2">
            {{ formatText(currentCaseDetail?.riskCase?.caseDesc) }}
          </ElDescriptionsItem>
        </ElDescriptions>

        <ElDescriptions class="mt-16px" :column="2" border title="来源风险事件">
          <ElDescriptionsItem label="事件编号">
            {{ formatText(currentCaseDetail?.sourceEvent?.eventNo) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="事件名称">
            {{ formatText(currentCaseDetail?.sourceEvent?.eventName) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="规则编码">
            {{ formatText(currentCaseDetail?.sourceEvent?.ruleCode) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="发生时间">
            {{ formatTime(currentCaseDetail?.sourceEvent?.occurTime) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="事件内容" :span="2">
            {{ formatText(currentCaseDetail?.sourceEvent?.eventContent) }}
          </ElDescriptionsItem>
        </ElDescriptions>

        <ElCard class="mt-16px" shadow="never">
          <template #header>案件日志</template>
          <ElTimeline>
            <ElTimelineItem
              v-for="item in currentCaseDetail?.logs || []"
              :key="item.id"
              :timestamp="formatTime(item.createTime)"
            >
              <div>{{ formatText(item.actionTypeName) }}：{{ formatText(item.actionDesc) }}</div>
              <div class="muted-text">{{ formatText(item.actionDetail) }}</div>
            </ElTimelineItem>
          </ElTimeline>
        </ElCard>

        <ElCard class="mt-16px" shadow="never">
          <template #header>用户申诉</template>
          <ElTable :data="currentCaseDetail?.appeals || []" border>
            <ElTableColumn prop="appealNo" label="申诉编号" min-width="170" />
            <ElTableColumn prop="appealType" label="申诉类型" min-width="120" />
            <ElTableColumn
              prop="appealReason"
              label="申诉原因"
              min-width="220"
              show-overflow-tooltip
            />
            <ElTableColumn prop="appealStatusName" label="状态" min-width="120" />
            <ElTableColumn
              prop="handleResult"
              label="处理结果"
              min-width="220"
              show-overflow-tooltip
            />
            <ElTableColumn label="创建时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </ElTableColumn>
          </ElTable>
        </ElCard>
      </div>
    </ElDrawer>

    <ElDrawer v-model="eventDetailVisible" title="风险事件详情" size="55%">
      <div v-loading="eventDetailLoading">
        <ElDescriptions :column="2" border>
          <ElDescriptionsItem label="事件编号">{{
            formatText(currentEvent?.eventNo)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="事件类型">{{
            formatText(currentEvent?.eventType)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="事件名称">{{
            formatText(currentEvent?.eventName)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="主体">{{
            formatText(currentEvent?.subjectTypeName)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="用户ID">{{
            formatText(currentEvent?.userId)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="跑腿员ID">{{
            formatText(currentEvent?.runnerId)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="订单编号">{{
            formatText(currentEvent?.orderNo)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="设备指纹">{{
            formatText(currentEvent?.deviceFingerprint)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="客户端 IP">{{
            formatText(currentEvent?.clientIp)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="风险等级">{{
            formatText(currentEvent?.riskLevelName)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="风险分">{{
            formatText(currentEvent?.riskScore)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="规则">{{
            formatText(currentEvent?.ruleCode)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="状态">{{
            formatText(currentEvent?.eventStatusName)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="案件ID">{{
            formatText(currentEvent?.caseId)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="发生时间">{{
            formatTime(currentEvent?.occurTime)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="处理时间">{{
            formatTime(currentEvent?.processTime)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="事件内容" :span="2">
            {{ formatText(currentEvent?.eventContent) }}
          </ElDescriptionsItem>
        </ElDescriptions>
        <ElCard class="mt-16px" shadow="never">
          <template #header>证据 JSON</template>
          <pre class="json-block">{{ formatJson(currentEvent?.evidenceJson) }}</pre>
        </ElCard>
      </div>
    </ElDrawer>

    <ElDialog v-model="assignDialogVisible" title="分派风控案件" width="520px">
      <ElForm ref="assignFormRef" :model="assignForm" :rules="assignRules" label-width="120px">
        <ElFormItem label="管理员ID" prop="assignedAdminId">
          <ElInputNumber v-model="assignForm.assignedAdminId" :min="1" controls-position="right" />
        </ElFormItem>
        <ElFormItem label="分派原因" prop="assignReason">
          <ElInput v-model="assignForm.assignReason" type="textarea" :rows="3" />
        </ElFormItem>
        <ElFormItem label="版本号">
          <ElInput :model-value="assignForm.version" disabled />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="assignDialogVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="caseAssignSubmitting" @click="submitAssignCase">
          提交
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog v-model="handleDialogVisible" title="处理风控案件" width="640px">
      <ElForm ref="handleFormRef" :model="handleForm" :rules="handleRules" label-width="130px">
        <ElFormItem label="处理动作" prop="handleAction">
          <ElSelect v-model="handleForm.handleAction">
            <ElOption
              v-for="item in RISK_HANDLE_ACTION_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="处理结果" prop="handleResult">
          <ElInput v-model="handleForm.handleResult" type="textarea" :rows="4" />
        </ElFormItem>
        <ElFormItem label="加入风险名单">
          <ElSwitch v-model="handleForm.addBlacklistFlag" />
        </ElFormItem>
        <ElFormItem v-if="handleForm.addBlacklistFlag" label="名单等级">
          <ElSelect v-model="handleForm.blacklistLevel">
            <ElOption
              v-for="item in RISK_BLACKLIST_LEVEL_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem v-if="handleForm.addBlacklistFlag" label="名单过期时间">
          <ElDatePicker
            v-model="handleForm.blacklistExpireTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="不填表示长期有效"
          />
        </ElFormItem>
        <ElFormItem label="版本号">
          <ElInput :model-value="handleForm.version" disabled />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="handleDialogVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="caseHandleSubmitting" @click="submitHandleCase">
          提交处理
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog v-model="ruleDialogVisible" :title="ruleDialogTitle" width="760px">
      <ElForm ref="ruleFormRef" :model="ruleForm" :rules="ruleRules" label-width="120px">
        <ElFormItem label="规则编码" prop="ruleCode">
          <ElInput v-model="ruleForm.ruleCode" :disabled="ruleDialogMode === 'edit'" />
        </ElFormItem>
        <ElFormItem label="规则名称" prop="ruleName">
          <ElInput v-model="ruleForm.ruleName" />
        </ElFormItem>
        <ElFormItem label="规则分类" prop="ruleCategory">
          <ElSelect v-model="ruleForm.ruleCategory">
            <ElOption
              v-for="item in RISK_RULE_CATEGORY_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="触发事件" prop="triggerEventType">
          <ElSelect v-model="ruleForm.triggerEventType">
            <ElOption
              v-for="item in RISK_TRIGGER_EVENT_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="风险等级" prop="riskLevel">
          <ElSelect v-model="ruleForm.riskLevel">
            <ElOption
              v-for="item in RISK_LEVEL_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="风险分值" prop="riskScore">
          <ElInputNumber
            v-model="ruleForm.riskScore"
            :min="0"
            :max="100"
            controls-position="right"
          />
        </ElFormItem>
        <ElFormItem label="规则状态" prop="ruleStatus">
          <ElSelect v-model="ruleForm.ruleStatus">
            <ElOption
              v-for="item in RISK_RULE_STATUS_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="条件 JSON" prop="conditionJson">
          <ElInput v-model="ruleForm.conditionJson" type="textarea" :rows="5" />
        </ElFormItem>
        <ElFormItem label="动作 JSON" prop="actionJson">
          <ElInput v-model="ruleForm.actionJson" type="textarea" :rows="5" />
        </ElFormItem>
        <ElFormItem label="自动建案" prop="autoCreateCase">
          <ElSelect v-model="ruleForm.autoCreateCase">
            <ElOption
              v-for="item in RISK_AUTO_CREATE_CASE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="案件优先级" prop="casePriority">
          <ElSelect v-model="ruleForm.casePriority">
            <ElOption
              v-for="item in RISK_CASE_PRIORITY_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="备注" prop="remark">
          <ElInput v-model="ruleForm.remark" type="textarea" :rows="3" />
        </ElFormItem>
        <ElFormItem v-if="ruleDialogMode === 'edit'" label="版本号">
          <ElInput :model-value="ruleForm.version" disabled />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="ruleDialogVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="ruleSubmitting" @click="submitRule">保存</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.risk-page {
  padding: 20px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.query-form {
  margin-bottom: 16px;
}

.stat-card {
  margin-bottom: 16px;
  padding: 18px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-bg-color);
}

.stat-label {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.stat-value {
  margin-top: 8px;
  color: var(--el-text-color-primary);
  font-size: 26px;
  font-weight: 700;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.json-block {
  max-height: 420px;
  margin: 0;
  padding: 12px;
  overflow: auto;
  border-radius: 6px;
  background: #f7f8fa;
  color: #323233;
  font-size: 12px;
  white-space: pre-wrap;
}

.muted-text {
  margin-top: 4px;
  color: var(--el-text-color-secondary);
}
</style>
