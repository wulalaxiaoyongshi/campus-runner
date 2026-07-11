<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getRoleListApi } from '@/api/adminRbac'
import type { RoleVO } from '@/api/adminRbac/types'
import { getOptionLabel, getStatusTagType, ROLE_STATUS_OPTIONS } from '@/constants/adminRbac'
import { hasPermission } from '@/utils/permission'
import RoleCreateDialog from './components/RoleCreateDialog.vue'
import RolePermissionDialog from './components/RolePermissionDialog.vue'

const loading = ref(false)
const tableData = ref<RoleVO[]>([])

const createDialogVisible = ref(false)
const permissionDialogVisible = ref(false)
const currentRole = ref<RoleVO | null>(null)

const loadRoleList = async () => {
  loading.value = true
  try {
    const res = await getRoleListApi()
    tableData.value = res.data || []
  } finally {
    loading.value = false
  }
}

const handleOpenCreateDialog = () => {
  createDialogVisible.value = true
}

const handleOpenPermissionDialog = (row: RoleVO) => {
  currentRole.value = row
  permissionDialogVisible.value = true
}

const handleSuccess = () => {
  loadRoleList()
}

onMounted(() => {
  loadRoleList().catch(() => {
    ElMessage.error('加载角色列表失败')
  })
})
</script>

<template>
  <div class="admin-rbac-role-page">
    <ElCard shadow="never">
      <template #header>
        <div class="card-header">
          <span>角色权限管理</span>

          <div>
            <ElButton @click="loadRoleList">刷新</ElButton>
            <ElButton
              v-if="hasPermission('role:create')"
              type="primary"
              @click="handleOpenCreateDialog"
            >
              新增角色
            </ElButton>
          </div>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="roleId">
        <ElTableColumn prop="roleId" label="角色ID" width="100" fixed="left" />

        <ElTableColumn prop="roleCode" label="角色编码" min-width="180" />

        <ElTableColumn prop="roleName" label="角色名称" min-width="160" />

        <ElTableColumn prop="roleStatus" label="状态" width="100">
          <template #default="{ row }">
            <ElTag :type="getStatusTagType(row.roleStatus)">
              {{ getOptionLabel(ROLE_STATUS_OPTIONS, row.roleStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('role:permission:update') && row.roleCode !== 'SUPER_ADMIN'"
              link
              type="primary"
              @click="handleOpenPermissionDialog(row)"
            >
              分配权限
            </ElButton>

            <span v-if="row.roleCode === 'SUPER_ADMIN'" class="text-gray-400">
              超级管理员角色不可操作
            </span>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElCard>

    <RoleCreateDialog v-model="createDialogVisible" @success="handleSuccess" />

    <RolePermissionDialog
      v-model="permissionDialogVisible"
      :role="currentRole"
      @success="handleSuccess"
    />
  </div>
</template>

<style scoped>
.admin-rbac-role-page {
  padding: 16px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
</style>
