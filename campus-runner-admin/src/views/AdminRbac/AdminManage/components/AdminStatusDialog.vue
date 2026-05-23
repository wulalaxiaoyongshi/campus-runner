<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { updateAdminStatusApi } from '@/api/adminRbac'
import type { AdminVO } from '@/api/adminRbac/types'
import { ADMIN_STATUS_OPTIONS } from '@/constants/adminRbac'

const props = defineProps<{
  modelValue: boolean
  admin: AdminVO | null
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
  adminStatus: 1,
  reason: ''
})

const rules: FormRules = {
  adminStatus: [{ required: true, message: '请选择管理员状态', trigger: 'change' }],
  reason: [
    { required: true, message: '请输入操作原因', trigger: 'blur' },
    { max: 255, message: '原因不能超过255位', trigger: 'blur' }
  ]
}

watch(
  () => props.admin,
  (admin) => {
    if (!admin) return

    form.adminStatus = admin.adminStatus === 1 ? 0 : 1
    form.reason = admin.adminStatus === 1 ? '后台禁用管理员账号' : '后台启用管理员账号'
  },
  {
    immediate: true
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.admin) return

  await formRef.value?.validate()

  loading.value = true
  try {
    await updateAdminStatusApi(props.admin.adminId, {
      adminStatus: form.adminStatus,
      reason: form.reason
    })

    ElMessage.success('管理员状态修改成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="修改管理员状态" width="520px" destroy-on-close>
    <ElAlert
      type="warning"
      :closable="false"
      show-icon
      title="禁用管理员后，该管理员当前登录状态会失效。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="100px">
      <ElFormItem label="管理员ID">
        <span>{{ admin?.adminId || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="用户名">
        <span>{{ admin?.username || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="状态" prop="adminStatus">
        <ElSelect v-model="form.adminStatus" class="w-[100%]">
          <ElOption
            v-for="item in ADMIN_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="操作原因" prop="reason">
        <ElInput
          v-model="form.reason"
          type="textarea"
          :rows="4"
          maxlength="255"
          show-word-limit
          placeholder="请输入操作原因"
        />
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="primary" :loading="loading" @click="handleSubmit">确认修改</ElButton>
    </template>
  </ElDialog>
</template>
