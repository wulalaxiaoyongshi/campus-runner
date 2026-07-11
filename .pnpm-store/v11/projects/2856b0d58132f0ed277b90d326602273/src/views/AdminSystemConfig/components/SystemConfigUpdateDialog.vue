<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { updateSystemConfigApi } from '@/api/adminSystemConfig'
import type { SystemConfigVO } from '@/api/adminSystemConfig/types'
import {
  SYSTEM_CONFIG_TYPE_OPTIONS,
  getOptionLabel,
  validateConfigValueByType
} from '@/constants/adminSystemConfig'

const props = defineProps<{
  modelValue: boolean
  config: SystemConfigVO | null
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
  configValue: '',
  changeReason: ''
})

const rules: FormRules = {
  configValue: [
    { required: true, message: '请输入配置值', trigger: 'blur' },
    { max: 1000, message: '配置值长度不能超过1000位', trigger: 'blur' }
  ],
  changeReason: [{ max: 255, message: '修改原因长度不能超过255位', trigger: 'blur' }]
}

watch(
  () => props.config,
  (config) => {
    if (!config) return

    form.configValue = config.configValue || ''
    form.changeReason = ''
    formRef.value?.clearValidate()
  },
  {
    immediate: true
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.config) return

  if (props.config.editableFlag !== 1) {
    ElMessage.error('该配置不允许编辑')
    return
  }

  if (props.config.configStatus !== 1) {
    ElMessage.error('该配置已禁用，不能修改')
    return
  }

  await formRef.value?.validate()

  const validateMessage = validateConfigValueByType(props.config.configType, form.configValue)

  if (validateMessage) {
    ElMessage.error(validateMessage)
    return
  }

  loading.value = true
  try {
    await updateSystemConfigApi(
      props.config.configKey,
      {
        configValue: form.configValue.trim(),
        changeReason: form.changeReason || undefined
      },
      {
        schoolId: props.config.schoolId,
        campusId: props.config.campusId
      }
    )

    ElMessage.success('系统配置修改成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="修改系统配置" width="680px" destroy-on-close>
    <ElAlert
      type="warning"
      :closable="false"
      show-icon
      title="系统配置会影响业务规则，修改后会记录变更历史。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="110px">
      <ElFormItem label="配置键">
        <span>{{ config?.configKey || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="配置名称">
        <span>{{ config?.configName || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="配置类型">
        <span>{{ getOptionLabel(SYSTEM_CONFIG_TYPE_OPTIONS, config?.configType) }}</span>
      </ElFormItem>

      <ElFormItem label="原配置值">
        <pre class="old-value">{{ config?.configValue || '-' }}</pre>
      </ElFormItem>

      <ElFormItem label="新配置值" prop="configValue">
        <ElInput
          v-if="config?.configType === 4"
          v-model="form.configValue"
          type="textarea"
          :rows="8"
          maxlength="1000"
          show-word-limit
          placeholder="请输入合法 JSON"
        />

        <ElSelect
          v-else-if="config?.configType === 3"
          v-model="form.configValue"
          placeholder="请选择布尔值"
          class="w-[100%]"
        >
          <ElOption label="true" value="true" />
          <ElOption label="false" value="false" />
          <ElOption label="1" value="1" />
          <ElOption label="0" value="0" />
        </ElSelect>

        <ElInput
          v-else
          v-model="form.configValue"
          maxlength="1000"
          show-word-limit
          placeholder="请输入配置值"
        />
      </ElFormItem>

      <ElFormItem label="修改原因" prop="changeReason">
        <ElInput
          v-model="form.changeReason"
          type="textarea"
          :rows="4"
          maxlength="255"
          show-word-limit
          placeholder="请输入修改原因，例如：运营调整最低跑腿费"
        />
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="primary" :loading="loading" @click="handleSubmit">确认修改</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.old-value {
  white-space: pre-wrap;
  word-break: break-all;
  margin: 0;
  font-family: inherit;
  color: var(--el-text-color-regular);
}
</style>
