<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  deleteAdminNoticeApi,
  getAdminNoticePageApi,
  offlineAdminNoticeApi,
  publishAdminNoticeApi
} from '@/api/adminNotice'
import type { AdminNoticePageQueryParams, AdminNoticePageVO } from '@/api/adminNotice/types'
import { getCampusListApi, getSchoolListApi } from '@/api/adminOrganization'
import type { CampusVO, SchoolVO } from '@/api/adminOrganization/types'
import { hasPermission } from '@/utils/permission'
import {
  NOTICE_STATUS_OPTIONS,
  NOTICE_TOP_FLAG_OPTIONS,
  NOTICE_TYPE_OPTIONS,
  getNoticeContentPreview,
  getNoticeStatusTagType,
  getNoticeTypeTagType,
  getOptionLabel,
  getTopFlagTagType
} from '@/constants/adminNotice'
import NoticeCreateDialog from './components/NoticeCreateDialog.vue'
import NoticeUpdateDialog from './components/NoticeUpdateDialog.vue'

const loading = ref(false)
const tableData = ref<AdminNoticePageVO[]>([])
const total = ref(0)

const schoolList = ref<SchoolVO[]>([])
const campusList = ref<CampusVO[]>([])

const createDialogVisible = ref(false)
const updateDialogVisible = ref(false)
const currentNotice = ref<AdminNoticePageVO | null>(null)

const queryParams = reactive<AdminNoticePageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  noticeTitle: '',
  noticeType: undefined,
  noticeStatus: undefined,
  topFlag: undefined,
  beginTime: '',
  endTime: ''
})

const createTimeRange = ref<[string, string] | []>([])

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
      getSchoolListApi()
        .then((res) => {
          schoolList.value = res.data || []
        })
        .catch(() => {
          schoolList.value = []
        })
    )
  }

  if (hasPermission('campus:list')) {
    tasks.push(
      getCampusListApi()
        .then((res) => {
          campusList.value = res.data || []
        })
        .catch(() => {
          campusList.value = []
        })
    )
  }

  await Promise.all(tasks)
}

const syncTimeRangeToQuery = () => {
  if (Array.isArray(createTimeRange.value) && createTimeRange.value.length === 2) {
    queryParams.beginTime = createTimeRange.value[0]
    queryParams.endTime = createTimeRange.value[1]
  } else {
    queryParams.beginTime = ''
    queryParams.endTime = ''
  }
}

const loadNoticePage = async () => {
  if (!hasPermission('notice:list')) {
    ElMessage.error('无公告列表权限')
    return
  }

  syncTimeRangeToQuery()

  loading.value = true
  try {
    const res = await getAdminNoticePageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      noticeTitle: queryParams.noticeTitle,
      noticeType: queryParams.noticeType,
      noticeStatus: queryParams.noticeStatus,
      topFlag: queryParams.topFlag,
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
  loadNoticePage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.noticeTitle = ''
  queryParams.noticeType = undefined
  queryParams.noticeStatus = undefined
  queryParams.topFlag = undefined
  queryParams.beginTime = ''
  queryParams.endTime = ''
  createTimeRange.value = []

  loadNoticePage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadNoticePage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadNoticePage()
}

const handleCreate = () => {
  if (!hasPermission('notice:create')) {
    ElMessage.error('无新增公告权限')
    return
  }

  createDialogVisible.value = true
}

const handleUpdate = (row: AdminNoticePageVO) => {
  if (!hasPermission('notice:update')) {
    ElMessage.error('无修改公告权限')
    return
  }

  currentNotice.value = row
  updateDialogVisible.value = true
}

const handlePublish = async (row: AdminNoticePageVO) => {
  if (!hasPermission('notice:publish')) {
    ElMessage.error('无发布公告权限')
    return
  }

  await ElMessageBox.confirm(
    `确认发布公告「${row.noticeTitle}」吗？发布后小程序端可见。`,
    '发布公告',
    {
      confirmButtonText: '确认发布',
      cancelButtonText: '取消',
      type: 'success'
    }
  )

  await publishAdminNoticeApi(row.noticeId)

  ElMessage.success('发布公告成功')
  await loadNoticePage()
}

const handleOffline = async (row: AdminNoticePageVO) => {
  if (!hasPermission('notice:offline')) {
    ElMessage.error('无下线公告权限')
    return
  }

  await ElMessageBox.confirm(
    `确认下线公告「${row.noticeTitle}」吗？下线后小程序端不可见。`,
    '下线公告',
    {
      confirmButtonText: '确认下线',
      cancelButtonText: '取消',
      type: 'warning'
    }
  )

  await offlineAdminNoticeApi(row.noticeId)

  ElMessage.success('下线公告成功')
  await loadNoticePage()
}

const handleDelete = async (row: AdminNoticePageVO) => {
  if (!hasPermission('notice:delete')) {
    ElMessage.error('无删除公告权限')
    return
  }

  if (row.noticeStatus === 1) {
    ElMessage.warning('已发布公告不能直接删除，请先下线')
    return
  }

  await ElMessageBox.confirm(`确认删除公告「${row.noticeTitle}」吗？`, '删除公告', {
    confirmButtonText: '确认删除',
    cancelButtonText: '取消',
    type: 'warning'
  })

  await deleteAdminNoticeApi(row.noticeId)

  ElMessage.success('删除公告成功')
  await loadNoticePage()
}

const handleSuccess = async () => {
  await loadNoticePage()
}

onMounted(async () => {
  await loadOrganizationOptions()
  await loadNoticePage()
})
</script>

<template>
  <div class="admin-notice-page">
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
            <ElFormItem label="公告标题">
              <ElInput
                v-model="queryParams.noticeTitle"
                clearable
                placeholder="请输入公告标题"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="公告类型">
              <ElSelect
                v-model="queryParams.noticeType"
                clearable
                placeholder="请选择公告类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in NOTICE_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="公告状态">
              <ElSelect
                v-model="queryParams.noticeStatus"
                clearable
                placeholder="请选择状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in NOTICE_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="是否置顶">
              <ElSelect
                v-model="queryParams.topFlag"
                clearable
                placeholder="请选择"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in NOTICE_TOP_FLAG_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="24" :md="12" :lg="8">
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

          <ElCol :xs="24" :sm="24" :md="12" :lg="10">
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
          <span>公告管理</span>

          <div>
            <ElButton @click="loadNoticePage">刷新</ElButton>
            <ElButton v-if="hasPermission('notice:create')" type="primary" @click="handleCreate">
              新增公告
            </ElButton>
          </div>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="noticeId">
        <ElTableColumn prop="noticeId" label="ID" width="80" fixed="left" />

        <ElTableColumn prop="schoolId" label="学校" min-width="120">
          <template #default="{ row }">
            {{ schoolMap.get(row.schoolId) || row.schoolId }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="campusId" label="校区" min-width="120">
          <template #default="{ row }">
            {{ campusMap.get(row.campusId) || row.campusId }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="noticeTitle" label="公告标题" min-width="220" show-overflow-tooltip />

        <ElTableColumn prop="noticeContent" label="内容预览" min-width="260" show-overflow-tooltip>
          <template #default="{ row }">
            {{ getNoticeContentPreview(row.noticeContent) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="noticeType" label="类型" width="110">
          <template #default="{ row }">
            <ElTag :type="getNoticeTypeTagType(row.noticeType)">
              {{ getOptionLabel(NOTICE_TYPE_OPTIONS, row.noticeType) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="noticeStatus" label="状态" width="100">
          <template #default="{ row }">
            <ElTag :type="getNoticeStatusTagType(row.noticeStatus)">
              {{ getOptionLabel(NOTICE_STATUS_OPTIONS, row.noticeStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="topFlag" label="置顶" width="90">
          <template #default="{ row }">
            <ElTag :type="getTopFlagTagType(row.topFlag)">
              {{ getOptionLabel(NOTICE_TOP_FLAG_OPTIONS, row.topFlag) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="publishTime" label="发布时间" min-width="170">
          <template #default="{ row }">
            {{ row.publishTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="offlineTime" label="下线时间" min-width="170">
          <template #default="{ row }">
            {{ row.offlineTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="createTime" label="创建时间" min-width="170">
          <template #default="{ row }">
            {{ row.createTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('notice:update')"
              link
              type="primary"
              @click="handleUpdate(row)"
            >
              修改
            </ElButton>

            <ElButton
              v-if="hasPermission('notice:publish') && row.noticeStatus !== 1"
              link
              type="success"
              @click="handlePublish(row)"
            >
              发布
            </ElButton>

            <ElButton
              v-if="hasPermission('notice:offline') && row.noticeStatus === 1"
              link
              type="warning"
              @click="handleOffline(row)"
            >
              下线
            </ElButton>

            <ElButton
              v-if="hasPermission('notice:delete')"
              link
              type="danger"
              @click="handleDelete(row)"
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
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </ElCard>

    <NoticeCreateDialog
      v-model="createDialogVisible"
      :school-list="schoolList"
      :campus-list="campusList"
      @success="handleSuccess"
    />

    <NoticeUpdateDialog
      v-model="updateDialogVisible"
      :notice="currentNotice"
      @success="handleSuccess"
    />
  </div>
</template>

<style scoped>
.admin-notice-page {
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
