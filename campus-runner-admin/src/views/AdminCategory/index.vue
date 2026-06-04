<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  deleteAdminCategoryApi,
  getAdminCategoryListApi,
  updateAdminCategoryStatusApi
} from '@/api/adminCategory'
import type { AdminCategoryQueryParams, AdminCategoryVO } from '@/api/adminCategory/types'
import { getCampusListApi, getSchoolListApi } from '@/api/adminOrganization'
import type { CampusVO, SchoolVO } from '@/api/adminOrganization/types'
import {
  CATEGORY_STATUS_OPTIONS,
  formatMoney,
  getCategoryStatusTagType,
  getOptionLabel
} from '@/constants/adminCategory'
import { hasPermission } from '@/utils/permission'
import CategoryCreateDialog from './components/CategoryCreateDialog.vue'
import CategoryUpdateDialog from './components/CategoryUpdateDialog.vue'

const loading = ref(false)
const tableData = ref<AdminCategoryVO[]>([])
const schoolList = ref<SchoolVO[]>([])
const campusList = ref<CampusVO[]>([])

const createDialogVisible = ref(false)
const updateDialogVisible = ref(false)
const currentCategory = ref<AdminCategoryVO | null>(null)

const queryParams = reactive<AdminCategoryQueryParams>({
  schoolId: undefined,
  campusId: undefined,
  categoryName: '',
  categoryStatus: undefined
})

const schoolMap = computed(() => {
  const map = new Map<number, string>()
  schoolList.value.forEach((item) => {
    map.set(item.schoolId, item.schoolName)
  })
  return map
})

const campusMap = computed(() => {
  const map = new Map<number, string>()
  campusList.value.forEach((item) => {
    map.set(item.campusId, item.campusName)
  })
  return map
})

const filteredCampusList = computed(() => {
  if (!queryParams.schoolId) {
    return campusList.value
  }

  return campusList.value.filter((item) => item.schoolId === queryParams.schoolId)
})

const loadOrganizationOptions = async () => {
  const tasks: Promise<void>[] = []

  if (hasPermission('school:list')) {
    tasks.push(
      getSchoolListApi().then((res) => {
        schoolList.value = res.data || []
      })
    )
  }

  if (hasPermission('campus:list')) {
    tasks.push(
      getCampusListApi().then((res) => {
        campusList.value = res.data || []
      })
    )
  }

  await Promise.all(tasks)
}

const loadCategoryList = async () => {
  if (!hasPermission('category:list')) {
    ElMessage.error('无分类列表权限')
    return
  }

  loading.value = true
  try {
    const res = await getAdminCategoryListApi({
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      categoryName: queryParams.categoryName,
      categoryStatus: queryParams.categoryStatus
    })

    tableData.value = res.data || []
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  loadCategoryList()
}

const handleReset = () => {
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.categoryName = ''
  queryParams.categoryStatus = undefined

  loadCategoryList()
}

const handleCreate = () => {
  if (!hasPermission('category:create')) {
    ElMessage.error('无新增分类权限')
    return
  }

  createDialogVisible.value = true
}

const handleUpdate = (row: AdminCategoryVO) => {
  if (!hasPermission('category:update')) {
    ElMessage.error('无修改分类权限')
    return
  }

  currentCategory.value = row
  updateDialogVisible.value = true
}

const handleDelete = async (row: AdminCategoryVO) => {
  if (!hasPermission('category:delete')) {
    ElMessage.error('无删除分类权限')
    return
  }

  await ElMessageBox.confirm(
    `确认删除分类「${row.categoryName}」吗？删除后小程序端将不再展示该分类。`,
    '删除分类',
    {
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
      type: 'warning'
    }
  )

  await deleteAdminCategoryApi(row.categoryId)

  ElMessage.success('删除分类成功')
  loadCategoryList()
}

const handleChangeStatus = async (row: AdminCategoryVO) => {
  if (!hasPermission('category:status')) {
    ElMessage.error('无修改分类状态权限')
    return
  }

  const nextStatus = row.categoryStatus === 1 ? 0 : 1
  const actionText = nextStatus === 1 ? '启用' : '禁用'

  await ElMessageBox.confirm(
    `确认${actionText}分类「${row.categoryName}」吗？`,
    `${actionText}分类`,
    {
      confirmButtonText: `确认${actionText}`,
      cancelButtonText: '取消',
      type: nextStatus === 1 ? 'success' : 'warning'
    }
  )

  await updateAdminCategoryStatusApi(row.categoryId, {
    categoryStatus: nextStatus
  })

  ElMessage.success(`${actionText}分类成功`)
  loadCategoryList()
}

const handleSuccess = () => {
  loadCategoryList()
}

onMounted(async () => {
  try {
    await loadOrganizationOptions()
    await loadCategoryList()
  } catch (error) {
    console.error('加载分类管理数据失败：', error)
    ElMessage.error('加载分类管理数据失败')
  }
})
</script>

<template>
  <div class="admin-category-page">
    <ElCard shadow="never" class="query-card">
      <ElForm :model="queryParams" label-width="90px">
        <ElRow :gutter="16">
          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="学校">
              <ElSelect
                v-model="queryParams.schoolId"
                clearable
                placeholder="请选择学校"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in schoolList"
                  :key="item.schoolId"
                  :label="item.schoolName"
                  :value="item.schoolId"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="校区">
              <ElSelect
                v-model="queryParams.campusId"
                clearable
                placeholder="请选择校区"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in filteredCampusList"
                  :key="item.campusId"
                  :label="item.campusName"
                  :value="item.campusId"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="分类名称">
              <ElInput
                v-model="queryParams.categoryName"
                clearable
                placeholder="请输入分类名称"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="状态">
              <ElSelect
                v-model="queryParams.categoryStatus"
                clearable
                placeholder="请选择状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in CATEGORY_STATUS_OPTIONS"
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
          <span>分类管理</span>

          <div>
            <ElButton @click="loadCategoryList">刷新</ElButton>
            <ElButton v-if="hasPermission('category:create')" type="primary" @click="handleCreate">
              新增分类
            </ElButton>
          </div>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="categoryId">
        <ElTableColumn prop="categoryId" label="分类ID" width="100" fixed="left" />

        <ElTableColumn prop="schoolId" label="学校" min-width="150">
          <template #default="{ row }">
            {{ schoolMap.get(row.schoolId) || row.schoolId }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="campusId" label="校区" min-width="150">
          <template #default="{ row }">
            {{ campusMap.get(row.campusId) || row.campusId }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="categoryCode" label="分类编码" min-width="140" />

        <ElTableColumn prop="categoryName" label="分类名称" min-width="140" />

        <ElTableColumn prop="minFee" label="最低费用" width="110">
          <template #default="{ row }">
            {{ formatMoney(row.minFee) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="maxFee" label="最高费用" width="110">
          <template #default="{ row }">
            {{ formatMoney(row.maxFee) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="categoryStatus" label="状态" width="100">
          <template #default="{ row }">
            <ElTag :type="getCategoryStatusTagType(row.categoryStatus)">
              {{ getOptionLabel(CATEGORY_STATUS_OPTIONS, row.categoryStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="sortNo" label="排序" width="90" />

        <ElTableColumn prop="description" label="说明" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.description || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">
            {{ row.createTime || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('category:update')"
              link
              type="primary"
              @click="handleUpdate(row)"
            >
              修改
            </ElButton>

            <ElButton
              v-if="hasPermission('category:status')"
              link
              :type="row.categoryStatus === 1 ? 'warning' : 'success'"
              @click="handleChangeStatus(row)"
            >
              {{ row.categoryStatus === 1 ? '禁用' : '启用' }}
            </ElButton>

            <ElButton
              v-if="hasPermission('category:delete')"
              link
              type="danger"
              @click="handleDelete(row)"
            >
              删除
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElCard>

    <CategoryCreateDialog
      v-model="createDialogVisible"
      :school-list="schoolList"
      :campus-list="campusList"
      @success="handleSuccess"
    />

    <CategoryUpdateDialog
      v-model="updateDialogVisible"
      :category="currentCategory"
      @success="handleSuccess"
    />
  </div>
</template>

<style scoped>
.admin-category-page {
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
