<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { updateCampusApi } from '@/api/adminOrganization'
import type { CampusVO } from '@/api/adminOrganization/types'
import { ORG_STATUS_OPTIONS } from '@/constants/adminOrganization'

const props = defineProps<{
  modelValue: boolean
  campus: CampusVO | null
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
  campusName: '',
  addressDetail: '',
  campusStatus: 1
})

const rules: FormRules = {
  campusName: [
    { required: true, message: '请输入校区名称', trigger: 'blur' },
    { min: 2, max: 128, message: '校区名称长度必须在2到128位之间', trigger: 'blur' }
  ],
  addressDetail: [{ max: 255, message: '详细地址长度不能超过255位', trigger: 'blur' }],
  campusStatus: [{ required: true, message: '请选择校区状态', trigger: 'change' }]
}

watch(
  () => props.campus,
  (campus) => {
    if (!campus) return

    form.campusName = campus.campusName || ''
    form.addressDetail = ''
    form.campusStatus = campus.campusStatus
  },
  {
    immediate: true
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.campus) return

  await formRef.value?.validate()

  loading.value = true
  try {
    await updateCampusApi(props.campus.campusId, {
      campusName: form.campusName.trim(),
      addressDetail: form.addressDetail || undefined,
      campusStatus: form.campusStatus
    })

    ElMessage.success('校区信息修改成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="修改校区信息" width="560px" destroy-on-close>
    <ElAlert
      type="info"
      :closable="false"
      show-icon
      title="校区编码和所属学校不允许在此处修改。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="100px">
      <ElFormItem label="校区ID">
        <span>{{ campus?.campusId || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="学校ID">
        <span>{{ campus?.schoolId || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="校区编码">
        <span>{{ campus?.campusCode || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="校区名称" prop="campusName">
        <ElInput v-model="form.campusName" clearable placeholder="请输入校区名称" />
      </ElFormItem>

      <ElFormItem label="详细地址" prop="addressDetail">
        <ElInput
          v-model="form.addressDetail"
          type="textarea"
          :rows="3"
          maxlength="255"
          show-word-limit
          placeholder="请输入校区详细地址"
        />
      </ElFormItem>

      <ElFormItem label="校区状态" prop="campusStatus">
        <ElSelect v-model="form.campusStatus" class="w-[100%]">
          <ElOption
            v-for="item in ORG_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </ElSelect>
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="primary" :loading="loading" @click="handleSubmit">确认修改</ElButton>
    </template>
  </ElDialog>
</template>
