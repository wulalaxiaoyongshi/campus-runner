<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { approveAdminRunnerApplicationApi } from '@/api/adminRunnerApplication'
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
  remark: ''
})

const rules: FormRules = {
  remark: [{ max: 255, message: '备注长度不能超过255位', trigger: 'blur' }]
}

watch(
  () => props.application,
  () => {
    form.remark = '资料真实，审核通过'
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
    await approveAdminRunnerApplicationApi(props.application.applicationId, {
      remark: form.remark
    })

    ElMessage.success('审核通过成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="审核通过" width="520px" destroy-on-close>
    <ElAlert
      type="success"
      :closable="false"
      show-icon
      title="审核通过后，该用户将成为已认证跑腿员。"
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

      <ElFormItem label="审核备注" prop="remark">
        <ElInput
          v-model="form.remark"
          type="textarea"
          :rows="4"
          maxlength="255"
          show-word-limit
          placeholder="请输入审核备注，可为空"
        />
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="success" :loading="loading" @click="handleSubmit"> 确认通过 </ElButton>
    </template>
  </ElDialog>
</template>
