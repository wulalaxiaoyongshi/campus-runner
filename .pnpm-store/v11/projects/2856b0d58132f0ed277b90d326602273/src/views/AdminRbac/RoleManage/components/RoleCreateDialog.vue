<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createRoleApi } from '@/api/adminRbac'
import { ROLE_STATUS_OPTIONS } from '@/constants/adminRbac'

const props = defineProps<{
  modelValue: boolean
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
  roleCode: '',
  roleName: '',
  roleStatus: 1,
  sortNo: 0,
  remark: ''
})

const rules: FormRules = {
  roleCode: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    { min: 2, max: 64, message: '角色编码长度必须在2到64位之间', trigger: 'blur' },
    {
      pattern: /^[A-Z0-9_]{2,64}$/,
      message: '角色编码只能包含大写字母、数字、下划线',
      trigger: 'blur'
    }
  ],
  roleName: [
    { required: true, message: '请输入角色名称', trigger: 'blur' },
    { min: 2, max: 64, message: '角色名称长度必须在2到64位之间', trigger: 'blur' }
  ],
  roleStatus: [{ required: true, message: '请选择角色状态', trigger: 'change' }],
  sortNo: [{ type: 'number', min: 0, message: '排序号不能小于0', trigger: 'blur' }],
  remark: [{ max: 255, message: '备注不能超过255位', trigger: 'blur' }]
}

const resetForm = () => {
  form.roleCode = ''
  form.roleName = ''
  form.roleStatus = 1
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

const handleCancel = () => {
  visible.value = false
}

const handleSubmit = async () => {
  await formRef.value?.validate()

  loading.value = true
  try {
    await createRoleApi({
      roleCode: form.roleCode.trim(),
      roleName: form.roleName.trim(),
      roleStatus: form.roleStatus,
      sortNo: form.sortNo,
      remark: form.remark || undefined
    })

    ElMessage.success('新增角色成功')
    visible.value = false
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <ElDialog v-model="visible" title="新增角色" width="560px" destroy-on-close>
    <ElForm ref="formRef" :model="form" :rules="rules" label-width="100px">
      <ElFormItem label="角色编码" prop="roleCode">
        <ElInput v-model="form.roleCode" clearable placeholder="例如 ORDER_ADMIN" />
      </ElFormItem>

      <ElFormItem label="角色名称" prop="roleName">
        <ElInput v-model="form.roleName" clearable placeholder="请输入角色名称" />
      </ElFormItem>

      <ElFormItem label="角色状态" prop="roleStatus">
        <ElSelect v-model="form.roleStatus" class="w-[100%]">
          <ElOption
            v-for="item in ROLE_STATUS_OPTIONS"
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
          :rows="4"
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
