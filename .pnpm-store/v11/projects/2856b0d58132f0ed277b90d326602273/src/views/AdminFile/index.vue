<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminFilePageApi } from '@/api/adminFile'
import type { AdminFilePageQueryParams, AdminFileVO } from '@/api/adminFile/types'
import {
  FILE_ACCESS_LEVEL_OPTIONS,
  FILE_BIND_STATUS_OPTIONS,
  FILE_BIZ_TYPE_OPTIONS,
  FILE_STATUS_OPTIONS,
  FILE_UPLOADER_TYPE_OPTIONS,
  formatFileSize,
  getAccessLevelTagType,
  getBindStatusTagType,
  getFileStatusTagType,
  getOptionLabel
} from '@/constants/adminFile'
import { hasPermission } from '@/utils/permission'
import FilePreviewDialog from './components/FilePreviewDialog.vue'

console.log('AdminFile index.vue loaded')

const loading = ref(false)
const tableData = ref<AdminFileVO[]>([])
const total = ref(0)

const previewDialogVisible = ref(false)
const currentFile = ref<AdminFileVO | null>(null)

const queryParams = reactive<AdminFilePageQueryParams>({
  pageNo: 1,
  pageSize: 10,
  originalName: '',
  bizType: undefined,
  uploaderId: undefined,
  uploaderType: undefined,
  accessLevel: undefined,
  bindStatus: undefined,
  fileStatus: undefined,
  beginTime: undefined,
  endTime: undefined
})

const createTimeRange = ref<[string, string] | []>([])

const syncTimeRange = () => {
  if (createTimeRange.value && createTimeRange.value.length === 2) {
    queryParams.beginTime = createTimeRange.value[0]
    queryParams.endTime = createTimeRange.value[1]
  } else {
    queryParams.beginTime = undefined
    queryParams.endTime = undefined
  }
}

/**
 * 加载文件分页列表。
 *
 * 对应后端：
 * GET /admin-api/v1/files
 */
const loadFilePage = async () => {
  console.log('loadFilePage called')
  console.log('has file:list:', hasPermission('file:list'))

  if (!hasPermission('file:list')) {
    ElMessage.error('无文件列表权限')
    return
  }

  syncTimeRange()

  loading.value = true
  try {
    const res = await getAdminFilePageApi(queryParams)

    console.log('file page response:', res)

    tableData.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNo = 1
  loadFilePage()
}

const handleReset = () => {
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.originalName = ''
  queryParams.bizType = undefined
  queryParams.uploaderId = undefined
  queryParams.uploaderType = undefined
  queryParams.accessLevel = undefined
  queryParams.bindStatus = undefined
  queryParams.fileStatus = undefined
  queryParams.beginTime = undefined
  queryParams.endTime = undefined
  createTimeRange.value = []

  loadFilePage()
}

const handleSizeChange = (pageSize: number) => {
  queryParams.pageSize = pageSize
  queryParams.pageNo = 1
  loadFilePage()
}

const handleCurrentChange = (pageNo: number) => {
  queryParams.pageNo = pageNo
  loadFilePage()
}

const handlePreview = (row: AdminFileVO) => {
  if (!hasPermission('file:preview')) {
    ElMessage.error('无文件预览权限')
    return
  }

  currentFile.value = row
  previewDialogVisible.value = true
}

onMounted(() => {
  console.log('AdminFile onMounted')
  loadFilePage().catch((error) => {
    console.error('加载文件列表失败：', error)
    ElMessage.error('加载文件列表失败')
  })
})
</script>

<template>
  <div class="admin-file-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="文件名">
              <ElInput
                v-model="queryParams.originalName"
                clearable
                placeholder="请输入原始文件名"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="业务类型">
              <ElSelect
                v-model="queryParams.bizType"
                clearable
                placeholder="请选择业务类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in FILE_BIZ_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="上传人ID">
              <ElInputNumber
                v-model="queryParams.uploaderId"
                :min="1"
                :controls="false"
                class="w-[100%]"
                placeholder="请输入上传人ID"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="上传人类型">
              <ElSelect
                v-model="queryParams.uploaderType"
                clearable
                placeholder="请选择上传人类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in FILE_UPLOADER_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="访问级别">
              <ElSelect
                v-model="queryParams.accessLevel"
                clearable
                placeholder="请选择访问级别"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in FILE_ACCESS_LEVEL_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="绑定状态">
              <ElSelect
                v-model="queryParams.bindStatus"
                clearable
                placeholder="请选择绑定状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in FILE_BIND_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="文件状态">
              <ElSelect
                v-model="queryParams.fileStatus"
                clearable
                placeholder="请选择文件状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in FILE_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="24" :md="16" :lg="12">
            <ElFormItem label="创建时间">
              <ElDatePicker
                v-model="createTimeRange"
                type="datetimerange"
                range-separator="至"
                start-placeholder="开始时间"
                end-placeholder="结束时间"
                value-format="YYYY-MM-DD HH:mm:ss"
                class="w-[100%]"
              />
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
          <span>文件管理</span>
          <ElButton @click="loadFilePage">刷新</ElButton>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="fileId">
        <ElTableColumn prop="fileId" label="文件ID" width="100" fixed="left" />

        <ElTableColumn prop="originalName" label="文件名" min-width="220" show-overflow-tooltip />

        <ElTableColumn prop="fileExt" label="扩展名" width="90">
          <template #default="{ row }">
            {{ row.fileExt || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="mimeType" label="MIME类型" min-width="160" show-overflow-tooltip />

        <ElTableColumn prop="fileSize" label="文件大小" width="120">
          <template #default="{ row }">
            {{ formatFileSize(row.fileSize) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="bizType" label="业务类型" width="120">
          <template #default="{ row }">
            {{ getOptionLabel(FILE_BIZ_TYPE_OPTIONS, row.bizType) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="uploaderType" label="上传人类型" width="120">
          <template #default="{ row }">
            {{ getOptionLabel(FILE_UPLOADER_TYPE_OPTIONS, row.uploaderType) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="uploaderId" label="上传人ID" width="110" />

        <ElTableColumn prop="accessLevel" label="访问级别" width="110">
          <template #default="{ row }">
            <ElTag :type="getAccessLevelTagType(row.accessLevel)">
              {{ getOptionLabel(FILE_ACCESS_LEVEL_OPTIONS, row.accessLevel) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="bindStatus" label="绑定状态" width="120">
          <template #default="{ row }">
            <ElTag :type="getBindStatusTagType(row.bindStatus)">
              {{ getOptionLabel(FILE_BIND_STATUS_OPTIONS, row.bindStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="fileStatus" label="文件状态" width="110">
          <template #default="{ row }">
            <ElTag :type="getFileStatusTagType(row.fileStatus)">
              {{ getOptionLabel(FILE_STATUS_OPTIONS, row.fileStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">
            {{ row.createTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('file:preview')"
              link
              type="primary"
              @click="handlePreview(row)"
            >
              预览
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>

      <div class="pagination-wrapper">
        <ElPagination
          v-model:current-page="queryParams.pageNo"
          v-model:page-size="queryParams.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </ElCard>

    <FilePreviewDialog v-model="previewDialogVisible" :file="currentFile" />
  </div>
</template>

<style scoped>
.admin-file-page {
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

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
