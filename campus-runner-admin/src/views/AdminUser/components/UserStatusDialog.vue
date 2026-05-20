<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { updateAdminUserStatusApi } from '@/api/adminUser'
import type { AdminUserPageVO } from '@/api/adminUser/types'
import { USER_STATUS_OPTIONS } from '@/constants/adminUser'

const props = defineProps<{
  modelValue: boolean
  user: AdminUserPageVO | null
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
  userStatus: 1,
  remark: ''
})

const rules: FormRules = {
  userStatus: [{ required: true, message: '请选择用户状态', trigger: 'change' }],
  remark: [{ max: 255, message: '备注长度不能超过255位', trigger: 'blur' }]
}

watch(
  () => props.user,
  (user) => {
    if (!user) return

    form.userStatus = user.userStatus === 1 ? 0 : 1
    form.remark = user.userStatus === 1 ? '后台禁用用户' : '后台恢复用户'
  },
  {
    immediate: true
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.user) return

  await formRef.value?.validate()

  loading.value = true
  try {
    await updateAdminUserStatusApi(props.user.userId, {
      userStatus: form.userStatus,
      remark: form.remark
    })

    ElMessage.success('用户状态修改成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="修改用户状态" width="520px" destroy-on-close>
    <ElAlert
      type="warning"
      :closable="false"
      show-icon
      title="这里只修改用户状态，不会修改跑腿员状态。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="100px">
      <ElFormItem label="用户ID">
        <span>{{ user?.userId || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="用户昵称">
        <span>{{ user?.nickname || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="用户状态" prop="userStatus">
        <ElSelect v-model="form.userStatus" class="w-[100%]">
          <ElOption
            v-for="item in USER_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="操作备注" prop="remark">
        <ElInput
          v-model="form.remark"
          type="textarea"
          :rows="4"
          maxlength="255"
          show-word-limit
          placeholder="请输入操作原因，例如：用户发布违规订单，后台禁用"
        />
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="primary" :loading="loading" @click="handleSubmit">确认修改</ElButton>
    </template>
  </ElDialog>
</template>
