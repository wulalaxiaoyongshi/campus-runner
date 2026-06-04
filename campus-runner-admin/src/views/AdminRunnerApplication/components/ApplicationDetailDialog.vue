<script setup lang="ts">
import { computed } from 'vue'
import type { AdminRunnerApplicationDetailVO } from '@/api/adminRunnerApplication/types'
import {
  RUNNER_APPLICATION_AUDIT_STATUS_OPTIONS,
  getAuditStatusTagType,
  getOptionLabel
} from '@/constants/adminRunner'
import { hasPermission } from '@/utils/permission'

const props = defineProps<{
  modelValue: boolean
  loading: boolean
  detail: AdminRunnerApplicationDetailVO | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'approve', detail: AdminRunnerApplicationDetailVO): void
  (e: 'reject', detail: AdminRunnerApplicationDetailVO): void
  (e: 'preview-student-card', fileId: number): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const handleApprove = () => {
  if (!props.detail) return
  emit('approve', props.detail)
}

const handleReject = () => {
  if (!props.detail) return
  emit('reject', props.detail)
}

const handlePreview = () => {
  if (!props.detail?.studentCardFileId) return
  emit('preview-student-card', props.detail.studentCardFileId)
}
</script>

<template>
  <ElDialog v-model="visible" title="跑腿员申请详情" width="760px" destroy-on-close>
    <div v-loading="loading">
      <ElDescriptions :column="2" border>
        <ElDescriptionsItem label="申请ID">
          {{ detail?.applicationId || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="申请单号">
          {{ detail?.applicationNo || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="用户ID">
          {{ detail?.userId || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="真实姓名">
          {{ detail?.realName || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="手机号">
          {{ detail?.phone || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="学号">
          {{ detail?.studentNo || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="学院">
          {{ detail?.college || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="宿舍楼">
          {{ detail?.dormLocationName || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="审核状态">
          <ElTag :type="getAuditStatusTagType(detail?.auditStatus)">
            {{ getOptionLabel(RUNNER_APPLICATION_AUDIT_STATUS_OPTIONS, detail?.auditStatus) }}
          </ElTag>
        </ElDescriptionsItem>

        <ElDescriptionsItem label="版本号">
          {{ detail?.version ?? '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="审核人">
          {{ detail?.auditUser || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="审核时间">
          {{ detail?.auditTime || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="拒绝原因" :span="2">
          {{ detail?.rejectReason || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="学生证照片" :span="2">
          <ElButton v-if="detail?.studentCardFileId" type="primary" link @click="handlePreview">
            预览学生证照片
          </ElButton>
          <span v-else>-</span>
        </ElDescriptionsItem>

        <ElDescriptionsItem label="申请时间">
          {{ detail?.createTime || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="更新时间">
          {{ detail?.updateTime || '-' }}
        </ElDescriptionsItem>
      </ElDescriptions>
    </div>

    <template #footer>
      <ElButton @click="visible = false">关闭</ElButton>

      <ElButton
        v-if="detail?.auditStatus === 0 && hasPermission('runner-application:approve')"
        type="success"
        @click="handleApprove"
      >
        审核通过
      </ElButton>

      <ElButton
        v-if="detail?.auditStatus === 0 && hasPermission('runner-application:reject')"
        type="danger"
        @click="handleReject"
      >
        审核拒绝
      </ElButton>
    </template>
  </ElDialog>
</template>
