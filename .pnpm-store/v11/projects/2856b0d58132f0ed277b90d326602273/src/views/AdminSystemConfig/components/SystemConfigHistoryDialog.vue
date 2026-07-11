<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getSystemConfigHistoryListApi } from '@/api/adminSystemConfig'
import type { SystemConfigHistoryVO, SystemConfigVO } from '@/api/adminSystemConfig/types'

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
const historyList = ref<SystemConfigHistoryVO[]>([])

const loadHistoryList = async () => {
  if (!props.config) return

  loading.value = true
  try {
    const res = await getSystemConfigHistoryListApi(props.config.configKey, {
      schoolId: props.config.schoolId,
      campusId: props.config.campusId
    })

    historyList.value = res.data || []
  } catch (error) {
    console.error('查询配置历史失败：', error)
    ElMessage.error('查询配置历史失败')
  } finally {
    loading.value = false
  }
}

watch(
  () => props.modelValue,
  (value) => {
    if (value) {
      loadHistoryList()
    } else {
      historyList.value = []
    }
  }
)
</script>

<template>
  <ElDialog v-model="visible" title="配置变更历史" width="960px" destroy-on-close>
    <ElAlert
      v-if="config"
      type="info"
      :closable="false"
      show-icon
      :title="`当前配置：${config.configKey}`"
      class="mb-16px"
    />

    <ElTable v-loading="loading" :data="historyList" border>
      <ElTableColumn prop="historyId" label="历史ID" width="90" />

      <ElTableColumn prop="operatorName" label="操作人" width="130">
        <template #default="{ row }">
          {{ row.operatorName || row.operatorId || '-' }}
        </template>
      </ElTableColumn>

      <ElTableColumn prop="oldValue" label="修改前" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">
          {{ row.oldValue || '-' }}
        </template>
      </ElTableColumn>

      <ElTableColumn prop="newValue" label="修改后" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">
          {{ row.newValue || '-' }}
        </template>
      </ElTableColumn>

      <ElTableColumn prop="changeReason" label="修改原因" min-width="220" show-overflow-tooltip>
        <template #default="{ row }">
          {{ row.changeReason || '-' }}
        </template>
      </ElTableColumn>

      <ElTableColumn prop="createTime" label="修改时间" width="180">
        <template #default="{ row }">
          {{ row.createTime || '-' }}
        </template>
      </ElTableColumn>
    </ElTable>

    <template #footer>
      <ElButton @click="visible = false">关闭</ElButton>
    </template>
  </ElDialog>
</template>
