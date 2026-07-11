<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules, TabsPaneContext } from 'element-plus'
import {
  adjustCredit,
  getReviewDetail,
  handleReviewAppeal,
  listCreditRules,
  pageCreditRecords,
  pageReviewAppeals,
  pageReviews,
  updateCreditRule,
  updateReviewVisibility
} from '@/api/reviewCredit'
import type {
  CreditRecordPageQueryParams,
  CreditRecordVO,
  CreditRuleVO,
  ReviewAppealPageQueryParams,
  ReviewAppealVO,
  ReviewPageQueryParams,
  ReviewPageVO,
  ReviewVO
} from '@/api/reviewCredit/types'
import {
  ANONYMOUS_FLAG_OPTIONS,
  APPEAL_DECISION,
  APPEAL_DECISION_OPTIONS,
  APPEAL_HANDLE_STATUS_OPTIONS,
  APPEAL_REASON_TYPE_OPTIONS,
  APPEAL_STATUS,
  APPEAL_STATUS_OPTIONS,
  CREDIT_CHANGE_TYPE_OPTIONS,
  CREDIT_RULE_STATUS_OPTIONS,
  RATING_OPTIONS,
  REVIEW_MODERATE_VISIBILITY_OPTIONS,
  REVIEW_STATUS_OPTIONS,
  REVIEW_VISIBILITY,
  REVIEW_VISIBILITY_OPTIONS,
  SUBJECT_ROLE_OPTIONS,
  SUBJECT_ROLE_STRICT_OPTIONS,
  canHandleAppeal,
  canModerateReview,
  formatNullableText,
  formatTags,
  getAppealDecisionText,
  getAppealStatusTagType,
  getAppealStatusText,
  getChangeTypeTagType,
  getChangeTypeText,
  getReviewStatusTagType,
  getReviewStatusText,
  getRuleStatusTagType,
  getRuleStatusText,
  getScoreTagType,
  getSignedScoreText,
  getVisibilityTagType,
  getVisibilityText
} from '@/constants/reviewCredit'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const activeTab = ref('rules')

const ruleLoading = ref(false)
const creditRecordLoading = ref(false)
const reviewLoading = ref(false)
const appealLoading = ref(false)
const reviewDetailLoading = ref(false)

const ruleList = ref<CreditRuleVO[]>([])
const creditRecords = ref<CreditRecordVO[]>([])
const creditRecordTotal = ref(0)
const reviews = ref<ReviewPageVO[]>([])
const reviewTotal = ref(0)
const appeals = ref<ReviewAppealVO[]>([])
const appealTotal = ref(0)

const creditRecordTimeRange = ref<[string, string] | []>([])
const reviewTimeRange = ref<[string, string] | []>([])
const appealTimeRange = ref<[string, string] | []>([])

const ruleDialogVisible = ref(false)
const ruleSubmitting = ref(false)
const currentRule = ref<CreditRuleVO | null>(null)
const ruleFormRef = ref<FormInstance>()

const adjustmentDialogVisible = ref(false)
const adjustmentSubmitting = ref(false)
const adjustmentFormRef = ref<FormInstance>()

const reviewDetailVisible = ref(false)
const currentReview = ref<ReviewVO | null>(null)

const visibilityDialogVisible = ref(false)
const visibilitySubmitting = ref(false)
const currentReviewTarget = ref<ReviewPageVO | ReviewVO | null>(null)
const visibilityFormRef = ref<FormInstance>()

const appealDetailVisible = ref(false)
const currentAppeal = ref<ReviewAppealVO | null>(null)

const appealHandleDialogVisible = ref(false)
const appealHandleSubmitting = ref(false)
const appealHandleFormRef = ref<FormInstance>()

const hasRuleQueryPermission = computed(() => hasPermission('credit:rule:query'))
const hasRuleUpdatePermission = computed(() => hasPermission('credit:rule:update'))
const hasCreditRecordQueryPermission = computed(() => hasPermission('credit:record:query'))
const hasCreditAdjustPermission = computed(() => hasPermission('credit:adjust'))
const hasReviewQueryPermission = computed(() => hasPermission('review:query'))
const hasReviewModeratePermission = computed(() => hasPermission('review:moderate'))
const hasAppealQueryPermission = computed(() => hasPermission('review-appeal:query'))
const hasAppealHandlePermission = computed(() => hasPermission('review-appeal:handle'))
const hasAnyPermission = computed(
  () =>
    hasRuleQueryPermission.value ||
    hasCreditRecordQueryPermission.value ||
    hasReviewQueryPermission.value ||
    hasAppealQueryPermission.value
)

const creditRecordQuery = reactive<CreditRecordPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  userId: undefined,
  subjectRole: undefined,
  ruleCode: '',
  changeType: undefined,
  bizType: '',
  bizNo: '',
  beginTime: undefined,
  endTime: undefined
})

const reviewQuery = reactive<ReviewPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  reviewNo: '',
  orderNo: '',
  reviewerId: undefined,
  revieweeId: undefined,
  reviewerRole: undefined,
  revieweeRole: undefined,
  rating: undefined,
  visibility: undefined,
  reviewStatus: undefined,
  anonymousFlag: undefined,
  beginTime: undefined,
  endTime: undefined
})

const appealQuery = reactive<ReviewAppealPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  appealNo: '',
  reviewId: undefined,
  orderNo: '',
  appellantId: undefined,
  appellantRole: undefined,
  reasonType: undefined,
  appealStatus: undefined,
  decision: undefined,
  handlerAdminId: undefined,
  beginTime: undefined,
  endTime: undefined
})

const ruleForm = reactive({
  ruleName: '',
  subjectRole: 0,
  minRating: undefined as number | undefined,
  maxRating: undefined as number | undefined,
  changeScore: 0,
  dailyLimit: undefined as number | undefined,
  ruleStatus: 1,
  remark: ''
})

const adjustmentForm = reactive({
  userId: undefined as number | undefined,
  subjectRole: 1,
  changeScore: 0,
  reason: ''
})

const visibilityForm = reactive({
  visibility: REVIEW_VISIBILITY.ADMIN_HIDDEN as number,
  reason: ''
})

const appealHandleForm = reactive({
  appealStatus: APPEAL_STATUS.APPROVED as number,
  decision: APPEAL_DECISION.HIDE_REVIEW as number,
  creditCorrection: 0 as number,
  handleResult: ''
})

const ruleRules: FormRules = {
  ruleName: [{ max: 128, message: '规则名称最多 128 个字符', trigger: 'blur' }],
  subjectRole: [{ required: true, message: '请选择作用角色', trigger: 'change' }],
  minRating: [{ type: 'number', min: 1, max: 5, message: '最低评分范围为 1-5', trigger: 'blur' }],
  maxRating: [{ type: 'number', min: 1, max: 5, message: '最高评分范围为 1-5', trigger: 'blur' }],
  changeScore: [
    { required: true, message: '请输入信用分变化值', trigger: 'blur' },
    {
      type: 'number',
      min: -100,
      max: 100,
      message: '信用分变化范围为 -100 到 100',
      trigger: 'blur'
    }
  ],
  dailyLimit: [
    { type: 'number', min: 0, max: 999, message: '单日限制范围为 0-999', trigger: 'blur' }
  ],
  ruleStatus: [{ required: true, message: '请选择规则状态', trigger: 'change' }],
  remark: [{ max: 255, message: '备注最多 255 个字符', trigger: 'blur' }]
}

const adjustmentRules: FormRules = {
  userId: [{ required: true, message: '请输入用户ID', trigger: 'blur' }],
  subjectRole: [{ required: true, message: '请选择主体角色', trigger: 'change' }],
  changeScore: [
    { required: true, message: '请输入调整分数', trigger: 'blur' },
    { type: 'number', min: -100, max: 100, message: '调整分数范围为 -100 到 100', trigger: 'blur' }
  ],
  reason: [
    { required: true, message: '请输入调整原因', trigger: 'blur' },
    { max: 500, message: '调整原因最多 500 个字符', trigger: 'blur' }
  ]
}

const visibilityRules: FormRules = {
  visibility: [{ required: true, message: '请选择可见性', trigger: 'change' }],
  reason: [{ max: 500, message: '原因最多 500 个字符', trigger: 'blur' }]
}

const validateAppealHandle = (
  _rule: unknown,
  _value: unknown,
  callback: (error?: Error) => void
) => {
  if (appealHandleForm.appealStatus === APPEAL_STATUS.REJECTED) {
    if (
      appealHandleForm.decision !== APPEAL_DECISION.KEEP_REVIEW ||
      appealHandleForm.creditCorrection !== 0
    ) {
      callback(new Error('驳回申诉时必须维持评价且信用修正为 0'))
      return
    }
  }

  if (
    appealHandleForm.appealStatus === APPEAL_STATUS.APPROVED &&
    appealHandleForm.decision === APPEAL_DECISION.KEEP_REVIEW
  ) {
    callback(new Error('通过申诉时处理决定不能是维持评价'))
    return
  }

  const needCreditCorrection =
    appealHandleForm.decision === APPEAL_DECISION.CREDIT_CORRECTION ||
    appealHandleForm.decision === APPEAL_DECISION.HIDE_AND_CREDIT_CORRECTION

  if (needCreditCorrection && !appealHandleForm.creditCorrection) {
    callback(new Error('选择修正信用时，信用修正分不能为 0'))
    return
  }

  callback()
}

const appealHandleRules: FormRules = {
  appealStatus: [{ required: true, message: '请选择处理状态', trigger: 'change' }],
  decision: [
    { required: true, message: '请选择处理决定', trigger: 'change' },
    { validator: validateAppealHandle, trigger: 'change' }
  ],
  creditCorrection: [
    { type: 'number', min: -100, max: 100, message: '信用修正范围为 -100 到 100', trigger: 'blur' },
    { validator: validateAppealHandle, trigger: 'blur' }
  ],
  handleResult: [
    { required: true, message: '请输入处理结果', trigger: 'blur' },
    { max: 1000, message: '处理结果最多 1000 个字符', trigger: 'blur' }
  ]
}

const formatTime = (value?: string | null) => {
  return value ? formatToDateTime(value) : '-'
}

const formatNameRole = (name?: string, roleText?: string) => {
  const displayName = formatNullableText(name)
  return roleText ? `${displayName} / ${roleText}` : displayName
}

// 统一封装本页写操作 requestId。写接口提交前生成，不在页面展示。
const generateRequestId = (prefix: string) => {
  return `${prefix}-${createRequestId()}`
}

const syncCreditRecordTimeRange = () => {
  if (creditRecordTimeRange.value.length === 2) {
    creditRecordQuery.beginTime = creditRecordTimeRange.value[0]
    creditRecordQuery.endTime = creditRecordTimeRange.value[1]
  } else {
    creditRecordQuery.beginTime = undefined
    creditRecordQuery.endTime = undefined
  }
}

const syncReviewTimeRange = () => {
  if (reviewTimeRange.value.length === 2) {
    reviewQuery.beginTime = reviewTimeRange.value[0]
    reviewQuery.endTime = reviewTimeRange.value[1]
  } else {
    reviewQuery.beginTime = undefined
    reviewQuery.endTime = undefined
  }
}

const syncAppealTimeRange = () => {
  if (appealTimeRange.value.length === 2) {
    appealQuery.beginTime = appealTimeRange.value[0]
    appealQuery.endTime = appealTimeRange.value[1]
  } else {
    appealQuery.beginTime = undefined
    appealQuery.endTime = undefined
  }
}

const loadRules = async () => {
  if (!hasRuleQueryPermission.value) return
  ruleLoading.value = true
  try {
    const res = await listCreditRules()
    ruleList.value = res.data || []
  } finally {
    ruleLoading.value = false
  }
}

const loadCreditRecords = async () => {
  if (!hasCreditRecordQueryPermission.value) return
  syncCreditRecordTimeRange()
  creditRecordLoading.value = true
  try {
    const res = await pageCreditRecords({
      ...creditRecordQuery,
      ruleCode: creditRecordQuery.ruleCode || undefined,
      bizType: creditRecordQuery.bizType || undefined,
      bizNo: creditRecordQuery.bizNo || undefined
    })
    creditRecords.value = res.data?.records || []
    creditRecordTotal.value = res.data?.total || 0
  } finally {
    creditRecordLoading.value = false
  }
}

const loadReviews = async () => {
  if (!hasReviewQueryPermission.value) return
  syncReviewTimeRange()
  reviewLoading.value = true
  try {
    const res = await pageReviews({
      ...reviewQuery,
      reviewNo: reviewQuery.reviewNo || undefined,
      orderNo: reviewQuery.orderNo || undefined
    })
    reviews.value = res.data?.records || []
    reviewTotal.value = res.data?.total || 0
  } finally {
    reviewLoading.value = false
  }
}

const loadAppeals = async () => {
  if (!hasAppealQueryPermission.value) return
  syncAppealTimeRange()
  appealLoading.value = true
  try {
    const res = await pageReviewAppeals({
      ...appealQuery,
      appealNo: appealQuery.appealNo || undefined,
      orderNo: appealQuery.orderNo || undefined
    })
    appeals.value = res.data?.records || []
    appealTotal.value = res.data?.total || 0
  } finally {
    appealLoading.value = false
  }
}

const loadActiveTab = async () => {
  if (activeTab.value === 'rules') await loadRules()
  if (activeTab.value === 'records') await loadCreditRecords()
  if (activeTab.value === 'reviews') await loadReviews()
  if (activeTab.value === 'appeals') await loadAppeals()
}

const handleTabClick = (pane: TabsPaneContext) => {
  activeTab.value = String(pane.paneName)
  loadActiveTab()
}

const resetCreditRecordQuery = () => {
  creditRecordQuery.pageNo = 1
  creditRecordQuery.pageSize = 10
  creditRecordQuery.userId = undefined
  creditRecordQuery.subjectRole = undefined
  creditRecordQuery.ruleCode = ''
  creditRecordQuery.changeType = undefined
  creditRecordQuery.bizType = ''
  creditRecordQuery.bizId = undefined
  creditRecordQuery.bizNo = ''
  creditRecordTimeRange.value = []
  loadCreditRecords()
}

const searchCreditRecords = () => {
  creditRecordQuery.pageNo = 1
  loadCreditRecords()
}

const handleCreditRecordSizeChange = () => {
  creditRecordQuery.pageNo = 1
  loadCreditRecords()
}

const resetReviewQuery = () => {
  reviewQuery.pageNo = 1
  reviewQuery.pageSize = 10
  reviewQuery.reviewNo = ''
  reviewQuery.orderNo = ''
  reviewQuery.orderId = undefined
  reviewQuery.reviewerId = undefined
  reviewQuery.revieweeId = undefined
  reviewQuery.reviewerRole = undefined
  reviewQuery.revieweeRole = undefined
  reviewQuery.rating = undefined
  reviewQuery.visibility = undefined
  reviewQuery.reviewStatus = undefined
  reviewQuery.anonymousFlag = undefined
  reviewTimeRange.value = []
  loadReviews()
}

const searchReviews = () => {
  reviewQuery.pageNo = 1
  loadReviews()
}

const handleReviewSizeChange = () => {
  reviewQuery.pageNo = 1
  loadReviews()
}

const resetAppealQuery = () => {
  appealQuery.pageNo = 1
  appealQuery.pageSize = 10
  appealQuery.appealNo = ''
  appealQuery.reviewId = undefined
  appealQuery.orderNo = ''
  appealQuery.appellantId = undefined
  appealQuery.appellantRole = undefined
  appealQuery.reasonType = undefined
  appealQuery.appealStatus = undefined
  appealQuery.decision = undefined
  appealQuery.handlerAdminId = undefined
  appealTimeRange.value = []
  loadAppeals()
}

const searchAppeals = () => {
  appealQuery.pageNo = 1
  loadAppeals()
}

const handleAppealSizeChange = () => {
  appealQuery.pageNo = 1
  loadAppeals()
}

const openRuleDialog = (row: CreditRuleVO) => {
  currentRule.value = row
  ruleForm.ruleName = row.ruleName || ''
  ruleForm.subjectRole = row.subjectRole ?? 0
  ruleForm.minRating = row.minRating
  ruleForm.maxRating = row.maxRating
  ruleForm.changeScore = row.changeScore ?? 0
  ruleForm.dailyLimit = row.dailyLimit
  ruleForm.ruleStatus = row.ruleStatus ?? 1
  ruleForm.remark = row.remark || ''
  ruleDialogVisible.value = true
}

const resetRuleForm = () => {
  currentRule.value = null
  ruleFormRef.value?.clearValidate()
}

const submitRule = async () => {
  const valid = await ruleFormRef.value?.validate()
  if (!valid || !currentRule.value?.ruleCode) return

  await updateCreditRule(currentRule.value.ruleCode, {
    requestId: generateRequestId('credit-rule'),
    ruleName: ruleForm.ruleName || undefined,
    subjectRole: ruleForm.subjectRole,
    minRating: ruleForm.minRating,
    maxRating: ruleForm.maxRating,
    changeScore: ruleForm.changeScore,
    dailyLimit: ruleForm.dailyLimit,
    ruleStatus: ruleForm.ruleStatus,
    remark: ruleForm.remark || undefined
  })
  ElMessage.success('信用规则保存成功')
  ruleDialogVisible.value = false
  await loadRules()
}

const submitRuleWithLoading = async () => {
  ruleSubmitting.value = true
  try {
    await submitRule()
  } finally {
    ruleSubmitting.value = false
  }
}

const openAdjustmentDialog = () => {
  adjustmentForm.userId = undefined
  adjustmentForm.subjectRole = 1
  adjustmentForm.changeScore = 0
  adjustmentForm.reason = ''
  adjustmentDialogVisible.value = true
}

const resetAdjustmentForm = () => {
  adjustmentFormRef.value?.clearValidate()
}

const submitAdjustment = async () => {
  const valid = await adjustmentFormRef.value?.validate()
  if (!valid || !adjustmentForm.userId) return

  try {
    await ElMessageBox.confirm('人工调整会直接改变用户信用分，并生成信用流水。', '人工调整信用分', {
      confirmButtonText: '确认调整',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (error) {
    return
  }

  adjustmentSubmitting.value = true
  try {
    const res = await adjustCredit({
      requestId: generateRequestId('credit-adjust'),
      userId: adjustmentForm.userId,
      subjectRole: adjustmentForm.subjectRole,
      changeScore: adjustmentForm.changeScore,
      reason: adjustmentForm.reason
    })
    ElMessage.success(res.data?.message || '信用分调整成功')
    adjustmentDialogVisible.value = false
    await loadCreditRecords()
  } finally {
    adjustmentSubmitting.value = false
  }
}

const openReviewDetail = async (row: ReviewPageVO | ReviewVO) => {
  currentReview.value = null
  reviewDetailVisible.value = true
  reviewDetailLoading.value = true
  try {
    const res = await getReviewDetail(row.id)
    currentReview.value = res.data || null
  } finally {
    reviewDetailLoading.value = false
  }
}

const openVisibilityDialog = (row: ReviewPageVO | ReviewVO, visibility: number) => {
  currentReviewTarget.value = row
  visibilityForm.visibility = visibility
  visibilityForm.reason =
    visibility === REVIEW_VISIBILITY.ADMIN_HIDDEN
      ? '评价内容不符合平台展示规则，后台隐藏'
      : '评价已符合平台展示规则，后台恢复可见'
  visibilityDialogVisible.value = true
}

const openCurrentReviewVisibilityDialog = () => {
  if (!currentReview.value) return
  openVisibilityDialog(
    currentReview.value,
    currentReview.value.visibility === REVIEW_VISIBILITY.VISIBLE
      ? REVIEW_VISIBILITY.ADMIN_HIDDEN
      : REVIEW_VISIBILITY.VISIBLE
  )
}

const resetVisibilityForm = () => {
  currentReviewTarget.value = null
  visibilityFormRef.value?.clearValidate()
}

const submitVisibility = async () => {
  const valid = await visibilityFormRef.value?.validate()
  if (!valid || !currentReviewTarget.value?.id) return

  if (visibilityForm.visibility === REVIEW_VISIBILITY.ADMIN_HIDDEN) {
    try {
      await ElMessageBox.confirm('隐藏后普通用户将无法看到该评价，请确认处理原因。', '隐藏评价', {
        confirmButtonText: '确认隐藏',
        cancelButtonText: '取消',
        type: 'warning'
      })
    } catch (error) {
      return
    }
  }

  visibilitySubmitting.value = true
  try {
    const res = await updateReviewVisibility(currentReviewTarget.value.id, {
      requestId: generateRequestId('review-visibility'),
      visibility: visibilityForm.visibility,
      reason: visibilityForm.reason || undefined
    })
    ElMessage.success(res.data?.message || '评价可见性已更新')
    visibilityDialogVisible.value = false
    await loadReviews()
    if (reviewDetailVisible.value && currentReview.value?.id) {
      await openReviewDetail(currentReview.value)
    }
  } finally {
    visibilitySubmitting.value = false
  }
}

const openAppealDetail = (row: ReviewAppealVO) => {
  currentAppeal.value = row
  appealDetailVisible.value = true
}

const openAppealHandleDialog = (row: ReviewAppealVO) => {
  currentAppeal.value = row
  appealHandleForm.appealStatus = APPEAL_STATUS.APPROVED
  appealHandleForm.decision = APPEAL_DECISION.HIDE_REVIEW
  appealHandleForm.creditCorrection = 0
  appealHandleForm.handleResult = ''
  appealHandleDialogVisible.value = true
}

const handleAppealStatusChange = () => {
  if (appealHandleForm.appealStatus === APPEAL_STATUS.REJECTED) {
    appealHandleForm.decision = APPEAL_DECISION.KEEP_REVIEW
    appealHandleForm.creditCorrection = 0
  } else if (appealHandleForm.decision === APPEAL_DECISION.KEEP_REVIEW) {
    appealHandleForm.decision = APPEAL_DECISION.HIDE_REVIEW
  }
  appealHandleFormRef.value?.validateField(['decision', 'creditCorrection'])
}

const handleAppealDecisionChange = () => {
  if (appealHandleForm.decision === APPEAL_DECISION.KEEP_REVIEW) {
    appealHandleForm.creditCorrection = 0
  }
  appealHandleFormRef.value?.validateField(['decision', 'creditCorrection'])
}

const resetAppealHandleForm = () => {
  appealHandleFormRef.value?.clearValidate()
}

const submitAppealHandle = async () => {
  const valid = await appealHandleFormRef.value?.validate()
  if (!valid || !currentAppeal.value?.id) return

  try {
    await ElMessageBox.confirm(
      '处理申诉后会同步影响评价状态，并可能产生信用修正流水。',
      '处理评价申诉',
      {
        confirmButtonText: '确认处理',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch (error) {
    return
  }

  appealHandleSubmitting.value = true
  try {
    await handleReviewAppeal(currentAppeal.value.id, {
      requestId: generateRequestId('review-appeal'),
      appealStatus: appealHandleForm.appealStatus,
      decision: appealHandleForm.decision,
      creditCorrection: appealHandleForm.creditCorrection,
      handleResult: appealHandleForm.handleResult
    })
    ElMessage.success('申诉处理成功')
    appealHandleDialogVisible.value = false
    await Promise.all([loadAppeals(), loadReviews(), loadCreditRecords()])
  } finally {
    appealHandleSubmitting.value = false
  }
}

const setInitialTab = () => {
  if (hasRuleQueryPermission.value) activeTab.value = 'rules'
  else if (hasCreditRecordQueryPermission.value) activeTab.value = 'records'
  else if (hasReviewQueryPermission.value) activeTab.value = 'reviews'
  else if (hasAppealQueryPermission.value) activeTab.value = 'appeals'
}

onMounted(() => {
  setInitialTab()
  loadActiveTab()
})
</script>

<template>
  <div class="review-credit-page">
    <ElCard shadow="never">
      <template #header>
        <div class="card-header">
          <div>
            <div class="card-title">评价与信用管理</div>
            <div class="card-subtitle">管理信用规则、信用流水、评价内容和评价申诉</div>
          </div>
        </div>
      </template>

      <ElTabs v-if="hasAnyPermission" v-model="activeTab" @tab-click="handleTabClick">
        <ElTabPane v-if="hasRuleQueryPermission" label="信用规则" name="rules">
          <ElTable v-loading="ruleLoading" :data="ruleList" border row-key="id">
            <ElTableColumn prop="ruleCode" label="规则编码" min-width="180" fixed="left" />
            <ElTableColumn prop="ruleName" label="规则名称" min-width="160" />
            <ElTableColumn prop="sceneText" label="场景" width="130">
              <template #default="{ row }">{{
                formatNullableText(row.sceneText || row.scene)
              }}</template>
            </ElTableColumn>
            <ElTableColumn prop="subjectRoleText" label="作用角色" width="110">
              <template #default="{ row }">
                {{ formatNullableText(row.subjectRoleText || row.subjectRole) }}
              </template>
            </ElTableColumn>
            <ElTableColumn label="评分范围" width="110">
              <template #default="{ row }">
                {{ formatNullableText(row.minRating) }} - {{ formatNullableText(row.maxRating) }}
              </template>
            </ElTableColumn>
            <ElTableColumn prop="changeScore" label="信用变化" width="110">
              <template #default="{ row }">
                <ElTag :type="getScoreTagType(row.changeScore)">
                  {{ getSignedScoreText(row.changeScore) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="dailyLimit" label="单日限制" width="100">
              <template #default="{ row }">{{ formatNullableText(row.dailyLimit) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="ruleStatus" label="规则状态" width="110">
              <template #default="{ row }">
                <ElTag :type="getRuleStatusTagType(row.ruleStatus)">
                  {{ getRuleStatusText(row.ruleStatus, row.ruleStatusText) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="remark" label="备注" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ formatNullableText(row.remark) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="updateTime" label="更新时间" width="180">
              <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
            </ElTableColumn>
            <ElTableColumn v-if="hasRuleUpdatePermission" label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <ElButton link type="primary" @click="openRuleDialog(row)">修改规则</ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
        </ElTabPane>

        <ElTabPane v-if="hasCreditRecordQueryPermission" label="信用流水" name="records">
          <ElCard shadow="never" class="query-card">
            <ElForm :model="creditRecordQuery" label-width="90px">
              <ElRow :gutter="16">
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="用户ID">
                    <ElInputNumber
                      v-model="creditRecordQuery.userId"
                      :min="1"
                      :controls="false"
                      class="w-[100%]"
                      placeholder="请输入用户ID"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="主体角色">
                    <ElSelect
                      v-model="creditRecordQuery.subjectRole"
                      clearable
                      placeholder="请选择角色"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in SUBJECT_ROLE_STRICT_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="规则编码">
                    <ElInput
                      v-model="creditRecordQuery.ruleCode"
                      clearable
                      placeholder="请输入规则编码"
                      @keyup.enter="searchCreditRecords"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="变更类型">
                    <ElSelect
                      v-model="creditRecordQuery.changeType"
                      clearable
                      placeholder="请选择类型"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in CREDIT_CHANGE_TYPE_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="业务类型">
                    <ElInput v-model="creditRecordQuery.bizType" clearable placeholder="如 ORDER" />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="业务编号">
                    <ElInput
                      v-model="creditRecordQuery.bizNo"
                      clearable
                      placeholder="请输入业务编号"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="24" :md="16" :lg="12">
                  <ElFormItem label="创建时间">
                    <ElDatePicker
                      v-model="creditRecordTimeRange"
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
                    <ElButton
                      type="primary"
                      :loading="creditRecordLoading"
                      @click="searchCreditRecords"
                    >
                      查询
                    </ElButton>
                    <ElButton @click="resetCreditRecordQuery">重置</ElButton>
                    <ElButton
                      v-if="hasCreditAdjustPermission"
                      type="warning"
                      @click="openAdjustmentDialog"
                    >
                      人工调整信用分
                    </ElButton>
                  </ElFormItem>
                </ElCol>
              </ElRow>
            </ElForm>
          </ElCard>

          <ElTable v-loading="creditRecordLoading" :data="creditRecords" border row-key="id">
            <ElTableColumn prop="recordNo" label="流水编号" min-width="180" fixed="left" />
            <ElTableColumn prop="userId" label="用户ID" width="110" />
            <ElTableColumn prop="subjectRoleText" label="角色" width="100" />
            <ElTableColumn prop="ruleCode" label="规则编码" min-width="160">
              <template #default="{ row }">{{ formatNullableText(row.ruleCode) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="changeType" label="变更类型" width="120">
              <template #default="{ row }">
                <ElTag :type="getChangeTypeTagType(row.changeType)">
                  {{ getChangeTypeText(row.changeType, row.changeTypeText) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="changeScore" label="变化分" width="100">
              <template #default="{ row }">
                <ElTag :type="getScoreTagType(row.changeScore)">
                  {{ getSignedScoreText(row.changeScore) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="beforeScore" label="变更前" width="100" />
            <ElTableColumn prop="afterScore" label="变更后" width="100" />
            <ElTableColumn prop="bizType" label="业务类型" width="120" />
            <ElTableColumn prop="bizNo" label="业务编号" min-width="160" show-overflow-tooltip />
            <ElTableColumn prop="reason" label="原因" min-width="180" show-overflow-tooltip />
            <ElTableColumn prop="operatorTypeText" label="操作方" width="120" />
            <ElTableColumn prop="operatorId" label="操作人ID" width="110" />
            <ElTableColumn prop="createTime" label="创建时间" width="180">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </ElTableColumn>
          </ElTable>
          <div class="pagination-wrapper">
            <ElPagination
              v-model:current-page="creditRecordQuery.pageNo"
              v-model:page-size="creditRecordQuery.pageSize"
              :total="creditRecordTotal"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="handleCreditRecordSizeChange"
              @current-change="loadCreditRecords"
            />
          </div>
        </ElTabPane>

        <ElTabPane v-if="hasReviewQueryPermission" label="评价管理" name="reviews">
          <ElCard shadow="never" class="query-card">
            <ElForm :model="reviewQuery" label-width="90px">
              <ElRow :gutter="16">
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="评价编号">
                    <ElInput
                      v-model="reviewQuery.reviewNo"
                      clearable
                      placeholder="请输入评价编号"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="订单编号">
                    <ElInput v-model="reviewQuery.orderNo" clearable placeholder="请输入订单编号" />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="评价人ID">
                    <ElInputNumber
                      v-model="reviewQuery.reviewerId"
                      :min="1"
                      :controls="false"
                      class="w-[100%]"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="被评价ID">
                    <ElInputNumber
                      v-model="reviewQuery.revieweeId"
                      :min="1"
                      :controls="false"
                      class="w-[100%]"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="评价人角色">
                    <ElSelect
                      v-model="reviewQuery.reviewerRole"
                      clearable
                      placeholder="请选择"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in SUBJECT_ROLE_STRICT_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="被评价角色">
                    <ElSelect
                      v-model="reviewQuery.revieweeRole"
                      clearable
                      placeholder="请选择"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in SUBJECT_ROLE_STRICT_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="评分">
                    <ElSelect
                      v-model="reviewQuery.rating"
                      clearable
                      placeholder="请选择"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in RATING_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="可见性">
                    <ElSelect
                      v-model="reviewQuery.visibility"
                      clearable
                      placeholder="请选择"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in REVIEW_VISIBILITY_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="评价状态">
                    <ElSelect
                      v-model="reviewQuery.reviewStatus"
                      clearable
                      placeholder="请选择"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in REVIEW_STATUS_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="匿名">
                    <ElSelect
                      v-model="reviewQuery.anonymousFlag"
                      clearable
                      placeholder="请选择"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in ANONYMOUS_FLAG_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="24" :md="16" :lg="12">
                  <ElFormItem label="创建时间">
                    <ElDatePicker
                      v-model="reviewTimeRange"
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
                    <ElButton type="primary" :loading="reviewLoading" @click="searchReviews">
                      查询
                    </ElButton>
                    <ElButton @click="resetReviewQuery">重置</ElButton>
                  </ElFormItem>
                </ElCol>
              </ElRow>
            </ElForm>
          </ElCard>

          <ElTable v-loading="reviewLoading" :data="reviews" border row-key="id">
            <ElTableColumn prop="reviewNo" label="评价编号" min-width="180" fixed="left" />
            <ElTableColumn prop="orderNo" label="订单编号" min-width="160" />
            <ElTableColumn label="评价人" min-width="160">
              <template #default="{ row }">
                {{ formatNameRole(row.reviewerName, row.reviewerRoleText) }}
              </template>
            </ElTableColumn>
            <ElTableColumn label="被评价人" min-width="160">
              <template #default="{ row }">
                {{ formatNameRole(row.revieweeName, row.revieweeRoleText) }}
              </template>
            </ElTableColumn>
            <ElTableColumn prop="rating" label="评分" width="90">
              <template #default="{ row }">
                <ElRate :model-value="row.rating || 0" disabled />
              </template>
            </ElTableColumn>
            <ElTableColumn prop="content" label="内容" min-width="200" show-overflow-tooltip />
            <ElTableColumn prop="tags" label="标签" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ formatTags(row.tags) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="anonymousFlag" label="匿名" width="80">
              <template #default="{ row }">{{ row.anonymousFlag === 1 ? '是' : '否' }}</template>
            </ElTableColumn>
            <ElTableColumn prop="visibility" label="可见性" width="120">
              <template #default="{ row }">
                <ElTag :type="getVisibilityTagType(row.visibility)">
                  {{ getVisibilityText(row.visibility, row.visibilityText) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="reviewStatus" label="状态" width="130">
              <template #default="{ row }">
                <ElTag :type="getReviewStatusTagType(row.reviewStatus)">
                  {{ getReviewStatusText(row.reviewStatus, row.reviewStatusText) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="creditImpact" label="信用影响" width="100">
              <template #default="{ row }">
                <ElTag :type="getScoreTagType(row.creditImpact)">
                  {{ getSignedScoreText(row.creditImpact) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="createTime" label="创建时间" width="180">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </ElTableColumn>
            <ElTableColumn label="操作" width="190" fixed="right">
              <template #default="{ row }">
                <ElButton link type="primary" @click="openReviewDetail(row)">详情</ElButton>
                <ElButton
                  v-if="hasReviewModeratePermission && row.visibility === REVIEW_VISIBILITY.VISIBLE"
                  link
                  type="warning"
                  @click="openVisibilityDialog(row, REVIEW_VISIBILITY.ADMIN_HIDDEN)"
                >
                  隐藏
                </ElButton>
                <ElButton
                  v-if="
                    hasReviewModeratePermission && row.visibility === REVIEW_VISIBILITY.ADMIN_HIDDEN
                  "
                  link
                  type="success"
                  @click="openVisibilityDialog(row, REVIEW_VISIBILITY.VISIBLE)"
                >
                  恢复
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
          <div class="pagination-wrapper">
            <ElPagination
              v-model:current-page="reviewQuery.pageNo"
              v-model:page-size="reviewQuery.pageSize"
              :total="reviewTotal"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="handleReviewSizeChange"
              @current-change="loadReviews"
            />
          </div>
        </ElTabPane>

        <ElTabPane v-if="hasAppealQueryPermission" label="申诉处理" name="appeals">
          <ElCard shadow="never" class="query-card">
            <ElForm :model="appealQuery" label-width="90px">
              <ElRow :gutter="16">
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="申诉编号">
                    <ElInput
                      v-model="appealQuery.appealNo"
                      clearable
                      placeholder="请输入申诉编号"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="评价ID">
                    <ElInputNumber
                      v-model="appealQuery.reviewId"
                      :min="1"
                      :controls="false"
                      class="w-[100%]"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="订单编号">
                    <ElInput v-model="appealQuery.orderNo" clearable placeholder="请输入订单编号" />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="申诉人ID">
                    <ElInputNumber
                      v-model="appealQuery.appellantId"
                      :min="1"
                      :controls="false"
                      class="w-[100%]"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="申诉角色">
                    <ElSelect
                      v-model="appealQuery.appellantRole"
                      clearable
                      placeholder="请选择"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in SUBJECT_ROLE_STRICT_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="原因类型">
                    <ElSelect
                      v-model="appealQuery.reasonType"
                      clearable
                      placeholder="请选择"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in APPEAL_REASON_TYPE_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="申诉状态">
                    <ElSelect
                      v-model="appealQuery.appealStatus"
                      clearable
                      placeholder="请选择"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in APPEAL_STATUS_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="处理决定">
                    <ElSelect
                      v-model="appealQuery.decision"
                      clearable
                      placeholder="请选择"
                      class="w-[100%]"
                    >
                      <ElOption
                        v-for="item in APPEAL_DECISION_OPTIONS"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                      />
                    </ElSelect>
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="12" :md="8" :lg="6">
                  <ElFormItem label="处理人ID">
                    <ElInputNumber
                      v-model="appealQuery.handlerAdminId"
                      :min="1"
                      :controls="false"
                      class="w-[100%]"
                    />
                  </ElFormItem>
                </ElCol>
                <ElCol :xs="24" :sm="24" :md="16" :lg="12">
                  <ElFormItem label="创建时间">
                    <ElDatePicker
                      v-model="appealTimeRange"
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
                    <ElButton type="primary" :loading="appealLoading" @click="searchAppeals">
                      查询
                    </ElButton>
                    <ElButton @click="resetAppealQuery">重置</ElButton>
                  </ElFormItem>
                </ElCol>
              </ElRow>
            </ElForm>
          </ElCard>

          <ElTable v-loading="appealLoading" :data="appeals" border row-key="id">
            <ElTableColumn prop="appealNo" label="申诉编号" min-width="180" fixed="left" />
            <ElTableColumn prop="orderNo" label="订单编号" min-width="160" />
            <ElTableColumn label="申诉人" min-width="160">
              <template #default="{ row }">
                {{ formatNameRole(row.appellantName, row.appellantRoleText) }}
              </template>
            </ElTableColumn>
            <ElTableColumn prop="reasonTypeText" label="原因类型" width="120" />
            <ElTableColumn prop="reason" label="申诉原因" min-width="180" show-overflow-tooltip />
            <ElTableColumn prop="appealStatus" label="状态" width="110">
              <template #default="{ row }">
                <ElTag :type="getAppealStatusTagType(row.appealStatus)">
                  {{ getAppealStatusText(row.appealStatus, row.appealStatusText) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="decisionText" label="决定" width="140">
              <template #default="{ row }">
                {{ getAppealDecisionText(row.decision, row.decisionText) }}
              </template>
            </ElTableColumn>
            <ElTableColumn prop="creditCorrection" label="信用修正" width="110">
              <template #default="{ row }">
                <ElTag :type="getScoreTagType(row.creditCorrection)">
                  {{ getSignedScoreText(row.creditCorrection) }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn prop="handlerAdminName" label="处理人" width="120">
              <template #default="{ row }">{{ formatNullableText(row.handlerAdminName) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="handleTime" label="处理时间" width="180">
              <template #default="{ row }">{{ formatTime(row.handleTime) }}</template>
            </ElTableColumn>
            <ElTableColumn prop="createTime" label="创建时间" width="180">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </ElTableColumn>
            <ElTableColumn label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <ElButton link type="primary" @click="openAppealDetail(row)">详情</ElButton>
                <ElButton
                  v-if="hasAppealHandlePermission && canHandleAppeal(row.appealStatus)"
                  link
                  type="warning"
                  @click="openAppealHandleDialog(row)"
                >
                  处理
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
          <div class="pagination-wrapper">
            <ElPagination
              v-model:current-page="appealQuery.pageNo"
              v-model:page-size="appealQuery.pageSize"
              :total="appealTotal"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="handleAppealSizeChange"
              @current-change="loadAppeals"
            />
          </div>
        </ElTabPane>
      </ElTabs>

      <ElResult
        v-else
        icon="warning"
        title="无评价与信用管理权限"
        sub-title="请联系管理员开通权限"
      />
    </ElCard>

    <ElDialog
      v-model="ruleDialogVisible"
      title="修改信用规则"
      width="620px"
      destroy-on-close
      @closed="resetRuleForm"
    >
      <ElForm ref="ruleFormRef" :model="ruleForm" :rules="ruleRules" label-width="110px">
        <ElFormItem label="规则编码">{{ formatNullableText(currentRule?.ruleCode) }}</ElFormItem>
        <ElFormItem label="规则名称" prop="ruleName">
          <ElInput v-model="ruleForm.ruleName" maxlength="128" clearable />
        </ElFormItem>
        <ElFormItem label="作用角色" prop="subjectRole">
          <ElSelect v-model="ruleForm.subjectRole" class="w-[100%]">
            <ElOption
              v-for="item in SUBJECT_ROLE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="评分范围">
          <ElInputNumber v-model="ruleForm.minRating" :min="1" :max="5" placeholder="最低评分" />
          <span class="range-separator">至</span>
          <ElInputNumber v-model="ruleForm.maxRating" :min="1" :max="5" placeholder="最高评分" />
        </ElFormItem>
        <ElFormItem label="信用变化" prop="changeScore">
          <ElInputNumber v-model="ruleForm.changeScore" :min="-100" :max="100" class="w-[100%]" />
        </ElFormItem>
        <ElFormItem label="单日限制" prop="dailyLimit">
          <ElInputNumber
            v-model="ruleForm.dailyLimit"
            :min="0"
            :max="999"
            class="w-[100%]"
            placeholder="为空表示不限制"
          />
        </ElFormItem>
        <ElFormItem label="规则状态" prop="ruleStatus">
          <ElSelect v-model="ruleForm.ruleStatus" class="w-[100%]">
            <ElOption
              v-for="item in CREDIT_RULE_STATUS_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="备注" prop="remark">
          <ElInput
            v-model="ruleForm.remark"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="ruleSubmitting" @click="ruleDialogVisible = false">取消</ElButton>
        <ElButton
          type="primary"
          :loading="ruleSubmitting"
          :disabled="ruleSubmitting"
          @click="submitRuleWithLoading"
        >
          保存
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog
      v-model="adjustmentDialogVisible"
      title="人工调整信用分"
      width="560px"
      destroy-on-close
      @closed="resetAdjustmentForm"
    >
      <ElForm
        ref="adjustmentFormRef"
        :model="adjustmentForm"
        :rules="adjustmentRules"
        label-width="100px"
      >
        <ElFormItem label="用户ID" prop="userId">
          <ElInputNumber
            v-model="adjustmentForm.userId"
            :min="1"
            :controls="false"
            class="w-[100%]"
          />
        </ElFormItem>
        <ElFormItem label="主体角色" prop="subjectRole">
          <ElSelect v-model="adjustmentForm.subjectRole" class="w-[100%]">
            <ElOption
              v-for="item in SUBJECT_ROLE_STRICT_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="调整分数" prop="changeScore">
          <ElInputNumber
            v-model="adjustmentForm.changeScore"
            :min="-100"
            :max="100"
            class="w-[100%]"
          />
        </ElFormItem>
        <ElFormItem label="调整原因" prop="reason">
          <ElInput
            v-model="adjustmentForm.reason"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="adjustmentSubmitting" @click="adjustmentDialogVisible = false"
          >取消</ElButton
        >
        <ElButton
          type="warning"
          :loading="adjustmentSubmitting"
          :disabled="adjustmentSubmitting"
          @click="submitAdjustment"
        >
          确认调整
        </ElButton>
      </template>
    </ElDialog>

    <ElDrawer v-model="reviewDetailVisible" title="评价详情" size="820px" destroy-on-close>
      <div v-loading="reviewDetailLoading" class="detail-wrap">
        <ElEmpty v-if="!currentReview && !reviewDetailLoading" description="暂无评价详情" />
        <template v-if="currentReview">
          <ElDescriptions title="基础信息" :column="2" border>
            <ElDescriptionsItem label="评价编号">{{
              formatNullableText(currentReview.reviewNo)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="订单编号">{{
              formatNullableText(currentReview.orderNo)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="评价人">
              {{ formatNameRole(currentReview.reviewerName, currentReview.reviewerRoleText) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="被评价人">
              {{ formatNameRole(currentReview.revieweeName, currentReview.revieweeRoleText) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="评分">
              <ElRate :model-value="currentReview.rating || 0" disabled />
            </ElDescriptionsItem>
            <ElDescriptionsItem label="信用影响">
              <ElTag :type="getScoreTagType(currentReview.creditImpact)">
                {{ getSignedScoreText(currentReview.creditImpact) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="可见性">
              <ElTag :type="getVisibilityTagType(currentReview.visibility)">
                {{ getVisibilityText(currentReview.visibility, currentReview.visibilityText) }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="评价状态">
              <ElTag :type="getReviewStatusTagType(currentReview.reviewStatus)">
                {{
                  getReviewStatusText(currentReview.reviewStatus, currentReview.reviewStatusText)
                }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem label="匿名">{{
              currentReview.anonymous ? '是' : '否'
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="版本">{{ currentReview.version ?? '-' }}</ElDescriptionsItem>
            <ElDescriptionsItem label="内容" :span="2">
              {{ formatNullableText(currentReview.content) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="标签" :span="2">{{
              formatTags(currentReview.tags)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="可编辑至">{{
              formatTime(currentReview.editableUntil)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="申诉截止">{{
              formatTime(currentReview.appealDeadline)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="创建时间">{{
              formatTime(currentReview.createTime)
            }}</ElDescriptionsItem>
            <ElDescriptionsItem label="更新时间">{{
              formatTime(currentReview.updateTime)
            }}</ElDescriptionsItem>
          </ElDescriptions>

          <ElCard shadow="never" class="section-block">
            <template #header><span>证据列表</span></template>
            <ElEmpty v-if="!currentReview.evidences?.length" description="暂无证据" />
            <div v-else class="evidence-list">
              <div v-for="item in currentReview.evidences" :key="item.id" class="evidence-item">
                <ElImage
                  v-if="item.fileUrl"
                  :src="item.fileUrl"
                  :preview-src-list="[item.fileUrl]"
                  fit="cover"
                  class="evidence-image"
                />
                <div class="evidence-meta">
                  <div>{{ formatNullableText(item.fileName || item.fileId) }}</div>
                  <div class="muted">
                    {{ formatNullableText(item.evidenceTypeText || item.evidenceType) }} /
                    {{ formatTime(item.createTime) }}
                  </div>
                </div>
              </div>
            </div>
          </ElCard>
        </template>
      </div>
      <template #footer>
        <div class="drawer-footer">
          <ElButton @click="reviewDetailVisible = false">关闭</ElButton>
          <ElButton
            v-if="
              currentReview &&
              hasReviewModeratePermission &&
              canModerateReview(currentReview.visibility)
            "
            type="warning"
            @click="openCurrentReviewVisibilityDialog"
          >
            {{ currentReview.visibility === REVIEW_VISIBILITY.VISIBLE ? '隐藏评价' : '恢复评价' }}
          </ElButton>
        </div>
      </template>
    </ElDrawer>

    <ElDialog
      v-model="visibilityDialogVisible"
      title="修改评价可见性"
      width="540px"
      destroy-on-close
      @closed="resetVisibilityForm"
    >
      <ElForm
        ref="visibilityFormRef"
        :model="visibilityForm"
        :rules="visibilityRules"
        label-width="90px"
      >
        <ElFormItem label="评价编号">{{
          formatNullableText(currentReviewTarget?.reviewNo)
        }}</ElFormItem>
        <ElFormItem label="可见性" prop="visibility">
          <ElSelect v-model="visibilityForm.visibility" class="w-[100%]">
            <ElOption
              v-for="item in REVIEW_MODERATE_VISIBILITY_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="原因" prop="reason">
          <ElInput
            v-model="visibilityForm.reason"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="visibilitySubmitting" @click="visibilityDialogVisible = false"
          >取消</ElButton
        >
        <ElButton
          type="primary"
          :loading="visibilitySubmitting"
          :disabled="visibilitySubmitting"
          @click="submitVisibility"
        >
          保存
        </ElButton>
      </template>
    </ElDialog>

    <ElDrawer v-model="appealDetailVisible" title="申诉详情" size="820px" destroy-on-close>
      <template v-if="currentAppeal">
        <ElDescriptions title="申诉信息" :column="2" border>
          <ElDescriptionsItem label="申诉编号">{{
            formatNullableText(currentAppeal.appealNo)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="订单编号">{{
            formatNullableText(currentAppeal.orderNo)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="申诉人">
            {{ formatNameRole(currentAppeal.appellantName, currentAppeal.appellantRoleText) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="原因类型">
            {{ formatNullableText(currentAppeal.reasonTypeText || currentAppeal.reasonType) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="申诉状态">
            <ElTag :type="getAppealStatusTagType(currentAppeal.appealStatus)">
              {{ getAppealStatusText(currentAppeal.appealStatus, currentAppeal.appealStatusText) }}
            </ElTag>
          </ElDescriptionsItem>
          <ElDescriptionsItem label="处理决定">
            {{ getAppealDecisionText(currentAppeal.decision, currentAppeal.decisionText) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="信用修正">
            <ElTag :type="getScoreTagType(currentAppeal.creditCorrection)">
              {{ getSignedScoreText(currentAppeal.creditCorrection) }}
            </ElTag>
          </ElDescriptionsItem>
          <ElDescriptionsItem label="处理人">
            {{ formatNullableText(currentAppeal.handlerAdminName || currentAppeal.handlerAdminId) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="申诉原因" :span="2">
            {{ formatNullableText(currentAppeal.reason) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="处理结果" :span="2">
            {{ formatNullableText(currentAppeal.handleResult) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="处理时间">{{
            formatTime(currentAppeal.handleTime)
          }}</ElDescriptionsItem>
          <ElDescriptionsItem label="创建时间">{{
            formatTime(currentAppeal.createTime)
          }}</ElDescriptionsItem>
        </ElDescriptions>

        <ElDescriptions
          v-if="currentAppeal.review"
          title="关联评价"
          :column="2"
          border
          class="section-block"
        >
          <ElDescriptionsItem label="评价编号">
            {{ formatNullableText(currentAppeal.review.reviewNo) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="评分">
            <ElRate :model-value="currentAppeal.review.rating || 0" disabled />
          </ElDescriptionsItem>
          <ElDescriptionsItem label="评价人">
            {{
              formatNameRole(
                currentAppeal.review.reviewerName,
                currentAppeal.review.reviewerRoleText
              )
            }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="被评价人">
            {{
              formatNameRole(
                currentAppeal.review.revieweeName,
                currentAppeal.review.revieweeRoleText
              )
            }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="内容" :span="2">
            {{ formatNullableText(currentAppeal.review.content) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="标签" :span="2">
            {{ formatTags(currentAppeal.review.tags) }}
          </ElDescriptionsItem>
        </ElDescriptions>
      </template>
      <template #footer>
        <div class="drawer-footer">
          <ElButton @click="appealDetailVisible = false">关闭</ElButton>
          <ElButton
            v-if="
              currentAppeal &&
              hasAppealHandlePermission &&
              canHandleAppeal(currentAppeal.appealStatus)
            "
            type="warning"
            @click="openAppealHandleDialog(currentAppeal)"
          >
            处理申诉
          </ElButton>
        </div>
      </template>
    </ElDrawer>

    <ElDialog
      v-model="appealHandleDialogVisible"
      title="处理评价申诉"
      width="620px"
      destroy-on-close
      @closed="resetAppealHandleForm"
    >
      <ElForm
        ref="appealHandleFormRef"
        :model="appealHandleForm"
        :rules="appealHandleRules"
        label-width="110px"
      >
        <ElFormItem label="申诉编号">{{ formatNullableText(currentAppeal?.appealNo) }}</ElFormItem>
        <ElFormItem label="处理状态" prop="appealStatus">
          <ElSelect
            v-model="appealHandleForm.appealStatus"
            class="w-[100%]"
            @change="handleAppealStatusChange"
          >
            <ElOption
              v-for="item in APPEAL_HANDLE_STATUS_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="处理决定" prop="decision">
          <ElSelect
            v-model="appealHandleForm.decision"
            class="w-[100%]"
            @change="handleAppealDecisionChange"
          >
            <ElOption
              v-for="item in APPEAL_DECISION_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="信用修正" prop="creditCorrection">
          <ElInputNumber
            v-model="appealHandleForm.creditCorrection"
            :min="-100"
            :max="100"
            class="w-[100%]"
          />
        </ElFormItem>
        <ElFormItem label="处理结果" prop="handleResult">
          <ElInput
            v-model="appealHandleForm.handleResult"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton :disabled="appealHandleSubmitting" @click="appealHandleDialogVisible = false">
          取消
        </ElButton>
        <ElButton
          type="warning"
          :loading="appealHandleSubmitting"
          :disabled="appealHandleSubmitting"
          @click="submitAppealHandle"
        >
          确认处理
        </ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.review-credit-page {
  padding: 16px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.card-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.card-subtitle {
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.query-card {
  margin-bottom: 16px;
}

.pagination-wrapper {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}

.range-separator {
  margin: 0 8px;
  color: var(--el-text-color-secondary);
}

.detail-wrap {
  min-height: 240px;
}

.section-block {
  margin-top: 16px;
}

.evidence-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 12px;
}

.evidence-item {
  display: flex;
  gap: 12px;
  padding: 12px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
}

.evidence-image {
  width: 72px;
  height: 72px;
  border-radius: 6px;
  flex: none;
}

.evidence-meta {
  min-width: 0;
  line-height: 1.6;
}

.muted {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
