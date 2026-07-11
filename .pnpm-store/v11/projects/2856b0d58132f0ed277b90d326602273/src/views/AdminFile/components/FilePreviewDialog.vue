<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { previewAdminFileApi } from '@/api/adminFile'
import type { AdminFileVO } from '@/api/adminFile/types'
import { formatFileSize, isImageMimeType, isPdfMimeType } from '@/constants/adminFile'

const props = defineProps<{
  modelValue: boolean
  file: AdminFileVO | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const loading = ref(false)
const objectUrl = ref('')
const currentMimeType = ref('')

const revokeObjectUrl = () => {
  if (objectUrl.value) {
    URL.revokeObjectURL(objectUrl.value)
    objectUrl.value = ''
  }
}

/**
 * 从 Axios headers 中安全读取 content-type。
 *
 * Axios v1 的 header 值类型比较宽：
 * string | number | true | string[] | AxiosHeaders
 *
 * Blob 的 type 只能接收 string，所以这里必须做类型收窄。
 */
const getResponseContentType = (headerValue: unknown, fallback?: string): string => {
  if (typeof headerValue === 'string' && headerValue) {
    return headerValue
  }

  if (Array.isArray(headerValue) && typeof headerValue[0] === 'string') {
    return headerValue[0]
  }

  return fallback || 'application/octet-stream'
}

const loadPreview = async () => {
  if (!props.file) return

  revokeObjectUrl()

  loading.value = true
  try {
    const response = await previewAdminFileApi(props.file.fileId)

    const contentType = getResponseContentType(
      response.headers?.['content-type'],
      props.file.mimeType
    )

    currentMimeType.value = contentType

    const blob = new Blob([response.data], {
      type: contentType
    })

    objectUrl.value = URL.createObjectURL(blob)
  } catch (error) {
    ElMessage.error('文件预览失败')
  } finally {
    loading.value = false
  }
}

watch(
  () => props.modelValue,
  (value) => {
    if (value) {
      loadPreview()
    } else {
      revokeObjectUrl()
    }
  }
)

onBeforeUnmount(() => {
  revokeObjectUrl()
})

const handleDownload = () => {
  if (!objectUrl.value || !props.file) return

  const link = document.createElement('a')
  link.href = objectUrl.value
  link.download = props.file.originalName || `file-${props.file.fileId}`
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
}
</script>

<template>
  <ElDialog v-model="visible" title="文件预览" width="860px" destroy-on-close>
    <ElDescriptions :column="2" border class="mb-16px">
      <ElDescriptionsItem label="文件ID">
        {{ file?.fileId || '-' }}
      </ElDescriptionsItem>

      <ElDescriptionsItem label="文件名">
        {{ file?.originalName || '-' }}
      </ElDescriptionsItem>

      <ElDescriptionsItem label="MIME">
        {{ currentMimeType || file?.mimeType || '-' }}
      </ElDescriptionsItem>

      <ElDescriptionsItem label="文件大小">
        {{ formatFileSize(file?.fileSize) }}
      </ElDescriptionsItem>
    </ElDescriptions>

    <div v-loading="loading" class="preview-container">
      <ElEmpty v-if="!loading && !objectUrl" description="暂无可预览内容" />

      <img
        v-else-if="isImageMimeType(currentMimeType || file?.mimeType)"
        :src="objectUrl"
        class="preview-image"
        alt="文件预览"
      />

      <iframe
        v-else-if="isPdfMimeType(currentMimeType || file?.mimeType)"
        :src="objectUrl"
        class="preview-iframe"
      ></iframe>

      <ElResult v-else icon="info" title="该文件类型不支持在线预览">
        <template #sub-title>
          <span>可以点击下方按钮下载查看</span>
        </template>
      </ElResult>
    </div>

    <template #footer>
      <ElButton @click="visible = false">关闭</ElButton>
      <ElButton type="primary" :disabled="!objectUrl" @click="handleDownload">下载文件</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.preview-container {
  min-height: 420px;
  border: 1px solid var(--el-border-color);
  border-radius: 4px;
  padding: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.preview-image {
  max-width: 100%;
  max-height: 620px;
  object-fit: contain;
}

.preview-iframe {
  width: 100%;
  height: 620px;
  border: none;
}
</style>
