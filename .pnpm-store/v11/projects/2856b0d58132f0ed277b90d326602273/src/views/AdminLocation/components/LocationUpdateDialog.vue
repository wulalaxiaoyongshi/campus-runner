<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { updateAdminLocationApi } from '@/api/adminLocation'
import type { AdminLocationVO } from '@/api/adminLocation/types'
import {
  LOCATION_STATUS_OPTIONS,
  LOCATION_TYPE_OPTIONS,
  getOptionLabel
} from '@/constants/adminLocation'

const props = defineProps<{
  modelValue: boolean
  location: AdminLocationVO | null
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

const parentLocationList = computed(() => {
  if (!props.location) {
    return []
  }

  return props.locationList.filter((item) => {
    return (
      item.locationId !== props.location?.locationId &&
      item.schoolId === props.location?.schoolId &&
      item.campusId === props.location?.campusId
    )
  })
})

const rules: FormRules = {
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

watch(
  () => props.location,
  (location) => {
    if (!location) return

    form.locationName = location.locationName || ''
    form.locationType = location.locationType
    form.parentId = location.parentId || 0
    form.addressDetail = location.addressDetail || ''
    form.openTime = location.openTime || ''
    form.closeTime = location.closeTime || ''
    form.locationStatus = location.locationStatus
    form.sortNo = location.sortNo || 0
    form.remark = location.remark || ''
    formRef.value?.clearValidate()
  },
  {
    immediate: true
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  if (!props.location) return

  await formRef.value?.validate()

  if (form.openTime && form.closeTime && form.openTime >= form.closeTime) {
    ElMessage.error('开放时间必须早于关闭时间')
    return
  }

  loading.value = true
  try {
    await updateAdminLocationApi(props.location.locationId, {
      locationName: form.locationName.trim(),
      locationType: form.locationType,
      parentId: form.parentId || 0,
      addressDetail: form.addressDetail,
      openTime: form.openTime,
      closeTime: form.closeTime,
      locationStatus: form.locationStatus,
      sortNo: Number(form.sortNo || 0),
      remark: form.remark
    })

    ElMessage.success('修改地点成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="修改地点" width="640px" destroy-on-close>
    <ElAlert
      type="info"
      :closable="false"
      show-icon
      title="地点编码、所属学校、所属校区不允许在此处修改。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="110px">
      <ElFormItem label="地点ID">
        <span>{{ location?.locationId || '-' }}</span>
      </ElFormItem>

      <ElFormItem label="地点编码">
        <span>{{ location?.locationCode || '-' }}</span>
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
            v-for="item in parentLocationList"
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
      <ElButton type="primary" :loading="loading" @click="handleSubmit">确认修改</ElButton>
    </template>
  </ElDialog>
</template>
