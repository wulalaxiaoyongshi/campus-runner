<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  getAdminRunnerApplicationDetailApi,
  getAdminRunnerApplicationPageApi
} from '@/api/adminRunnerApplication'
import type {
  AdminRunnerApplicationDetailVO,
  AdminRunnerApplicationPageQueryParams,
  AdminRunnerApplicationPageVO
} from '@/api/adminRunnerApplication/types'
import { getCampusListApi, getSchoolListApi } from '@/api/adminOrganization'
import type { CampusVO, SchoolVO } from '@/api/adminOrganization/types'
import { previewAdminFileApi } from '@/api/adminFile'
import {
  RUNNER_APPLICATION_AUDIT_STATUS_OPTIONS,
  getAuditStatusTagType,
  getOptionLabel
} from '@/constants/adminRunner'
import { hasPermission } from '@/utils/permission'
import ApplicationDetailDialog from './components/ApplicationDetailDialog.vue'
import ApplicationApproveDialog from './components/ApplicationApproveDialog.vue'
import ApplicationRejectDialog from './components/ApplicationRejectDialog.vue'

const loading = ref(false)
const detailLoading = ref(false)

const tableData = ref<AdminRunnerApplicationPageVO[]>([])
const total = ref(0)

const schoolList = ref<SchoolVO[]>([])
const campusList = ref<CampusVO[]>([])

const detailVisible = ref(false)
const approveDialogVisible = ref(false)
const rejectDialogVisible = ref(false)

const currentDetail = ref<AdminRunnerApplicationDetailVO | null>(null)
const currentApplication = ref<
  AdminRunnerApplicationPageVO | AdminRunnerApplicationDetailVO | null
>(null)

const queryParams = reactive<AdminRunnerApplicationPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  applicationNo: '',
  userId: undefined,
  realName: '',
  phone: '',
  studentNo: '',
  auditStatus: undefined,
  beginTime: undefined,
  endTime: undefined
})

const schoolMap = computed(() => {
  const map = new Map<number, string>()

  schoolList.value.forEach((item) => {
    map.set(item.schoolId, item.schoolName)
  })

  return map
})

const campusMap = computed(() => {
  const map = new Map<number, string>()

  campusList.value.forEach((item) => {
    map.set(item.campusId, item.campusName)
  })

  return map
})

const filteredCampusList = computed(() => {
  if (!queryParams.schoolId) {
    return campusList.value
  }

  return campusList.value.filter((item) => item.schoolId === queryParams.schoolId)
})

const loadOrganizationOptions = async () => {
  const tasks: Promise<void>[] = []

  if (hasPermission('school:list')) {
    tasks.push(
      getSchoolListApi().then((res) => {
        schoolList.value = res.data || []
      })
    )
  }

  if (hasPermission('campus:list')) {
    tasks.push(
      getCampusListApi().then((res) => {
        campusList.value = res.data || []
      })
    )
  }

  await Promise.all(tasks)
}

const loadApplicationPage = async () => {
  if (!hasPermission('runner-application:list')) {
    ElMessage.error('无跑腿员申请列表权限')
    return
  }

  loading.value = true

  try {
    const res = await getAdminRunnerApplicationPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      applicationNo: queryParams.applicationNo,
      userId: queryParams.userId,
      realName: queryParams.realName,
      phone: queryParams.phone,
      studentNo: queryParams.studentNo,
      auditStatus: queryParams.auditStatus,
      beginTime: queryParams.beginTime,
      endTime: queryParams.endTime
    })

    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadApplicationPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.applicationNo = ''
  queryParams.userId = undefined
  queryParams.realName = ''
  queryParams.phone = ''
  queryParams.studentNo = ''
  queryParams.auditStatus = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined

  loadApplicationPage()
}

const handlePageChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadApplicationPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageNo = 1
  queryParams.pageSize = pageSize
  loadApplicationPage()
}

const handleDetail = async (row: AdminRunnerApplicationPageVO) => {
  if (!hasPermission('runner-application:detail')) {
    ElMessage.error('无跑腿员申请详情权限')
    return
  }

  detailVisible.value = true
  detailLoading.value = true
  currentDetail.value = null

  try {
    const res = await getAdminRunnerApplicationDetailApi(row.applicationId)
    currentDetail.value = res.data
  } finally {
    detailLoading.value = false
  }
}

const handleApprove = (row?: AdminRunnerApplicationPageVO | AdminRunnerApplicationDetailVO) => {
  if (!hasPermission('runner-application:approve')) {
    ElMessage.error('无审核通过权限')
    return
  }

  currentApplication.value = row || currentDetail.value
  approveDialogVisible.value = true
}

const handleReject = (row?: AdminRunnerApplicationPageVO | AdminRunnerApplicationDetailVO) => {
  if (!hasPermission('runner-application:reject')) {
    ElMessage.error('无审核拒绝权限')
    return
  }

  currentApplication.value = row || currentDetail.value
  rejectDialogVisible.value = true
}

const handleAuditSuccess = async () => {
  await loadApplicationPage()

  if (detailVisible.value && currentDetail.value) {
    const res = await getAdminRunnerApplicationDetailApi(currentDetail.value.applicationId)
    currentDetail.value = res.data
  }
}

/**
 * 从 AxiosResponse.headers 中安全读取 content-type。
 */
const getSafeContentType = (headerContentType: unknown): string => {
  if (typeof headerContentType === 'string') {
    return headerContentType
  }

  if (Array.isArray(headerContentType)) {
    const first = headerContentType[0]
    return typeof first === 'string' ? first : 'application/octet-stream'
  }

  return 'application/octet-stream'
}

/**
 * 预览学生证照片。
 */
const handlePreviewStudentCard = async (fileId?: number) => {
  if (!fileId) {
    ElMessage.warning('学生证照片不存在')
    return
  }

  try {
    const response = await previewAdminFileApi(fileId)

    const rawContentType: unknown = response.headers?.['content-type']
    const contentType = getSafeContentType(rawContentType)

    const blob = new Blob([response.data], {
      type: contentType
    })

    const objectUrl = URL.createObjectURL(blob)

    window.open(objectUrl, '_blank')

    window.setTimeout(() => {
      URL.revokeObjectURL(objectUrl)
    }, 10000)
  } catch (error) {
    console.error('预览学生证照片失败：', error)
    ElMessage.error('预览学生证照片失败')
  }
}

onMounted(async () => {
  try {
    await loadOrganizationOptions()
    await loadApplicationPage()
  } catch (error) {
    console.error('加载跑腿员申请数据失败：', error)
    ElMessage.error('加载跑腿员申请数据失败')
  }
})
</script>

<template>
  <div class="admin-runner-application-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="学校">
              <ElSelect
                v-model="queryParams.schoolId"
                clearable
                placeholder="请选择学校"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in schoolList"
                  :key="item.schoolId"
                  :label="item.schoolName"
                  :value="item.schoolId"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="校区">
              <ElSelect
                v-model="queryParams.campusId"
                clearable
                placeholder="请选择校区"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in filteredCampusList"
                  :key="item.campusId"
                  :label="item.campusName"
                  :value="item.campusId"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="申请单号">
              <ElInput
                v-model="queryParams.applicationNo"
                clearable
                placeholder="请输入申请单号"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="用户ID">
              <ElInput
                v-model.number="queryParams.userId"
                clearable
                placeholder="请输入用户ID"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="真实姓名">
              <ElInput
                v-model="queryParams.realName"
                clearable
                placeholder="请输入真实姓名"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="手机号">
              <ElInput
                v-model="queryParams.phone"
                clearable
                placeholder="请输入手机号"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="学号">
              <ElInput
                v-model="queryParams.studentNo"
                clearable
                placeholder="请输入学号"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="审核状态">
              <ElSelect
                v-model="queryParams.auditStatus"
                clearable
                placeholder="请选择状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in RUNNER_APPLICATION_AUDIT_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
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
          <span>跑腿员申请</span>
          <ElButton @click="loadApplicationPage">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="applicationId">
        <ElTableColumn prop="applicationId" label="申请ID" width="100" fixed="left" />
        <ElTableColumn prop="applicationNo" label="申请单号" min-width="190" />
        <ElTableColumn prop="userId" label="用户ID" width="100" />
        <ElTableColumn prop="realName" label="真实姓名" width="110" />
        <ElTableColumn prop="phone" label="手机号" width="130" />

        <ElTableColumn prop="studentNo" label="学号" min-width="130">
          <template #default="{ row }">
            {{ row.studentNo || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="college" label="学院" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.college || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="dormLocationName" label="宿舍楼" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.dormLocationName || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="schoolId" label="学校" min-width="140">
          <template #default="{ row }">
            {{ schoolMap.get(row.schoolId) || row.schoolId }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="campusId" label="校区" min-width="140">
          <template #default="{ row }">
            {{ campusMap.get(row.campusId) || row.campusId }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="auditStatus" label="审核状态" width="110">
          <template #default="{ row }">
            <ElTag :type="getAuditStatusTagType(row.auditStatus)">
              {{ getOptionLabel(RUNNER_APPLICATION_AUDIT_STATUS_OPTIONS, row.auditStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="auditTime" label="审核时间" width="180">
          <template #default="{ row }">
            {{ row.auditTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="createTime" label="申请时间" width="180">
          <template #default="{ row }">
            {{ row.createTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('runner-application:detail')"
              link
              type="primary"
              @click="handleDetail(row)"
            >
              详情
            </ElButton>

            <ElButton
              v-if="row.auditStatus === 0 && hasPermission('runner-application:approve')"
              link
              type="success"
              @click="handleApprove(row)"
            >
              通过
            </ElButton>

            <ElButton
              v-if="row.auditStatus === 0 && hasPermission('runner-application:reject')"
              link
              type="danger"
              @click="handleReject(row)"
            >
              拒绝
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
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </ElCard>

    <ApplicationDetailDialog
      v-model="detailVisible"
      :loading="detailLoading"
      :detail="currentDetail"
      @approve="handleApprove"
      @reject="handleReject"
      @preview-student-card="handlePreviewStudentCard"
    />

    <ApplicationApproveDialog
      v-model="approveDialogVisible"
      :application="currentApplication"
      @success="handleAuditSuccess"
    />

    <ApplicationRejectDialog
      v-model="rejectDialogVisible"
      :application="currentApplication"
      @success="handleAuditSuccess"
    />
  </div>
</template>

<style scoped>
.admin-runner-application-page {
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
</style>
