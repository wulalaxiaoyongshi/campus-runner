<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getSystemConfigDetailApi } from '@/api/adminSystemConfig'
import type { SystemConfigDetailVO, SystemConfigVO } from '@/api/adminSystemConfig/types'
import {
  SYSTEM_CONFIG_EDITABLE_OPTIONS,
  SYSTEM_CONFIG_STATUS_OPTIONS,
  SYSTEM_CONFIG_TYPE_OPTIONS,
  getConfigStatusTagType,
  getConfigTypeTagType,
  getEditableTagType,
  getOptionLabel
} from '@/constants/adminSystemConfig'

const props = defineProps<{
  modelValue: boolean
  config: SystemConfigVO | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const loading = ref(false)
const detail = ref<SystemConfigDetailVO | null>(null)

const loadDetail = async () => {
  if (!props.config) return

  loading.value = true
  try {
    const res = await getSystemConfigDetailApi(props.config.configKey, {
      schoolId: props.config.schoolId,
      campusId: props.config.campusId
    })

    detail.value = res.data
  } catch (error) {
    console.error('查询配置详情失败：', error)
    ElMessage.error('查询配置详情失败')
  } finally {
    loading.value = false
  }
}

watch(
  () => props.modelValue,
  (value) => {
    if (value) {
      loadDetail()
    } else {
      detail.value = null
    }
  }
)
</script>

<template>
  <ElDialog v-model="visible" title="配置详情" width="760px" destroy-on-close>
    <div v-loading="loading">
      <ElDescriptions v-if="detail" :column="2" border>
        <ElDescriptionsItem label="配置ID">
          {{ detail.configId }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="学校/校区">
          {{ detail.schoolId }} / {{ detail.campusId }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="配置键" :span="2">
          {{ detail.configKey }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="配置名称">
          {{ detail.configName }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="配置分组">
          {{ detail.configGroup }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="配置类型">
          <ElTag :type="getConfigTypeTagType(detail.configType)">
            {{ getOptionLabel(SYSTEM_CONFIG_TYPE_OPTIONS, detail.configType) }}
          </ElTag>
        </ElDescriptionsItem>

        <ElDescriptionsItem label="配置状态">
          <ElTag :type="getConfigStatusTagType(detail.configStatus)">
            {{ getOptionLabel(SYSTEM_CONFIG_STATUS_OPTIONS, detail.configStatus) }}
          </ElTag>
        </ElDescriptionsItem>

        <ElDescriptionsItem label="是否可编辑">
          <ElTag :type="getEditableTagType(detail.editableFlag)">
            {{ getOptionLabel(SYSTEM_CONFIG_EDITABLE_OPTIONS, detail.editableFlag) }}
          </ElTag>
        </ElDescriptionsItem>

        <ElDescriptionsItem label="更新时间">
          {{ detail.updateTime || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="配置值" :span="2">
          <pre class="value-pre">{{ detail.configValue }}</pre>
        </ElDescriptionsItem>

        <ElDescriptionsItem label="配置说明" :span="2">
          {{ detail.description || '-' }}
        </ElDescriptionsItem>
      </ElDescriptions>

      <ElEmpty v-else-if="!loading" description="暂无配置详情" />
    </div>

    <template #footer>
      <ElButton @click="visible = false">关闭</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.value-pre {
  white-space: pre-wrap;
  word-break: break-all;
  margin: 0;
  font-family: inherit;
}
</style>
