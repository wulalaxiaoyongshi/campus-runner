<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  closeAdminOrderApi,
  forceCancelAdminOrderApi,
  forceCompleteAdminOrderApi,
  interveneAdminOrderApi
} from '@/api/adminOrder'
import type { AdminOrderPageVO, AdminOrderOperationVO, OrderDetailVO } from '@/api/adminOrder/types'
import {
  ORDER_OPERATION_CONFIG,
  ORDER_PAY_STATUS,
  type OrderOperationType,
  getOrderStatusText,
  getPayStatusText
} from '@/constants/adminOrder'
import { createRequestId } from '@/utils/requestId'

const props = defineProps<{
  modelValue: boolean
  order: AdminOrderPageVO | OrderDetailVO | null
  operationType: OrderOperationType
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'success', data: AdminOrderOperationVO): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const formRef = ref<FormInstance>()
const submitting = ref(false)
const requestId = ref('')

const form = reactive({
  reason: '',
  refundFlag: false
})

const config = computed(() => ORDER_OPERATION_CONFIG[props.operationType])

const rules = computed<FormRules>(() => ({
  reason: [
    { required: true, message: `请输入${config.value.reasonLabel}`, trigger: 'blur' },
    { max: 255, message: `${config.value.reasonLabel}长度不能超过255位`, trigger: 'blur' }
  ]
}))

const refundFlagDisabled = computed(() => props.order?.payStatus === ORDER_PAY_STATUS.PAID)

const ensureRequestId = () => {
  if (!requestId.value) {
    requestId.value = createRequestId()
  }
}

const clearRequestIdOnBusinessChange = () => {
  if (visible.value && !submitting.value) {
    requestId.value = ''
  }
}

const resetState = () => {
  form.reason = ''
  form.refundFlag = false
  requestId.value = ''
  submitting.value = false
  formRef.value?.clearValidate()
}

watch(
  () => props.modelValue,
  (value) => {
    if (value) {
      form.reason = ''
      form.refundFlag = props.order?.payStatus === ORDER_PAY_STATUS.PAID
      ensureRequestId()
      formRef.value?.clearValidate()
    } else {
      resetState()
    }
  }
)

watch(
  () => props.operationType,
  () => {
    if (visible.value) {
      resetState()
      form.refundFlag = props.order?.payStatus === ORDER_PAY_STATUS.PAID
      ensureRequestId()
    }
  }
)

const handleCancel = () => {
  visible.value = false
}

const submitOperation = () => {
  if (!props.order) {
    return Promise.reject(new Error('订单为空'))
  }

  ensureRequestId()

  if (props.operationType === 'intervene') {
    return interveneAdminOrderApi(props.order.orderId, {
      requestId: requestId.value,
      reason: form.reason.trim()
    })
  }

  if (props.operationType === 'forceCancel') {
    return forceCancelAdminOrderApi(props.order.orderId, {
      requestId: requestId.value,
      refundFlag: form.refundFlag,
      cancelReason: form.reason.trim()
    })
  }

  if (props.operationType === 'forceComplete') {
    return forceCompleteAdminOrderApi(props.order.orderId, {
      requestId: requestId.value,
      completeReason: form.reason.trim()
    })
  }

  return closeAdminOrderApi(props.order.orderId, {
    requestId: requestId.value,
    closeReason: form.reason.trim()
  })
}

const handleSubmit = async () => {
  if (!props.order || submitting.value) return

  await formRef.value?.validate()

  if (props.operationType === 'forceCancel' && props.order.payStatus === ORDER_PAY_STATUS.PAID) {
    form.refundFlag = true
  }

  try {
    await ElMessageBox.confirm(
      `确认对订单「${props.order.orderNo}」执行“${config.value.title}”吗？`,
      config.value.title,
      {
        confirmButtonText: config.value.confirmText,
        cancelButtonText: '取消',
        type: config.value.alertType === 'error' ? 'warning' : config.value.alertType
      }
    )
  } catch {
    return
  }

  submitting.value = true

  try {
    const res = await submitOperation()
    ElMessage.success(res.data?.operationDesc || `${config.value.title}成功`)
    requestId.value = ''
    visible.value = false
    emit('success', res.data)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" :title="config.title" width="560px" destroy-on-close>
    <ElAlert
      :type="config.alertType"
      :closable="false"
      show-icon
      :title="config.alertTitle"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="110px">
      <ElFormItem label="订单编号">
        <span>{{ order?.orderNo || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="当前状态">
        <span>{{ getOrderStatusText(order) }}</span>
      </ElFormItem>

      <ElFormItem label="支付状态">
        <span>{{ getPayStatusText(order) }}</span>
      </ElFormItem>

      <ElFormItem v-if="operationType === 'forceCancel'" label="退款处理">
        <ElCheckbox
          v-model="form.refundFlag"
          :disabled="refundFlagDisabled"
          @change="clearRequestIdOnBusinessChange"
        >
          已支付订单同步生成模拟退款记录
        </ElCheckbox>
      </ElFormItem>

      <ElFormItem :label="config.reasonLabel" prop="reason">
        <ElInput
          v-model="form.reason"
          type="textarea"
          :rows="4"
          maxlength="255"
          show-word-limit
          :placeholder="`请输入${config.reasonLabel}`"
          @input="clearRequestIdOnBusinessChange"
        />
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton :disabled="submitting" @click="handleCancel">取消</ElButton>
      <ElButton
        :type="operationType === 'forceComplete' ? 'success' : 'warning'"
        :loading="submitting"
        @click="handleSubmit"
      >
        {{ config.confirmText }}
      </ElButton>
    </template>
  </ElDialog>
</template>
