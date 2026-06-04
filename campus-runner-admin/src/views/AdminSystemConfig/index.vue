<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getSystemConfigListApi } from '@/api/adminSystemConfig'
import type { SystemConfigQueryParams, SystemConfigVO } from '@/api/adminSystemConfig/types'
import {
  SYSTEM_CONFIG_EDITABLE_OPTIONS,
  SYSTEM_CONFIG_GROUP_OPTIONS,
  SYSTEM_CONFIG_STATUS_OPTIONS,
  SYSTEM_CONFIG_TYPE_OPTIONS,
  getConfigStatusTagType,
  getConfigTypeTagType,
  getEditableTagType,
  getOptionLabel
} from '@/constants/adminSystemConfig'
import { hasPermission } from '@/utils/permission'
import SystemConfigDetailDialog from './components/SystemConfigDetailDialog.vue'
import SystemConfigUpdateDialog from './components/SystemConfigUpdateDialog.vue'
import SystemConfigHistoryDialog from './components/SystemConfigHistoryDialog.vue'

const loading = ref(false)
const tableData = ref<SystemConfigVO[]>([])

const currentConfig = ref<SystemConfigVO | null>(null)
const detailDialogVisible = ref(false)
const updateDialogVisible = ref(false)
const historyDialogVisible = ref(false)

const queryParams = reactive<SystemConfigQueryParams>({
  schoolId: undefined,
  campusId: undefined,
  configKey: '',
  configGroup: '',
  configStatus: undefined,
  editableFlag: undefined
})

const loadConfigList = async () => {
  if (!hasPermission('system-config:list')) {
    ElMessage.error('无系统配置列表权限')
    return
  }

  loading.value = true
  try {
    const res = await getSystemConfigListApi({
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      configKey: queryParams.configKey,
      configGroup: queryParams.configGroup,
      configStatus: queryParams.configStatus,
      editableFlag: queryParams.editableFlag
    })

    tableData.value = res.data || []
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  loadConfigList()
}

const handleReset = () => {
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.configKey = ''
  queryParams.configGroup = ''
  queryParams.configStatus = undefined
  queryParams.editableFlag = undefined

  loadConfigList()
}

const handleDetail = (row: SystemConfigVO) => {
  if (!hasPermission('system-config:detail')) {
    ElMessage.error('无系统配置详情权限')
    return
  }

  currentConfig.value = row
  detailDialogVisible.value = true
}

const handleUpdate = (row: SystemConfigVO) => {
  if (!hasPermission('system-config:update')) {
    ElMessage.error('无修改系统配置权限')
    return
  }

  if (row.editableFlag !== 1) {
    ElMessage.warning('该配置不允许编辑')
    return
  }

  if (row.configStatus !== 1) {
    ElMessage.warning('该配置已禁用，不能修改')
    return
  }

  currentConfig.value = row
  updateDialogVisible.value = true
}

const handleHistory = (row: SystemConfigVO) => {
  if (!hasPermission('system-config:history')) {
    ElMessage.error('无系统配置历史权限')
    return
  }

  currentConfig.value = row
  historyDialogVisible.value = true
}

const handleUpdateSuccess = () => {
  loadConfigList()
}

onMounted(() => {
  loadConfigList()
})
</script>

<template>
  <div class="admin-system-config-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="学校ID">
              <ElInputNumber
                v-model="queryParams.schoolId"
                :min="1"
                controls-position="right"
                placeholder="学校ID"
                class="w-[100%]"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="校区ID">
              <ElInputNumber
                v-model="queryParams.campusId"
                :min="1"
                controls-position="right"
                placeholder="校区ID"
                class="w-[100%]"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="配置键">
              <ElInput
                v-model="queryParams.configKey"
                clearable
                placeholder="请输入配置键"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="配置分组">
              <ElSelect
                v-model="queryParams.configGroup"
                clearable
                filterable
                allow-create
                placeholder="请选择配置分组"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in SYSTEM_CONFIG_GROUP_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="配置状态">
              <ElSelect
                v-model="queryParams.configStatus"
                clearable
                placeholder="请选择配置状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in SYSTEM_CONFIG_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="是否编辑">
              <ElSelect
                v-model="queryParams.editableFlag"
                clearable
                placeholder="请选择是否编辑"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in SYSTEM_CONFIG_EDITABLE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="24" :md="24" :lg="12">
            <ElFormItem label-width="0">
              <ElButton type="primary" @click="handleSearch">查询</ElButton>
              <ElButton @click="handleReset">重置</ElButton>
            </ElFormItem>
          </ElCol>
        </ElRow>
      </ElForm>
    </ElCard>

    <ElCard shadow="never">
      <template #header>
        <div class="card-header">
          <span>系统配置</span>
          <ElButton @click="loadConfigList">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="configId">
        <ElTableColumn prop="configId" label="ID" width="80" fixed="left" />

        <ElTableColumn prop="schoolId" label="学校ID" width="90" />

        <ElTableColumn prop="campusId" label="校区ID" width="90" />

        <ElTableColumn prop="configKey" label="配置键" min-width="240" show-overflow-tooltip />

        <ElTableColumn prop="configName" label="配置名称" min-width="150" />

        <ElTableColumn prop="configValue" label="配置值" min-width="180" show-overflow-tooltip />

        <ElTableColumn prop="configType" label="类型" width="100">
          <template #default="{ row }">
            <ElTag :type="getConfigTypeTagType(row.configType)">
              {{ getOptionLabel(SYSTEM_CONFIG_TYPE_OPTIONS, row.configType) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="configGroup" label="分组" width="110" />

        <ElTableColumn prop="configStatus" label="状态" width="100">
          <template #default="{ row }">
            <ElTag :type="getConfigStatusTagType(row.configStatus)">
              {{ getOptionLabel(SYSTEM_CONFIG_STATUS_OPTIONS, row.configStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="editableFlag" label="是否可编辑" width="120">
          <template #default="{ row }">
            <ElTag :type="getEditableTagType(row.editableFlag)">
              {{ getOptionLabel(SYSTEM_CONFIG_EDITABLE_OPTIONS, row.editableFlag) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="description" label="说明" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.description || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="updateTime" label="更新时间" width="180">
          <template #default="{ row }">
            {{ row.updateTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('system-config:detail')"
              link
              type="primary"
              @click="handleDetail(row)"
            >
              详情
            </ElButton>

            <ElButton
              v-if="hasPermission('system-config:update')"
              link
              type="primary"
              :disabled="row.editableFlag !== 1 || row.configStatus !== 1"
              @click="handleUpdate(row)"
            >
              修改
            </ElButton>

            <ElButton
              v-if="hasPermission('system-config:history')"
              link
              type="info"
              @click="handleHistory(row)"
            >
              历史
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElCard>

    <SystemConfigDetailDialog v-model="detailDialogVisible" :config="currentConfig" />

    <SystemConfigUpdateDialog
      v-model="updateDialogVisible"
      :config="currentConfig"
      @success="handleUpdateSuccess"
    />

    <SystemConfigHistoryDialog v-model="historyDialogVisible" :config="currentConfig" />
  </div>
</template>

<style scoped>
.admin-system-config-page {
  padding: 16px;
}

.query-card {
  margin-bottom: 16px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
</style>
