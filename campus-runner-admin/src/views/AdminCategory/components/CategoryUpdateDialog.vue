<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { updateAdminCategoryApi } from '@/api/adminCategory'
import type { AdminCategoryVO } from '@/api/adminCategory/types'
import { CATEGORY_STATUS_OPTIONS } from '@/constants/adminCategory'

const props = defineProps<{
  modelValue: boolean
  category: AdminCategoryVO | null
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
  categoryName: '',
  categoryIcon: '',
  minFee: 0,
  maxFee: 0,
  categoryStatus: 1,
  sortNo: 0,
  description: ''
})

const validateFeeRange = (_rule: unknown, _value: unknown, callback: (error?: Error) => void) => {
  if (Number(form.minFee) > Number(form.maxFee)) {
    callback(new Error('最低费用不能大于最高费用'))
    return
  }

  callback()
}

const rules: FormRules = {
  categoryName: [
    { required: true, message: '请输入分类名称', trigger: 'blur' },
    { max: 64, message: '分类名称长度不能超过64位', trigger: 'blur' }
  ],
  categoryIcon: [{ max: 512, message: '分类图标长度不能超过512位', trigger: 'blur' }],
  minFee: [
    { required: true, message: '请输入最低费用', trigger: 'blur' },
    { validator: validateFeeRange, trigger: 'blur' }
  ],
  maxFee: [
    { required: true, message: '请输入最高费用', trigger: 'blur' },
    { validator: validateFeeRange, trigger: 'blur' }
  ],
  categoryStatus: [{ required: true, message: '请选择分类状态', trigger: 'change' }],
  sortNo: [{ required: true, message: '请输入排序号', trigger: 'blur' }],
  description: [{ max: 255, message: '分类说明长度不能超过255位', trigger: 'blur' }]
}

watch(
  () => props.category,
  (category) => {
    if (!category) return

    form.categoryName = category.categoryName || ''
    form.categoryIcon = category.categoryIcon || ''
    form.minFee = Number(category.minFee || 0)
    form.maxFee = Number(category.maxFee || 0)
    form.categoryStatus = category.categoryStatus
    form.sortNo = category.sortNo
    form.description = category.description || ''
  },
  {
    immediate: true
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.category) return

  await formRef.value?.validate()

  loading.value = true
  try {
    await updateAdminCategoryApi(props.category.categoryId, {
      categoryName: form.categoryName.trim(),
      categoryIcon: form.categoryIcon || undefined,
      minFee: Number(form.minFee),
      maxFee: Number(form.maxFee),
      categoryStatus: form.categoryStatus,
      sortNo: Number(form.sortNo),
      description: form.description || undefined
    })

    ElMessage.success('修改分类成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="修改分类" width="620px" destroy-on-close>
    <ElAlert
      type="info"
      :closable="false"
      show-icon
      title="分类编码、学校、校区不允许在此处修改。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="110px">
      <ElFormItem label="分类ID">
        <span>{{ category?.categoryId || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="分类编码">
        <span>{{ category?.categoryCode || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="分类名称" prop="categoryName">
        <ElInput v-model="form.categoryName" clearable placeholder="请输入分类名称" />
      </ElFormItem>

      <ElFormItem label="图标URL" prop="categoryIcon">
        <ElInput v-model="form.categoryIcon" clearable placeholder="请输入分类图标URL，可为空" />
      </ElFormItem>

      <ElFormItem label="最低费用" prop="minFee">
        <ElInputNumber v-model="form.minFee" :min="0" :precision="2" :step="1" class="w-[100%]" />
      </ElFormItem>

      <ElFormItem label="最高费用" prop="maxFee">
        <ElInputNumber v-model="form.maxFee" :min="0" :precision="2" :step="1" class="w-[100%]" />
      </ElFormItem>

      <ElFormItem label="状态" prop="categoryStatus">
        <ElSelect v-model="form.categoryStatus" class="w-[100%]">
          <ElOption
            v-for="item in CATEGORY_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="排序号" prop="sortNo">
        <ElInputNumber v-model="form.sortNo" :min="0" :step="1" class="w-[100%]" />
      </ElFormItem>

      <ElFormItem label="分类说明" prop="description">
        <ElInput
          v-model="form.description"
          type="textarea"
          :rows="3"
          maxlength="255"
          show-word-limit
          placeholder="请输入分类说明"
        />
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="primary" :loading="loading" @click="handleSubmit">确认修改</ElButton>
    </template>
  </ElDialog>
</template>
