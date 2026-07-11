<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminRunnerPageApi } from '@/api/adminRunner'
import type { AdminRunnerPageQueryParams, AdminRunnerPageVO } from '@/api/adminRunner/types'
import { getCampusListApi, getSchoolListApi } from '@/api/adminOrganization'
import type { CampusVO, SchoolVO } from '@/api/adminOrganization/types'
import {
  RUNNER_MANAGE_STATUS_OPTIONS,
  USER_STATUS_OPTIONS,
  getOptionLabel,
  getRunnerStatusTagType,
  getUserStatusTagType
} from '@/constants/adminRunner'
import { hasPermission } from '@/utils/permission'
import RunnerStatusDialog from './components/RunnerStatusDialog.vue'

const loading = ref(false)

const tableData = ref<AdminRunnerPageVO[]>([])
const total = ref(0)

const schoolList = ref<SchoolVO[]>([])
const campusList = ref<CampusVO[]>([])

const statusDialogVisible = ref(false)
const currentRunner = ref<AdminRunnerPageVO | null>(null)

const queryParams = reactive<AdminRunnerPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  schoolId: undefined,
  campusId: undefined,
  realName: '',
  phone: '',
  studentNo: '',
  college: '',
  runnerStatus: undefined,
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

const loadRunnerPage = async () => {
  if (!hasPermission('runner:list')) {
    ElMessage.error('无跑腿员列表权限')
    return
  }

  loading.value = true

  try {
    const res = await getAdminRunnerPageApi({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      realName: queryParams.realName,
      phone: queryParams.phone,
      studentNo: queryParams.studentNo,
      college: queryParams.college,
      runnerStatus: queryParams.runnerStatus,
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
  loadRunnerPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.realName = ''
  queryParams.phone = ''
  queryParams.studentNo = ''
  queryParams.college = ''
  queryParams.runnerStatus = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined

  loadRunnerPage()
}

const handlePageChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadRunnerPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageNo = 1
  queryParams.pageSize = pageSize
  loadRunnerPage()
}

const handleChangeRunnerStatus = (row: AdminRunnerPageVO) => {
  if (!hasPermission('runner:status')) {
    ElMessage.error('无冻结或解冻跑腿员权限')
    return
  }

  currentRunner.value = row
  statusDialogVisible.value = true
}

const handleStatusSuccess = () => {
  loadRunnerPage()
}

onMounted(async () => {
  try {
    await loadOrganizationOptions()
    await loadRunnerPage()
  } catch (error) {
    console.error('加载跑腿员管理数据失败：', error)
    ElMessage.error('加载跑腿员管理数据失败')
  }
})
</script>

<template>
  <div class="admin-runner-page">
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
            <ElFormItem label="学院">
              <ElInput
                v-model="queryParams.college"
                clearable
                placeholder="请输入学院"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="状态">
              <ElSelect
                v-model="queryParams.runnerStatus"
                clearable
                placeholder="请选择状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in RUNNER_MANAGE_STATUS_OPTIONS"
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
          <span>跑腿员管理</span>
          <ElButton @click="loadRunnerPage">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="runnerId">
        <ElTableColumn prop="runnerId" label="跑腿员ID" width="110" fixed="left" />

        <ElTableColumn prop="avatarUrl" label="头像" width="90">
          <template #default="{ row }">
            <ElAvatar :size="40" :src="row.avatarUrl">
              {{ row.nickname?.slice(0, 1) || '跑' }}
            </ElAvatar>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="nickname" label="昵称" min-width="120">
          <template #default="{ row }">
            {{ row.nickname || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="realName" label="真实姓名" width="110">
          <template #default="{ row }">
            {{ row.realName || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="phone" label="手机号" width="130">
          <template #default="{ row }">
            {{ row.phone || '-' }}
          </template>
        </ElTableColumn>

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

        <ElTableColumn prop="userStatus" label="用户状态" width="110">
          <template #default="{ row }">
            <ElTag :type="getUserStatusTagType(row.userStatus)">
              {{ getOptionLabel(USER_STATUS_OPTIONS, row.userStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="runnerStatus" label="跑腿员状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getRunnerStatusTagType(row.runnerStatus)">
              {{ getOptionLabel(RUNNER_MANAGE_STATUS_OPTIONS, row.runnerStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="lastLoginIp" label="最近登录IP" width="140">
          <template #default="{ row }">
            {{ row.lastLoginIp || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="lastLoginTime" label="最近登录" width="180">
          <template #default="{ row }">
            {{ row.lastLoginTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="createTime" label="注册时间" width="180">
          <template #default="{ row }">
            {{ row.createTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('runner:status')"
              link
              :type="row.runnerStatus === 4 ? 'success' : 'danger'"
              @click="handleChangeRunnerStatus(row)"
            >
              {{ row.runnerStatus === 4 ? '解冻' : '冻结' }}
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

    <RunnerStatusDialog
      v-model="statusDialogVisible"
      :runner="currentRunner"
      @success="handleStatusSuccess"
    />
  </div>
</template>

<style scoped>
.admin-runner-page {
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
