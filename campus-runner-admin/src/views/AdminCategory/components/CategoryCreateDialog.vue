<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createAdminCategoryApi } from '@/api/adminCategory'
import type { CampusVO, SchoolVO } from '@/api/adminOrganization/types'
import { CATEGORY_STATUS_OPTIONS } from '@/constants/adminCategory'

const props = defineProps<{
  modelValue: boolean
  schoolList: SchoolVO[]
  campusList: CampusVO[]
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
  schoolId: undefined as number | undefined,
  campusId: undefined as number | undefined,
  categoryCode: '',
  categoryName: '',
  categoryIcon: '',
  minFee: 3,
  maxFee: 50,
  categoryStatus: 1,
  sortNo: 0,
  description: ''
})

const filteredCampusList = computed(() => {
  if (!form.schoolId) {
    return props.campusList
  }

  return props.campusList.filter((item) => item.schoolId === form.schoolId)
})

const validateFeeRange = (_rule: unknown, _value: unknown, callback: (error?: Error) => void) => {
  if (form.minFee === undefined || form.maxFee === undefined) {
    callback(new Error('请输入最低费用和最高费用'))
    return
  }

  if (Number(form.minFee) > Number(form.maxFee)) {
    callback(new Error('最低费用不能大于最高费用'))
    return
  }

  callback()
}

const rules: FormRules = {
  categoryCode: [
    { required: true, message: '请输入分类编码', trigger: 'blur' },
    { max: 64, message: '分类编码长度不能超过64位', trigger: 'blur' },
    {
      pattern: /^[A-Z0-9_]+$/,
      message: '分类编码只能包含大写字母、数字和下划线',
      trigger: 'blur'
    }
  ],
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
  () => form.schoolId,
  () => {
    if (
      form.campusId &&
      !filteredCampusList.value.some((item) => item.campusId === form.campusId)
    ) {
      form.campusId = undefined
    }
  }
)

watch(
  () => props.modelValue,
  (value) => {
    if (!value) return

    form.schoolId = undefined
    form.campusId = undefined
    form.categoryCode = ''
    form.categoryName = ''
    form.categoryIcon = ''
    form.minFee = 3
    form.maxFee = 50
    form.categoryStatus = 1
    form.sortNo = 0
    form.description = ''
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  await formRef.value?.validate()

  loading.value = true
  try {
    await createAdminCategoryApi({
      schoolId: form.schoolId,
      campusId: form.campusId,
      categoryCode: form.categoryCode.trim().toUpperCase(),
      categoryName: form.categoryName.trim(),
      categoryIcon: form.categoryIcon || undefined,
      minFee: Number(form.minFee),
      maxFee: Number(form.maxFee),
      categoryStatus: form.categoryStatus,
      sortNo: Number(form.sortNo),
      description: form.description || undefined
    })

    ElMessage.success('新增分类成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="新增分类" width="620px" destroy-on-close>
    <ElAlert
      type="info"
      :closable="false"
      show-icon
      title="普通管理员无需选择学校和校区，后端会自动使用当前管理员所属学校校区。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="110px">
      <ElFormItem label="学校">
        <ElSelect v-model="form.schoolId" clearable placeholder="请选择学校" class="w-[100%]">
          <ElOption
            v-for="item in schoolList"
            :key="item.schoolId"
            :label="item.schoolName"
            :value="item.schoolId"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="校区">
        <ElSelect v-model="form.campusId" clearable placeholder="请选择校区" class="w-[100%]">
          <ElOption
            v-for="item in filteredCampusList"
            :key="item.campusId"
            :label="item.campusName"
            :value="item.campusId"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="分类编码" prop="categoryCode">
        <ElInput v-model="form.categoryCode" clearable placeholder="例如 EXPRESS、TAKEOUT、PRINT" />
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
      <ElButton type="primary" :loading="loading" @click="handleSubmit">确认新增</ElButton>
    </template>
  </ElDialog>
</template>
