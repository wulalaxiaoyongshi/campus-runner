<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  deleteAdminLocationApi,
  getAdminLocationListApi,
  updateAdminLocationStatusApi
} from '@/api/adminLocation'
import type { AdminLocationQueryParams, AdminLocationVO } from '@/api/adminLocation/types'
import { getCampusListApi, getSchoolListApi } from '@/api/adminOrganization'
import type { CampusVO, SchoolVO } from '@/api/adminOrganization/types'
import {
  LOCATION_STATUS_OPTIONS,
  LOCATION_TYPE_OPTIONS,
  formatTimeRange,
  getLocationStatusTagType,
  getLocationTypeTagType,
  getOptionLabel
} from '@/constants/adminLocation'
import { hasPermission } from '@/utils/permission'
import LocationCreateDialog from './components/LocationCreateDialog.vue'
import LocationUpdateDialog from './components/LocationUpdateDialog.vue'

const loading = ref(false)
const tableData = ref<AdminLocationVO[]>([])
const allLocationList = ref<AdminLocationVO[]>([])
const schoolList = ref<SchoolVO[]>([])
const campusList = ref<CampusVO[]>([])

const createDialogVisible = ref(false)
const updateDialogVisible = ref(false)
const currentLocation = ref<AdminLocationVO | null>(null)

const queryParams = reactive<AdminLocationQueryParams>({
  schoolId: undefined,
  campusId: undefined,
  locationName: '',
  locationType: undefined,
  locationStatus: undefined,
  parentId: undefined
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

const locationMap = computed(() => {
  const map = new Map<number, string>()
  allLocationList.value.forEach((item) => {
    map.set(item.locationId, item.locationName)
  })
  return map
})

const filteredCampusList = computed(() => {
  if (!queryParams.schoolId) {
    return campusList.value
  }

  return campusList.value.filter((item) => item.schoolId === queryParams.schoolId)
})

const filteredParentLocationList = computed(() => {
  return allLocationList.value.filter((item) => {
    if (queryParams.schoolId && item.schoolId !== queryParams.schoolId) {
      return false
    }

    if (queryParams.campusId && item.campusId !== queryParams.campusId) {
      return false
    }

    return true
  })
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

const loadLocationOptions = async () => {
  if (!hasPermission('location:list')) {
    return
  }

  const res = await getAdminLocationListApi({})
  allLocationList.value = res.data || []
}

const loadLocationList = async () => {
  if (!hasPermission('location:list')) {
    ElMessage.error('无地点列表权限')
    return
  }

  loading.value = true
  try {
    const res = await getAdminLocationListApi({
      schoolId: queryParams.schoolId,
      campusId: queryParams.campusId,
      locationName: queryParams.locationName,
      locationType: queryParams.locationType,
      locationStatus: queryParams.locationStatus,
      parentId: queryParams.parentId
    })

    tableData.value = res.data || []
  } finally {
    loading.value = false
  }
}

const reloadAll = async () => {
  await loadLocationOptions()
  await loadLocationList()
}

const handleSearch = () => {
  loadLocationList()
}

const handleReset = () => {
  queryParams.schoolId = undefined
  queryParams.campusId = undefined
  queryParams.locationName = ''
  queryParams.locationType = undefined
  queryParams.locationStatus = undefined
  queryParams.parentId = undefined

  loadLocationList()
}

const handleCreate = () => {
  if (!hasPermission('location:create')) {
    ElMessage.error('无新增地点权限')
    return
  }

  createDialogVisible.value = true
}

const handleUpdate = (row: AdminLocationVO) => {
  if (!hasPermission('location:update')) {
    ElMessage.error('无修改地点权限')
    return
  }

  currentLocation.value = row
  updateDialogVisible.value = true
}

const handleDelete = async (row: AdminLocationVO) => {
  if (!hasPermission('location:delete')) {
    ElMessage.error('无删除地点权限')
    return
  }

  await ElMessageBox.confirm(
    `确认删除地点「${row.locationName}」吗？如果该地点存在子地点，后端会拒绝删除。`,
    '删除地点',
    {
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
      type: 'warning'
    }
  )

  await deleteAdminLocationApi(row.locationId)

  ElMessage.success('删除地点成功')
  await reloadAll()
}

const handleChangeStatus = async (row: AdminLocationVO) => {
  if (!hasPermission('location:status')) {
    ElMessage.error('无修改地点状态权限')
    return
  }

  const nextStatus = row.locationStatus === 1 ? 0 : 1
  const actionText = nextStatus === 1 ? '启用' : '禁用'

  await ElMessageBox.confirm(
    `确认${actionText}地点「${row.locationName}」吗？`,
    `${actionText}地点`,
    {
      confirmButtonText: `确认${actionText}`,
      cancelButtonText: '取消',
      type: nextStatus === 1 ? 'success' : 'warning'
    }
  )

  await updateAdminLocationStatusApi(row.locationId, {
    locationStatus: nextStatus
  })

  ElMessage.success(`${actionText}地点成功`)
  await reloadAll()
}

const handleSuccess = async () => {
  await reloadAll()
}

onMounted(async () => {
  try {
    await loadOrganizationOptions()
    await reloadAll()
  } catch (error) {
    console.error('加载地点管理数据失败：', error)
    ElMessage.error('加载地点管理数据失败')
  }
})
</script>

<template>
  <div class="admin-location-page">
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
            <ElFormItem label="地点名称">
              <ElInput
                v-model="queryParams.locationName"
                clearable
                placeholder="请输入地点名称"
                @keyup.enter="handleSearch"
              />
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="地点类型">
              <ElSelect
                v-model="queryParams.locationType"
                clearable
                placeholder="请选择类型"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in LOCATION_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="状态">
              <ElSelect
                v-model="queryParams.locationStatus"
                clearable
                placeholder="请选择状态"
                class="w-[100%]"
              >
                <ElOption
                  v-for="item in LOCATION_STATUS_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </ElSelect>
            </ElFormItem>
          </ElCol>

          <ElCol :xs="24" :sm="12" :md="8" :lg="6">
            <ElFormItem label="父级地点">
              <ElSelect
                v-model="queryParams.parentId"
                clearable
                placeholder="请选择父级地点"
                class="w-[100%]"
              >
                <ElOption label="无父级地点" :value="0" />
                <ElOption
                  v-for="item in filteredParentLocationList"
                  :key="item.locationId"
                  :label="item.locationName"
                  :value="item.locationId"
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
          <span>地点管理</span>

          <div>
            <ElButton @click="reloadAll">刷新</ElButton>
            <ElButton v-if="hasPermission('location:create')" type="primary" @click="handleCreate">
              新增地点
            </ElButton>
          </div>
        </div>
      </template>

      <ElTable v-loading="loading" :data="tableData" border row-key="locationId">
        <ElTableColumn prop="locationId" label="地点ID" width="100" fixed="left" />

        <ElTableColumn prop="schoolId" label="学校" min-width="140">
          <template #default="{ row }">
            {{ schoolMap.get(row.schoolId) || row.schoolId }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="campusId" label="校区" min-width="140">
          <template #default="{ row }">
            {{ campusMap.get(row.campusId) || row.campusId }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="locationCode" label="地点编码" min-width="170" />

        <ElTableColumn prop="locationName" label="地点名称" min-width="160" />

        <ElTableColumn prop="locationType" label="类型" width="110">
          <template #default="{ row }">
            <ElTag :type="getLocationTypeTagType(row.locationType)">
              {{ getOptionLabel(LOCATION_TYPE_OPTIONS, row.locationType) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="parentId" label="父级地点" min-width="140">
          <template #default="{ row }">
            {{ row.parentId === 0 ? '无父级' : locationMap.get(row.parentId) || row.parentId }}
          </template>
        </ElTableColumn>

        <ElTableColumn label="开放时间" width="180">
          <template #default="{ row }">
            {{ formatTimeRange(row.openTime, row.closeTime) }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="addressDetail" label="详细地址" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.addressDetail || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn prop="locationStatus" label="状态" width="100">
          <template #default="{ row }">
            <ElTag :type="getLocationStatusTagType(row.locationStatus)">
              {{ getOptionLabel(LOCATION_STATUS_OPTIONS, row.locationStatus) }}
            </ElTag>
          </template>
        </ElTableColumn>

        <ElTableColumn prop="sortNo" label="排序" width="90" />

        <ElTableColumn prop="remark" label="备注" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.remark || '-' }}
          </template>
        </ElTableColumn>

        <ElTableColumn label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="hasPermission('location:update')"
              link
              type="primary"
              @click="handleUpdate(row)"
            >
              修改
            </ElButton>

            <ElButton
              v-if="hasPermission('location:status')"
              link
              :type="row.locationStatus === 1 ? 'warning' : 'success'"
              @click="handleChangeStatus(row)"
            >
              {{ row.locationStatus === 1 ? '禁用' : '启用' }}
            </ElButton>

            <ElButton
              v-if="hasPermission('location:delete')"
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

    <LocationCreateDialog
      v-model="createDialogVisible"
      :school-list="schoolList"
      :campus-list="campusList"
      :location-list="allLocationList"
      @success="handleSuccess"
    />

    <LocationUpdateDialog
      v-model="updateDialogVisible"
      :location="currentLocation"
      :location-list="allLocationList"
      @success="handleSuccess"
    />
  </div>
</template>

<style scoped>
.admin-location-page {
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
