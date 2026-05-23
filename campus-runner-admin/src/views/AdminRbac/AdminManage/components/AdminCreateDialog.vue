<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createAdminApi } from '@/api/adminRbac'
import type { RoleVO } from '@/api/adminRbac/types'

const props = defineProps<{
  modelValue: boolean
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
  username: '',
  password: '',
  realName: '',
  phone: '',
  email: '',
  roleIds: [] as number[]
})

const validatePhone = (_rule: unknown, value: string, callback: (error?: Error) => void) => {
  if (!value) {
    callback()
    return
  }

  if (!/^1[3-9]\d{9}$/.test(value)) {
    callback(new Error('手机号格式不正确'))
    return
  }

  callback()
}

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 64, message: '用户名长度必须在3到64位之间', trigger: 'blur' },
    {
      pattern: /^[a-zA-Z0-9_]{3,64}$/,
      message: '用户名只能包含字母、数字、下划线',
      trigger: 'blur'
    }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度必须在6到64位之间', trigger: 'blur' }
  ],
  realName: [
    { required: true, message: '请输入真实姓名', trigger: 'blur' },
    { min: 2, max: 32, message: '真实姓名长度必须在2到32位之间', trigger: 'blur' }
  ],
  phone: [{ validator: validatePhone, trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

const resetForm = () => {
  form.username = ''
  form.password = ''
  form.realName = ''
  form.phone = ''
  form.email = ''
  form.roleIds = []
  formRef.value?.clearValidate()
}

watch(
  () => props.modelValue,
  (value) => {
    if (value) {
      resetForm()
    }
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  await formRef.value?.validate()

  loading.value = true
  try {
    await createAdminApi({
      username: form.username.trim(),
      password: form.password,
      realName: form.realName.trim(),
      phone: form.phone || undefined,
      email: form.email || undefined,
      roleIds: form.roleIds.length ? form.roleIds : undefined
    })

    ElMessage.success('新增管理员成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="新增管理员" width="560px" destroy-on-close>
    <ElForm ref="formRef" :model="form" :rules="rules" label-width="100px">
      <ElFormItem label="用户名" prop="username">
        <ElInput v-model="form.username" clearable placeholder="请输入用户名，例如 operator01" />
      </ElFormItem>

      <ElFormItem label="密码" prop="password">
        <ElInput
          v-model="form.password"
          type="password"
          show-password
          clearable
          placeholder="请输入初始密码"
        />
      </ElFormItem>

      <ElFormItem label="真实姓名" prop="realName">
        <ElInput v-model="form.realName" clearable placeholder="请输入真实姓名" />
      </ElFormItem>

      <ElFormItem label="手机号" prop="phone">
        <ElInput v-model="form.phone" clearable maxlength="11" placeholder="请输入手机号" />
      </ElFormItem>

      <ElFormItem label="邮箱" prop="email">
        <ElInput v-model="form.email" clearable placeholder="请输入邮箱" />
      </ElFormItem>

      <ElFormItem label="绑定角色">
        <ElSelect
          v-model="form.roleIds"
          multiple
          clearable
          collapse-tags
          collapse-tags-tooltip
          class="w-[100%]"
          placeholder="请选择角色，不选则创建无角色管理员"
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
      <ElButton type="primary" :loading="loading" @click="handleSubmit">确认新增</ElButton>
    </template>
  </ElDialog>
</template>
