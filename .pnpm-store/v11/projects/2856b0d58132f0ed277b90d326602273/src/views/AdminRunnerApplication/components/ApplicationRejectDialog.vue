<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { rejectAdminRunnerApplicationApi } from '@/api/adminRunnerApplication'
import type {
  AdminRunnerApplicationDetailVO,
  AdminRunnerApplicationPageVO
} from '@/api/adminRunnerApplication/types'

const props = defineProps<{
  modelValue: boolean
  application: AdminRunnerApplicationPageVO | AdminRunnerApplicationDetailVO | null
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
  rejectReason: ''
})

const rules: FormRules = {
  rejectReason: [
    { required: true, message: '请输入拒绝原因', trigger: 'blur' },
    { max: 255, message: '拒绝原因长度不能超过255位', trigger: 'blur' }
  ]
}

watch(
  () => props.application,
  () => {
    form.rejectReason = ''
  },
  {
    immediate: true
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.application) return

  await formRef.value?.validate()

  loading.value = true
  try {
    await rejectAdminRunnerApplicationApi(props.application.applicationId, {
      rejectReason: form.rejectReason
    })

    ElMessage.success('审核拒绝成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="审核拒绝" width="520px" destroy-on-close>
    <ElAlert
      type="warning"
      :closable="false"
      show-icon
      title="审核拒绝后，用户可以重新提交跑腿员申请。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="100px">
      <ElFormItem label="申请单号">
        <span>{{ application?.applicationNo || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="真实姓名">
        <span>{{ application?.realName || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="手机号">
        <span>{{ application?.phone || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="拒绝原因" prop="rejectReason">
        <ElInput
          v-model="form.rejectReason"
          type="textarea"
          :rows="4"
          maxlength="255"
          show-word-limit
          placeholder="请输入拒绝原因，例如：学生证照片不清晰"
        />
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="danger" :loading="loading" @click="handleSubmit"> 确认拒绝 </ElButton>
    </template>
  </ElDialog>
</template>
