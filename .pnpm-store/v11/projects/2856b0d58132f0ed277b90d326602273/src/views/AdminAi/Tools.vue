<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { listAiTools, updateAiTool } from '@/api/adminAi'
import type { AiToolDefinitionVO, AiToolUpdateRequest } from '@/api/adminAi/types'
import {
  AI_ENABLED_OPTIONS,
  AI_TOOL_RISK_LEVEL_OPTIONS,
  formatJsonText,
  getEnabledTagType,
  getOptionLabel,
  getRiskLevelTagType,
  isValidJsonText
} from '@/constants/adminAi'
import { formatToDateTime } from '@/utils/dateUtil'
import { hasPermission } from '@/utils/permission'
import { createRequestId } from '@/utils/requestId'

const loading = ref(false)
const submitting = ref(false)
const tableData = ref<AiToolDefinitionVO[]>([])
const editVisible = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<AiToolDefinitionVO>({
  toolName: '',
  toolDesc: '',
  inputSchemaJson: '',
  riskLevel: 1,
  enabled: 0,
  timeoutSeconds: 10,
  rateLimitPerMinute: 60,
  remark: '',
  version: 0
})

const rules: FormRules = {
  toolDesc: [{ required: true, message: '工具描述不能为空', trigger: 'blur' }],
  inputSchemaJson: [
    { required: true, message: '工具入参Schema不能为空', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (!isValidJsonText(value)) {
          callback(new Error('inputSchemaJson必须是合法JSON'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  riskLevel: [{ required: true, message: '风险等级不能为空', trigger: 'change' }],
  enabled: [{ required: true, message: '启用状态不能为空', trigger: 'change' }],
  timeoutSeconds: [
    { required: true, type: 'number', min: 1, message: 'timeoutSeconds必须大于0', trigger: 'blur' }
  ],
  rateLimitPerMinute: [
    {
      required: true,
      type: 'number',
      min: 1,
      message: 'rateLimitPerMinute必须大于0',
      trigger: 'blur'
    }
  ]
}

const loadTools = async () => {
  if (!hasPermission('ai:tool:query')) {
    ElMessage.error('无AI工具查询权限')
    return
  }

  loading.value = true
  try {
    const res = await listAiTools()
    tableData.value = res.data || []
  } finally {
    loading.value = false
  }
}

const openEdit = (row: AiToolDefinitionVO) => {
  Object.assign(form, {
    ...row,
    inputSchemaJson: formatJsonText(row.inputSchemaJson),
    remark: row.remark || ''
  })
  editVisible.value = true
}

const buildPayload = (): AiToolUpdateRequest => ({
  requestId: `ai-tool-${createRequestId()}`,
  toolDesc: form.toolDesc,
  inputSchemaJson: form.inputSchemaJson,
  riskLevel: form.riskLevel,
  enabled: form.enabled,
  timeoutSeconds: form.timeoutSeconds,
  rateLimitPerMinute: form.rateLimitPerMinute,
  remark: form.remark || undefined,
  version: form.version
})

const submitEdit = async () => {
  if (!hasPermission('ai:tool:update')) {
    ElMessage.error('无AI工具修改权限')
    return
  }

  await formRef.value?.validate()

  if (form.enabled === 1 && form.riskLevel >= 3) {
    await ElMessageBox.confirm(
      '该工具为高风险工具，启用后可能被 AI 调用，请确认是否启用。',
      '高风险工具确认',
      {
        confirmButtonText: '确认启用',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  }

  submitting.value = true
  try {
    await updateAiTool(form.toolName, buildPayload())
    ElMessage.success('工具配置保存成功')
    editVisible.value = false
    await loadTools()
  } catch (error: any) {
    if (error?.code === 68203) {
      ElMessage.warning('数据已变化，请刷新后重试')
      await loadTools()
    }
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadTools()
})
</script>

<template>
  <div class="admin-ai-page">
    <ElCard shadow="never">
      <template #header>
        <div class="card-header">
          <span>AI工具白名单</span>
          <ElButton :loading="loading" @click="loadTools">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border>
        <ElTableColumn prop="toolName" label="工具名称" min-width="180" show-overflow-tooltip />
        <ElTableColumn prop="toolDesc" label="工具描述" min-width="220" show-overflow-tooltip />
        <ElTableColumn prop="riskLevel" label="风险等级" width="120">
          <template #default="{ row }">
            <ElTag :type="getRiskLevelTagType(row.riskLevel)">
              {{ row.riskLevelName || getOptionLabel(AI_TOOL_RISK_LEVEL_OPTIONS, row.riskLevel) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="enabled" label="启用状态" width="110">
          <template #default="{ row }">
            <ElTag :type="getEnabledTagType(row.enabled)">
              {{ row.enabledName || getOptionLabel(AI_ENABLED_OPTIONS, row.enabled) }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="timeoutSeconds" label="超时秒数" width="110" />
        <ElTableColumn prop="rateLimitPerMinute" label="每分钟限流" width="120" />
        <ElTableColumn prop="remark" label="备注" min-width="180" show-overflow-tooltip />
        <ElTableColumn prop="version" label="版本" width="80" />
        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">{{ formatToDateTime(row.createTime) || '-' }}</template>
        </ElTableColumn>
        <ElTableColumn prop="updateTime" label="更新时间" width="180">
          <template #default="{ row }">{{ formatToDateTime(row.updateTime) || '-' }}</template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('ai:tool:update')"
              link
              type="primary"
              @click="openEdit(row)"
            >
              编辑
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElCard>

    <ElDialog v-model="editVisible" title="编辑AI工具" width="860px" destroy-on-close>
      <ElForm ref="formRef" :model="form" :rules="rules" label-width="150px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :md="12">
            <ElFormItem label="toolName">
              <ElInput v-model="form.toolName" disabled />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="version">
              <ElInput :model-value="form.version" disabled />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24">
            <ElFormItem label="工具描述" prop="toolDesc">
              <ElInput v-model="form.toolDesc" maxlength="512" show-word-limit />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24">
            <ElFormItem label="入参Schema" prop="inputSchemaJson">
              <ElInput
                v-model="form.inputSchemaJson"
                type="textarea"
                :rows="10"
                placeholder="请输入合法 JSON Schema"
              />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="风险等级" prop="riskLevel">
              <ElSelect v-model="form.riskLevel" class="w-full">
                <ElOption
                  v-for="item in AI_TOOL_RISK_LEVEL_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="启用状态" prop="enabled">
              <ElSwitch v-model="form.enabled" :active-value="1" :inactive-value="0" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="超时秒数" prop="timeoutSeconds">
              <ElInputNumber v-model="form.timeoutSeconds" :min="1" :max="300" />
            </ElFormItem>
          </ElCol>
          <ElCol :xs="24" :md="12">
            <ElFormItem label="每分钟限流" prop="rateLimitPerMinute">
              <ElInputNumber v-model="form.rateLimitPerMinute" :min="1" :max="10000" />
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
        </ElRow>
      </ElForm>

      <template #footer>
        <ElButton :disabled="submitting" @click="editVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="submitting" @click="submitEdit">保存</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.admin-ai-page {
  padding: 16px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.w-full {
  width: 100%;
}
</style>
