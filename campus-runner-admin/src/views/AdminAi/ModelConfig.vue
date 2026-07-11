<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { getAiModelConfig, updateAiModelConfig } from '@/api/adminAi'
import type { AiModelConfigUpdateRequest, AiModelConfigVO } from '@/api/adminAi/types'
import {
  AI_ENABLED_OPTIONS,
  AI_PROFILE_OPTIONS,
  AI_PROVIDER_OPTIONS,
  getEnabledTagType,
  getOptionLabel
} from '@/constants/adminAi'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const loading = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const currentProfileCode = ref('customer_service')

const form = reactive<AiModelConfigVO>({
  profileCode: '',
  profileName: '',
  provider: '',
  chatModel: '',
  embeddingModel: '',
  temperature: 0.7,
  maxTokens: 2048,
  timeoutSeconds: 30,
  dailyQuota: 0,
  monthlyQuota: 0,
  enabled: 0,
  secretRef: '',
  remark: '',
  version: 0
})

const rules: FormRules = {
  profileName: [{ required: true, message: '配置名称不能为空', trigger: 'blur' }],
  provider: [{ required: true, message: '模型供应商不能为空', trigger: 'change' }],
  chatModel: [{ required: true, message: '聊天模型不能为空', trigger: 'blur' }],
  temperature: [
    { required: true, message: 'temperature不能为空', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        const numberValue = Number(value)
        if (Number.isNaN(numberValue) || numberValue < 0 || numberValue > 2) {
          callback(new Error('temperature必须在0到2之间'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  maxTokens: [
    { required: true, type: 'number', min: 1, message: 'maxTokens必须大于0', trigger: 'blur' }
  ],
  timeoutSeconds: [
    { required: true, type: 'number', min: 1, message: 'timeoutSeconds必须大于0', trigger: 'blur' }
  ],
  dailyQuota: [
    { required: true, type: 'number', min: 0, message: 'dailyQuota不能小于0', trigger: 'blur' }
  ],
  monthlyQuota: [
    { required: true, type: 'number', min: 0, message: 'monthlyQuota不能小于0', trigger: 'blur' }
  ],
  enabled: [{ required: true, message: '启用状态不能为空', trigger: 'change' }],
  secretRef: [
    { required: true, message: 'secretRef不能为空', trigger: 'blur' },
    {
      pattern: /^[A-Z0-9_]+$/,
      message: 'secretRef建议使用大写字母、数字和下划线',
      trigger: 'blur'
    }
  ]
}

const assignConfig = (data: AiModelConfigVO) => {
  Object.assign(form, {
    ...data,
    embeddingModel: data.embeddingModel || '',
    remark: data.remark || '',
    temperature: Number(data.temperature)
  })
}

const loadConfig = async () => {
  if (!hasPermission('ai:model-config:query')) {
    ElMessage.error('无AI模型配置查询权限')
    return
  }

  loading.value = true
  try {
    const res = await getAiModelConfig(currentProfileCode.value)
    assignConfig(res.data)
  } finally {
    loading.value = false
  }
}

const buildPayload = (): AiModelConfigUpdateRequest => ({
  requestId: `ai-model-config-${createRequestId()}`,
  profileName: form.profileName,
  provider: form.provider,
  chatModel: form.chatModel,
  embeddingModel: form.embeddingModel || undefined,
  temperature: form.temperature,
  maxTokens: form.maxTokens,
  timeoutSeconds: form.timeoutSeconds,
  dailyQuota: form.dailyQuota,
  monthlyQuota: form.monthlyQuota,
  enabled: form.enabled,
  secretRef: form.secretRef,
  remark: form.remark || undefined,
  version: form.version
})

const saveConfig = async () => {
  if (!hasPermission('ai:model-config:update')) {
    ElMessage.error('无AI模型配置修改权限')
    return
  }

  await formRef.value?.validate()

  saving.value = true
  try {
    await updateAiModelConfig(currentProfileCode.value, buildPayload())
    ElMessage.success('模型配置保存成功')
    await loadConfig()
  } catch (error: any) {
    if (error?.code === 68003) {
      ElMessage.warning('数据已变化，请刷新后重试')
      await loadConfig()
    }
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  loadConfig()
})
</script>

<template>
  <div class="admin-ai-page">
    <ElCard shadow="never" class="mb-16px">
      <div class="toolbar">
        <ElSpace>
          <span class="toolbar-label">配置场景</span>
          <ElSelect
            v-model="currentProfileCode"
            class="profile-select"
            :disabled="loading"
            @change="loadConfig"
          >
            <ElOption
              v-for="item in AI_PROFILE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </ElSelect>
          <ElTag :type="getEnabledTagType(form.enabled)">
            {{ form.enabledName || getOptionLabel(AI_ENABLED_OPTIONS, form.enabled) }}
          </ElTag>
        </ElSpace>
        <ElButton :loading="loading" @click="loadConfig">刷新</ElButton>
      </div>
    </ElCard>

    <ElCard shadow="never">
      <ElAlert
        class="mb-16px"
        type="warning"
        show-icon
        :closable="false"
        title="secretRef 是密钥引用名，不是真实 API Key。真实 API Key 应放在环境变量或配置中心，不要输入到后台页面。"
      />

      <ElForm ref="formRef" v-loading="loading" :model="form" :rules="rules" label-width="140px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :md="12">
            <ElFormItem label="profileCode">
              <ElInput v-model="form.profileCode" disabled />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="配置名称" prop="profileName">
              <ElInput v-model="form.profileName" maxlength="128" show-word-limit />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="供应商" prop="provider">
              <ElSelect v-model="form.provider" class="w-full">
                <ElOption
                  v-for="item in AI_PROVIDER_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="聊天模型" prop="chatModel">
              <ElInput v-model="form.chatModel" maxlength="128" show-word-limit />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="Embedding模型">
              <ElInput v-model="form.embeddingModel" maxlength="128" show-word-limit />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="temperature" prop="temperature">
              <ElInputNumber
                v-model="form.temperature"
                :min="0"
                :max="2"
                :step="0.1"
                :precision="2"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="maxTokens" prop="maxTokens">
              <ElInputNumber v-model="form.maxTokens" :min="1" :max="200000" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="超时秒数" prop="timeoutSeconds">
              <ElInputNumber v-model="form.timeoutSeconds" :min="1" :max="600" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="每日额度" prop="dailyQuota">
              <ElInputNumber v-model="form.dailyQuota" :min="0" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="每月额度" prop="monthlyQuota">
              <ElInputNumber v-model="form.monthlyQuota" :min="0" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="启用状态" prop="enabled">
              <ElSwitch v-model="form.enabled" :active-value="1" :inactive-value="0" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="secretRef" prop="secretRef">
              <ElInput v-model="form.secretRef" maxlength="128" show-word-limit />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24">
            <ElFormItem label="备注">
              <ElInput
                v-model="form.remark"
                type="textarea"
                :rows="3"
                maxlength="512"
                show-word-limit
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="version">
              <ElInput :model-value="form.version" disabled />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="更新时间">
              <ElInput :model-value="formatToDateTime(form.updateTime) || '-'" disabled />
            </ElFormItem>
          </ElCol>
        </ElRow>

        <ElFormItem>
          <ElButton
            v-if="hasPermission('ai:model-config:update')"
            type="primary"
            :loading="saving"
            @click="saveConfig"
          >
            保存配置
          </ElButton>
        </ElFormItem>
      </ElForm>
    </ElCard>
  </div>
</template>

<style scoped>
.admin-ai-page {
  padding: 16px;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.toolbar-label {
  color: var(--el-text-color-regular);
}

.profile-select {
  width: 240px;
}

.w-full {
  width: 100%;
}
</style>
