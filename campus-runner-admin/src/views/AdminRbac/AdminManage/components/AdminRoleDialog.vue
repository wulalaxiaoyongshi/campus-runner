<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { updateAdminRolesApi } from '@/api/adminRbac'
import type { AdminVO, RoleVO } from '@/api/adminRbac/types'

const props = defineProps<{
  modelValue: boolean
  admin: AdminVO | null
  roles: RoleVO[]
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'success'): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({
  roleIds: [] as number[]
})

const rules: FormRules = {
  roleIds: [{ required: true, message: '请选择角色', trigger: 'change' }]
}

watch(
  () => props.modelValue,
  (value) => {
    if (value) {
      form.roleIds = []
      formRef.value?.clearValidate()
    }
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.admin) return

  await formRef.value?.validate()

  if (!form.roleIds.length) {
    ElMessage.warning('请至少选择一个角色')
    return
  }

  loading.value = true
  try {
    await updateAdminRolesApi(props.admin.adminId, {
      roleIds: form.roleIds
    })

    ElMessage.success('管理员角色分配成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="分配管理员角色" width="560px" destroy-on-close>
    <ElAlert
      type="warning"
      :closable="false"
      show-icon
      title="当前接口未提供已绑定角色回显，提交后会覆盖该管理员原有角色。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="100px">
      <ElFormItem label="管理员ID">
        <span>{{ admin?.adminId || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="用户名">
        <span>{{ admin?.username || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="角色" prop="roleIds">
        <ElSelect
          v-model="form.roleIds"
          multiple
          clearable
          collapse-tags
          collapse-tags-tooltip
          class="w-[100%]"
          placeholder="请选择角色"
        >
          <ElOption
            v-for="role in roles"
            :key="role.roleId"
            :label="`${role.roleName}（${role.roleCode}）`"
            :value="role.roleId"
            :disabled="role.roleStatus !== 1"
          />
        </ElSelect>
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="primary" :loading="loading" @click="handleSubmit">确认分配</ElButton>
    </template>
  </ElDialog>
</template>
