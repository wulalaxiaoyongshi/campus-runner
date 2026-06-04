<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createAdminLocationApi } from '@/api/adminLocation'
import type { AdminLocationVO } from '@/api/adminLocation/types'
import type { CampusVO, SchoolVO } from '@/api/adminOrganization/types'
import {
  LOCATION_STATUS_OPTIONS,
  LOCATION_TYPE_OPTIONS,
  getOptionLabel
} from '@/constants/adminLocation'

const props = defineProps<{
  modelValue: boolean
  schoolList: SchoolVO[]
  campusList: CampusVO[]
  locationList: AdminLocationVO[]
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
  locationCode: '',
  locationName: '',
  locationType: 1,
  parentId: 0,
  addressDetail: '',
  openTime: '',
  closeTime: '',
  locationStatus: 1,
  sortNo: 0,
  remark: ''
})

const filteredCampusList = computed(() => {
  if (!form.schoolId) {
    return props.campusList
  }

  return props.campusList.filter((item) => item.schoolId === form.schoolId)
})

const filteredParentLocationList = computed(() => {
  return props.locationList.filter((item) => {
    if (form.schoolId && item.schoolId !== form.schoolId) {
      return false
    }

    if (form.campusId && item.campusId !== form.campusId) {
      return false
    }

    return true
  })
})

const rules: FormRules = {
  locationCode: [
    { required: true, message: '请输入地点编码', trigger: 'blur' },
    { max: 64, message: '地点编码长度不能超过64位', trigger: 'blur' },
    {
      pattern: /^[A-Z0-9_]+$/,
      message: '地点编码只能包含大写字母、数字和下划线',
      trigger: 'blur'
    }
  ],
  locationName: [
    { required: true, message: '请输入地点名称', trigger: 'blur' },
    { max: 128, message: '地点名称长度不能超过128位', trigger: 'blur' }
  ],
  locationType: [{ required: true, message: '请选择地点类型', trigger: 'change' }],
  locationStatus: [{ required: true, message: '请选择地点状态', trigger: 'change' }],
  sortNo: [{ required: true, message: '请输入排序号', trigger: 'blur' }],
  addressDetail: [{ max: 255, message: '详细地址长度不能超过255位', trigger: 'blur' }],
  remark: [{ max: 255, message: '备注长度不能超过255位', trigger: 'blur' }]
}

const resetForm = () => {
  form.schoolId = undefined
  form.campusId = undefined
  form.locationCode = ''
  form.locationName = ''
  form.locationType = 1
  form.parentId = 0
  form.addressDetail = ''
  form.openTime = ''
  form.closeTime = ''
  form.locationStatus = 1
  form.sortNo = 0
  form.remark = ''
  formRef.value?.clearValidate()
}

watch(
  () => props.modelValue,
  (value) => {
    if (value) {
      resetForm()
    }
  }
)

watch(
  () => form.schoolId,
  () => {
    form.campusId = undefined
    form.parentId = 0
  }
)

watch(
  () => form.campusId,
  () => {
    form.parentId = 0
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  await formRef.value?.validate()

  const locationCode = form.locationCode.trim().toUpperCase()
  const locationName = form.locationName.trim()

  if (form.openTime && form.closeTime && form.openTime >= form.closeTime) {
    ElMessage.error('开放时间必须早于关闭时间')
    return
  }

  loading.value = true
  try {
    await createAdminLocationApi({
      schoolId: form.schoolId,
      campusId: form.campusId,
      locationCode,
      locationName,
      locationType: form.locationType,
      parentId: form.parentId || 0,
      addressDetail: form.addressDetail || undefined,
      openTime: form.openTime || undefined,
      closeTime: form.closeTime || undefined,
      locationStatus: form.locationStatus,
      sortNo: Number(form.sortNo || 0),
      remark: form.remark || undefined
    })

    ElMessage.success('新增地点成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="新增地点" width="640px" destroy-on-close>
    <ElAlert
      type="info"
      :closable="false"
      show-icon
      title="地点编码创建后不建议修改，请使用大写字母、数字或下划线。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="110px">
      <ElFormItem label="学校">
        <ElSelect v-model="form.schoolId" clearable placeholder="默认当前学校" class="w-[100%]">
          <ElOption
            v-for="item in schoolList"
            :key="item.schoolId"
            :label="item.schoolName"
            :value="item.schoolId"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="校区">
        <ElSelect v-model="form.campusId" clearable placeholder="默认当前校区" class="w-[100%]">
          <ElOption
            v-for="item in filteredCampusList"
            :key="item.campusId"
            :label="item.campusName"
            :value="item.campusId"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="地点编码" prop="locationCode">
        <ElInput
          v-model="form.locationCode"
          clearable
          placeholder="例如 EXPRESS_STATION_1"
          @blur="form.locationCode = form.locationCode.trim().toUpperCase()"
        />
      </ElFormItem>

      <ElFormItem label="地点名称" prop="locationName">
        <ElInput v-model="form.locationName" clearable placeholder="请输入地点名称" />
      </ElFormItem>

      <ElFormItem label="地点类型" prop="locationType">
        <ElSelect v-model="form.locationType" class="w-[100%]">
          <ElOption
            v-for="item in LOCATION_TYPE_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="父级地点">
        <ElSelect v-model="form.parentId" class="w-[100%]">
          <ElOption label="无父级地点" :value="0" />
          <ElOption
            v-for="item in filteredParentLocationList"
            :key="item.locationId"
            :label="`${item.locationName}（${getOptionLabel(LOCATION_TYPE_OPTIONS, item.locationType)}）`"
            :value="item.locationId"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="详细地址" prop="addressDetail">
        <ElInput
          v-model="form.addressDetail"
          type="textarea"
          :rows="3"
          maxlength="255"
          show-word-limit
          placeholder="请输入详细地址"
        />
      </ElFormItem>

      <ElFormItem label="开放时间">
        <ElTimePicker
          v-model="form.openTime"
          value-format="HH:mm:ss"
          format="HH:mm:ss"
          clearable
          placeholder="请选择开放时间"
          class="w-[100%]"
        />
      </ElFormItem>

      <ElFormItem label="关闭时间">
        <ElTimePicker
          v-model="form.closeTime"
          value-format="HH:mm:ss"
          format="HH:mm:ss"
          clearable
          placeholder="请选择关闭时间"
          class="w-[100%]"
        />
      </ElFormItem>

      <ElFormItem label="状态" prop="locationStatus">
        <ElSelect v-model="form.locationStatus" class="w-[100%]">
          <ElOption
            v-for="item in LOCATION_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="排序号" prop="sortNo">
        <ElInputNumber v-model="form.sortNo" :min="0" class="w-[100%]" />
      </ElFormItem>

      <ElFormItem label="备注" prop="remark">
        <ElInput
          v-model="form.remark"
          type="textarea"
          :rows="3"
          maxlength="255"
          show-word-limit
          placeholder="请输入备注"
        />
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="primary" :loading="loading" @click="handleSubmit">确认新增</ElButton>
    </template>
  </ElDialog>
</template>
