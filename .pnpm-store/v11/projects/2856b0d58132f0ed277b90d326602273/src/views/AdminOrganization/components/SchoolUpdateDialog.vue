<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { updateSchoolApi } from '@/api/adminOrganization'
import type { SchoolVO } from '@/api/adminOrganization/types'
import { ORG_STATUS_OPTIONS } from '@/constants/adminOrganization'

const props = defineProps<{
  modelValue: boolean
  school: SchoolVO | null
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
  schoolName: '',
  province: '',
  city: '',
  addressDetail: '',
  schoolStatus: 1
})

const rules: FormRules = {
  schoolName: [
    { required: true, message: '请输入学校名称', trigger: 'blur' },
    { min: 2, max: 128, message: '学校名称长度必须在2到128位之间', trigger: 'blur' }
  ],
  province: [{ max: 64, message: '省份长度不能超过64位', trigger: 'blur' }],
  city: [{ max: 64, message: '城市长度不能超过64位', trigger: 'blur' }],
  addressDetail: [{ max: 255, message: '详细地址长度不能超过255位', trigger: 'blur' }],
  schoolStatus: [{ required: true, message: '请选择学校状态', trigger: 'change' }]
}

watch(
  () => props.school,
  (school) => {
    if (!school) return

    form.schoolName = school.schoolName || ''
    form.province = ''
    form.city = ''
    form.addressDetail = ''
    form.schoolStatus = school.schoolStatus
  },
  {
    immediate: true
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.school) return

  await formRef.value?.validate()

  loading.value = true
  try {
    await updateSchoolApi(props.school.schoolId, {
      schoolName: form.schoolName.trim(),
      province: form.province || undefined,
      city: form.city || undefined,
      addressDetail: form.addressDetail || undefined,
      schoolStatus: form.schoolStatus
    })

    ElMessage.success('学校信息修改成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="修改学校信息" width="560px" destroy-on-close>
    <ElAlert
      type="info"
      :closable="false"
      show-icon
      title="学校编码不允许在此处修改。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="100px">
      <ElFormItem label="学校ID">
        <span>{{ school?.schoolId || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="学校编码">
        <span>{{ school?.schoolCode || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="学校名称" prop="schoolName">
        <ElInput v-model="form.schoolName" clearable placeholder="请输入学校名称" />
      </ElFormItem>

      <ElFormItem label="省份" prop="province">
        <ElInput v-model="form.province" clearable placeholder="请输入省份" />
      </ElFormItem>

      <ElFormItem label="城市" prop="city">
        <ElInput v-model="form.city" clearable placeholder="请输入城市" />
      </ElFormItem>

      <ElFormItem label="详细地址" prop="addressDetail">
        <ElInput
          v-model="form.addressDetail"
          type="textarea"
          :rows="3"
          maxlength="255"
          show-word-limit
          placeholder="请输入学校详细地址"
        />
      </ElFormItem>

      <ElFormItem label="学校状态" prop="schoolStatus">
        <ElSelect v-model="form.schoolStatus" class="w-[100%]">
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
