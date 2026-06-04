<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { updateAdminRunnerStatusApi } from '@/api/adminRunner'
import type { AdminRunnerPageVO } from '@/api/adminRunner/types'
import {
  RUNNER_MANAGE_STATUS_OPTIONS,
  getOptionLabel,
  getRunnerStatusTagType
} from '@/constants/adminRunner'

const props = defineProps<{
  modelValue: boolean
  runner: AdminRunnerPageVO | null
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
  runnerStatus: 4,
  remark: ''
})

const rules: FormRules = {
  runnerStatus: [{ required: true, message: '请选择跑腿员状态', trigger: 'change' }],
  remark: [{ max: 255, message: '备注长度不能超过255位', trigger: 'blur' }]
}

const actionText = computed(() => {
  return form.runnerStatus === 4 ? '冻结' : '解冻'
})

watch(
  () => props.runner,
  (runner) => {
    if (!runner) return

    form.runnerStatus = runner.runnerStatus === 4 ? 2 : 4
    form.remark = runner.runnerStatus === 4 ? '申诉通过，恢复跑腿员资格' : '违规接单，冻结账号'
  },
  {
    immediate: true
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.runner) return

  await formRef.value?.validate()

  loading.value = true
  try {
    await updateAdminRunnerStatusApi(props.runner.runnerId, {
      runnerStatus: form.runnerStatus,
      remark: form.remark
    })

    ElMessage.success(`${actionText.value}跑腿员成功`)
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" :title="`${actionText}跑腿员`" width="520px" destroy-on-close>
    <ElAlert
      :type="form.runnerStatus === 4 ? 'warning' : 'success'"
      :closable="false"
      show-icon
      :title="
        form.runnerStatus === 4
          ? '冻结后，该跑腿员将不能继续接单。'
          : '解冻后，该跑腿员将恢复接单资格。'
      "
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="110px">
      <ElFormItem label="跑腿员ID">
        <span>{{ runner?.runnerId || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="真实姓名">
        <span>{{ runner?.realName || runner?.nickname || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="手机号">
        <span>{{ runner?.phone || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="当前状态">
        <ElTag :type="getRunnerStatusTagType(runner?.runnerStatus)">
          {{ getOptionLabel(RUNNER_MANAGE_STATUS_OPTIONS, runner?.runnerStatus) }}
        </ElTag>
      </ElFormItem>

      <ElFormItem label="修改后状态" prop="runnerStatus">
        <ElSelect v-model="form.runnerStatus" class="w-[100%]">
          <ElOption
            v-for="item in RUNNER_MANAGE_STATUS_OPTIONS"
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
          placeholder="请输入操作原因"
        />
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton
        :type="form.runnerStatus === 4 ? 'warning' : 'success'"
        :loading="loading"
        @click="handleSubmit"
      >
        确认{{ actionText }}
      </ElButton>
    </template>
  </ElDialog>
</template>
