<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createAdminNoticeApi } from '@/api/adminNotice'
import type { CampusVO, SchoolVO } from '@/api/adminOrganization/types'
import { NOTICE_TOP_FLAG_OPTIONS, NOTICE_TYPE_OPTIONS } from '@/constants/adminNotice'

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
  noticeTitle: '',
  noticeContent: '',
  noticeType: 1,
  topFlag: 0
})

const filteredCampusList = computed(() => {
  if (!form.schoolId) {
    return props.campusList
  }

  return props.campusList.filter((item) => item.schoolId === form.schoolId)
})

const rules: FormRules = {
  noticeTitle: [
    { required: true, message: '请输入公告标题', trigger: 'blur' },
    { max: 128, message: '公告标题长度不能超过128位', trigger: 'blur' }
  ],
  noticeContent: [
    { required: true, message: '请输入公告内容', trigger: 'blur' },
    { max: 20000, message: '公告内容长度不能超过20000位', trigger: 'blur' }
  ],
  noticeType: [{ required: true, message: '请选择公告类型', trigger: 'change' }],
  topFlag: [{ required: true, message: '请选择是否置顶', trigger: 'change' }]
}

watch(
  () => props.modelValue,
  (value) => {
    if (!value) return

    form.schoolId = undefined
    form.campusId = undefined
    form.noticeTitle = ''
    form.noticeContent = ''
    form.noticeType = 1
    form.topFlag = 0
    formRef.value?.clearValidate()
  }
)

watch(
  () => form.schoolId,
  () => {
    form.campusId = undefined
  }
)

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  await formRef.value?.validate()

  loading.value = true
  try {
    await createAdminNoticeApi({
      schoolId: form.schoolId,
      campusId: form.campusId,
      noticeTitle: form.noticeTitle.trim(),
      noticeContent: form.noticeContent.trim(),
      noticeType: form.noticeType,
      topFlag: form.topFlag
    })

    ElMessage.success('新增公告成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="新增公告" width="720px" destroy-on-close>
    <ElAlert
      type="info"
      :closable="false"
      show-icon
      title="新增公告默认保存为草稿，发布后小程序端才可见。"
      class="mb-16px"
    />

    <ElForm ref="formRef" :model="form" :rules="rules" label-width="100px">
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

      <ElFormItem label="公告标题" prop="noticeTitle">
        <ElInput
          v-model="form.noticeTitle"
          clearable
          maxlength="128"
          show-word-limit
          placeholder="请输入公告标题"
        />
      </ElFormItem>

      <ElFormItem label="公告类型" prop="noticeType">
        <ElSelect v-model="form.noticeType" class="w-[100%]">
          <ElOption
            v-for="item in NOTICE_TYPE_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="是否置顶" prop="topFlag">
        <ElRadioGroup v-model="form.topFlag">
          <ElRadio v-for="item in NOTICE_TOP_FLAG_OPTIONS" :key="item.value" :label="item.value">
            {{ item.label }}
          </ElRadio>
        </ElRadioGroup>
      </ElFormItem>

      <ElFormItem label="公告内容" prop="noticeContent">
        <ElInput
          v-model="form.noticeContent"
          type="textarea"
          :rows="10"
          maxlength="20000"
          show-word-limit
          placeholder="请输入公告内容"
        />
      </ElFormItem>
    </ElForm>

    <template #footer>
      <ElButton @click="handleCancel">取消</ElButton>
      <ElButton type="primary" :loading="loading" @click="handleSubmit">保存草稿</ElButton>
    </template>
  </ElDialog>
</template>
