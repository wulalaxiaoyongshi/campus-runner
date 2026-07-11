<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminUserDetailApi, getAdminUserPageApi } from '@/api/adminUser'
import type {
  AdminUserDetailVO,
  AdminUserPageQueryParams,
  AdminUserPageVO
} from '@/api/adminUser/types'
import {
  GENDER_OPTIONS,
  getOptionLabel,
  getRunnerStatusTagType,
  getUserStatusTagType,
  RUNNER_STATUS_OPTIONS,
  USER_STATUS_OPTIONS
} from '@/constants/adminUser'
import UserDetailDialog from './components/UserDetailDialog.vue'
import UserStatusDialog from './components/UserStatusDialog.vue'

const loading = ref(false)
const tableData = ref<AdminUserPageVO[]>([])
const total = ref(0)

const queryParams = reactive<AdminUserPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  nickname: '',
  phone: '',
  realName: '',
  studentNo: '',
  userStatus: undefined,
  runnerStatus: undefined
})

const detailDialogVisible = ref(false)
const statusDialogVisible = ref(false)
const currentUser = ref<AdminUserPageVO | null>(null)
const userDetail = ref<AdminUserDetailVO | null>(null)

const loadUserPage = async () => {
  loading.value = true
  try {
    const res = await getAdminUserPageApi(queryParams)

    tableData.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadUserPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.nickname = ''
  queryParams.phone = ''
  queryParams.realName = ''
  queryParams.studentNo = ''
  queryParams.userStatus = undefined
  queryParams.runnerStatus = undefined

  loadUserPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadUserPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadUserPage()
}

const handleViewDetail = async (row: AdminUserPageVO) => {
  try {
    const res = await getAdminUserDetailApi(row.userId)

    userDetail.value = res.data
    detailDialogVisible.value = true
  } catch (error) {
    ElMessage.error('查询用户详情失败')
  }
}

const handleOpenStatusDialog = (row: AdminUserPageVO) => {
  currentUser.value = row
  statusDialogVisible.value = true
}

const handleStatusUpdateSuccess = () => {
  loadUserPage()
}

onMounted(() => {
  loadUserPage()
})
</script>

<template>
  <div class="admin-user-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="昵称">
              <ElInput
                v-model="queryParams.nickname"
                clearable
                placeholder="请输入昵称"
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
            <ElFormItem label="用户状态">
              <ElSelect
                v-model="queryParams.userStatus"
                clearable
                placeholder="请选择用户状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in USER_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="跑腿状态">
              <ElSelect
                v-model="queryParams.runnerStatus"
                clearable
                placeholder="请选择跑腿员状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in RUNNER_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="24" :md="8" :lg="12">
            <ElFormItem label-width="0">
              <ElButton type="primary" @click="handleSearch">查询</ElButton>
              <ElButton @click="handleReset">重置</ElButton>
            </ElFormItem>
          </ElCol>
        </ElRow>
      </ElForm>
    </ElCard>

    <ElCard shadow="never" class="table-card">
      <template #header>
        <div class="card-header">
          <span>小程序用户管理</span>
          <ElButton type="primary" plain @click="loadUserPage">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="userId">
        <ElTableColumn prop="userId" label="用户ID" width="90" fixed="left" />

        <ElTableColumn prop="nickname" label="昵称" min-width="140">
          <template #default="{ row }">
            {{ row.nickname || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="phone" label="手机号" min-width="130">
          <template #default="{ row }">
            {{ row.phone || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="realName" label="真实姓名" min-width="120">
          <template #default="{ row }">
            {{ row.realName || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="studentNo" label="学号" min-width="140">
          <template #default="{ row }">
            {{ row.studentNo || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="college" label="学院" min-width="160">
          <template #default="{ row }">
            {{ row.college || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="gender" label="性别" width="90">
          <template #default="{ row }">
            {{ getOptionLabel(GENDER_OPTIONS, row.gender) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="userStatus" label="用户状态" width="110">
          <template #default="{ row }">
            <ElTag :type="getUserStatusTagType(row.userStatus)">
              {{ getOptionLabel(USER_STATUS_OPTIONS, row.userStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="runnerStatus" label="跑腿状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getRunnerStatusTagType(row.runnerStatus)">
              {{ getOptionLabel(RUNNER_STATUS_OPTIONS, row.runnerStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="lastLoginTime" label="最近登录时间" min-width="180">
          <template #default="{ row }">
            {{ row.lastLoginTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="lastLoginIp" label="最近登录IP" min-width="140">
          <template #default="{ row }">
            {{ row.lastLoginIp || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="createTime" label="注册时间" min-width="180">
          <template #default="{ row }">
            {{ row.createTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <ElButton link type="primary" @click="handleViewDetail(row)">详情</ElButton>
            <ElButton
              link
              :type="row.userStatus === 1 ? 'danger' : 'success'"
              @click="handleOpenStatusDialog(row)"
            >
              {{ row.userStatus === 1 ? '禁用' : '启用' }}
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

    <UserDetailDialog v-model="detailDialogVisible" :detail="userDetail" />

    <UserStatusDialog
      v-model="statusDialogVisible"
      :user="currentUser"
      @success="handleStatusUpdateSuccess"
    />
  </div>
</template>

<style scoped>
.admin-user-page {
  padding: 16px;
}

.query-card {
  margin-bottom: 16px;
}

.table-card {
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
