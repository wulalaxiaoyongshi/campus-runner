<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminPageApi, getRoleListApi } from '@/api/adminRbac'
import type { AdminPageQueryParams, AdminVO, RoleVO } from '@/api/adminRbac/types'
import { ADMIN_STATUS_OPTIONS, getOptionLabel, getStatusTagType } from '@/constants/adminRbac'
import { hasPermission } from '@/utils/permission'
import AdminCreateDialog from './components/AdminCreateDialog.vue'
import AdminStatusDialog from './components/AdminStatusDialog.vue'
import AdminRoleDialog from './components/AdminRoleDialog.vue'

const loading = ref(false)
const tableData = ref<AdminVO[]>([])
const total = ref(0)

const queryParams = reactive<AdminPageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  username: '',
  adminStatus: undefined
})

const roleOptions = ref<RoleVO[]>([])

const createDialogVisible = ref(false)
const statusDialogVisible = ref(false)
const roleDialogVisible = ref(false)
const currentAdmin = ref<AdminVO | null>(null)

const loadAdminPage = async () => {
  loading.value = true
  try {
    const res = await getAdminPageApi(queryParams)
    tableData.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const loadRoleOptions = async () => {
  if (!hasPermission('role:list')) {
    return
  }

  const res = await getRoleListApi()
  roleOptions.value = res.data || []
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadAdminPage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.username = ''
  queryParams.adminStatus = undefined
  loadAdminPage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadAdminPage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadAdminPage()
}

const handleOpenCreateDialog = async () => {
  await loadRoleOptions()
  createDialogVisible.value = true
}

const handleOpenStatusDialog = (row: AdminVO) => {
  currentAdmin.value = row
  statusDialogVisible.value = true
}

const handleOpenRoleDialog = async (row: AdminVO) => {
  await loadRoleOptions()
  currentAdmin.value = row
  roleDialogVisible.value = true
}

const handleSuccess = () => {
  loadAdminPage()
}

const checkCanOperateSuperAdmin = (row: AdminVO) => {
  return row.superAdminFlag !== 1
}

onMounted(() => {
  loadAdminPage().catch(() => {
    ElMessage.error('加载管理员列表失败')
  })
})
</script>

<template>
  <div class="admin-rbac-admin-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="用户名">
              <ElInput
                v-model="queryParams.username"
                clearable
                placeholder="请输入管理员用户名"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="状态">
              <ElSelect
                v-model="queryParams.adminStatus"
                clearable
                placeholder="请选择状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in ADMIN_STATUS_OPTIONS"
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
          <span>管理员管理</span>

          <div>
            <ElButton @click="loadAdminPage">刷新</ElButton>
            <ElButton
              v-if="hasPermission('admin:create')"
              type="primary"
              @click="handleOpenCreateDialog"
            >
              新增管理员
            </ElButton>
          </div>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="adminId">
        <ElTableColumn prop="adminId" label="管理员ID" width="110" fixed="left" />

        <ElTableColumn prop="username" label="用户名" min-width="140" />

        <ElTableColumn prop="realName" label="真实姓名" min-width="120">
          <template #default="{ row }">
            {{ row.realName || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="phone" label="手机号" min-width="140">
          <template #default="{ row }">
            {{ row.phone || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="adminStatus" label="状态" width="100">
          <template #default="{ row }">
            <ElTag :type="getStatusTagType(row.adminStatus)">
              {{ getOptionLabel(ADMIN_STATUS_OPTIONS, row.adminStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="superAdminFlag" label="超级管理员" width="120">
          <template #default="{ row }">
            <ElTag :type="row.superAdminFlag === 1 ? 'danger' : 'info'">
              {{ row.superAdminFlag === 1 ? '是' : '否' }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('admin:status') && checkCanOperateSuperAdmin(row)"
              link
              :type="row.adminStatus === 1 ? 'danger' : 'success'"
              @click="handleOpenStatusDialog(row)"
            >
              {{ row.adminStatus === 1 ? '禁用' : '启用' }}
            </ElButton>

            <ElButton
              v-if="hasPermission('admin:role:update') && checkCanOperateSuperAdmin(row)"
              link
              type="primary"
              @click="handleOpenRoleDialog(row)"
            >
              分配角色
            </ElButton>

            <span v-if="!checkCanOperateSuperAdmin(row)" class="text-gray-400">
              超级管理员不可操作
            </span>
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

    <AdminCreateDialog
      v-model="createDialogVisible"
      :roles="roleOptions"
      @success="handleSuccess"
    />

    <AdminStatusDialog
      v-model="statusDialogVisible"
      :admin="currentAdmin"
      @success="handleSuccess"
    />

    <AdminRoleDialog
      v-model="roleDialogVisible"
      :admin="currentAdmin"
      :roles="roleOptions"
      @success="handleSuccess"
    />
  </div>
</template>

<style scoped>
.admin-rbac-admin-page {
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
