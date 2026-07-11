<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { ElMessage, ElTree } from 'element-plus'
import { getPermissionTreeApi, updateRolePermissionsApi } from '@/api/adminRbac'
import type { PermissionTreeVO, RoleVO } from '@/api/adminRbac/types'
import {
  getOptionLabel,
  getPermissionTypeTagType,
  PERMISSION_TYPE_OPTIONS
} from '@/constants/adminRbac'

const props = defineProps<{
  modelValue: boolean
  role: RoleVO | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'success'): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const loading = ref(false)
const submitLoading = ref(false)
const permissionTree = ref<PermissionTreeVO[]>([])
const treeRef = ref<InstanceType<typeof ElTree>>()

const treeProps = {
  label: 'permissionName',
  children: 'children'
}

const loadPermissionTree = async () => {
  loading.value = true
  try {
    const res = await getPermissionTreeApi()
    permissionTree.value = res.data || []

    await nextTick()
    treeRef.value?.setCheckedKeys([])
  } finally {
    loading.value = false
  }
}

watch(
  () => props.modelValue,
  (value) => {
    if (value) {
      loadPermissionTree()
    }
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.role) return

  const checkedKeys = (treeRef.value?.getCheckedKeys(false) || []) as number[]
  const halfCheckedKeys = (treeRef.value?.getHalfCheckedKeys() || []) as number[]

  const permissionIds = Array.from(new Set([...checkedKeys, ...halfCheckedKeys]))
    .map((item) => Number(item))
    .filter((item) => item > 0)

  submitLoading.value = true
  try {
    await updateRolePermissionsApi(props.role.roleId, {
      permissionIds
    })

    ElMessage.success('角色权限分配成功')
    visible.value = false
    emit('success')
  } finally {
    submitLoading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="分配角色权限" width="720px" destroy-on-close>
    <ElAlert
      type="warning"
      :closable="false"
      show-icon
      title="当前接口未提供已绑定权限回显，提交后会覆盖该角色原有权限。"
      class="mb-16px"
    />

    <ElDescriptions :column="2" border class="mb-16px">
      <ElDescriptionsItem label="角色ID">
        {{ role?.roleId || '-' }}
      </ElDescriptionsItem>

      <ElDescriptionsItem label="角色名称">
        {{ role?.roleName || '-' }}
      </ElDescriptionsItem>
    </ElDescriptions>

    <ElTree
      ref="treeRef"
      v-loading="loading"
      :data="permissionTree"
      :props="treeProps"
      node-key="permissionId"
      show-checkbox
      default-expand-all
      class="permission-tree"
    >
      <template #default="{ data }">
        <span class="tree-node">
          <span>{{ data.permissionName }}</span>
          <ElTag size="small" class="ml-8px" :type="getPermissionTypeTagType(data.permissionType)">
            {{ getOptionLabel(PERMISSION_TYPE_OPTIONS, data.permissionType) }}
          </ElTag>
          <span class="permission-code">{{ data.permissionCode }}</span>
        </span>
      </template>
    </ElTree>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="primary" :loading="submitLoading" @click="handleSubmit">确认分配</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.permission-tree {
  max-height: 520px;
  overflow-y: auto;
  border: 1px solid var(--el-border-color);
  border-radius: 4px;
  padding: 12px;
}

.tree-node {
  display: flex;
  align-items: center;
}

.permission-code {
  margin-left: 8px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>
