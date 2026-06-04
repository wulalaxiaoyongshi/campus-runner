<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getCampusListApi, getSchoolListApi } from '@/api/adminOrganization'
import type { CampusVO, SchoolVO } from '@/api/adminOrganization/types'
import {
  getOptionLabel,
  getOrgStatusTagType,
  ORG_STATUS_OPTIONS
} from '@/constants/adminOrganization'
import { hasPermission } from '@/utils/permission'
import SchoolUpdateDialog from './components/SchoolUpdateDialog.vue'
import CampusUpdateDialog from './components/CampusUpdateDialog.vue'

const activeTab = ref<'school' | 'campus'>('school')

const schoolLoading = ref(false)
const campusLoading = ref(false)

const schoolList = ref<SchoolVO[]>([])
const campusList = ref<CampusVO[]>([])

const schoolDialogVisible = ref(false)
const campusDialogVisible = ref(false)

const currentSchool = ref<SchoolVO | null>(null)
const currentCampus = ref<CampusVO | null>(null)

const schoolMap = computed(() => {
  const map = new Map<number, string>()
  schoolList.value.forEach((item) => {
    map.set(item.schoolId, item.schoolName)
  })
  return map
})

const loadSchools = async () => {
  if (!hasPermission('school:list')) {
    ElMessage.error('无学校列表权限')
    return
  }

  schoolLoading.value = true
  try {
    const res = await getSchoolListApi()
    schoolList.value = res.data || []
  } finally {
    schoolLoading.value = false
  }
}

const loadCampuses = async () => {
  if (!hasPermission('campus:list')) {
    ElMessage.error('无校区列表权限')
    return
  }

  campusLoading.value = true
  try {
    const res = await getCampusListApi()
    campusList.value = res.data || []
  } finally {
    campusLoading.value = false
  }
}

const loadAll = async () => {
  const tasks: Promise<void>[] = []

  if (hasPermission('school:list')) {
    tasks.push(loadSchools())
  }

  if (hasPermission('campus:list')) {
    tasks.push(loadCampuses())
  }

  await Promise.all(tasks)
}

const handleEditSchool = (row: SchoolVO) => {
  if (!hasPermission('school:update')) {
    ElMessage.error('无修改学校权限')
    return
  }

  currentSchool.value = row
  schoolDialogVisible.value = true
}

const handleEditCampus = (row: CampusVO) => {
  if (!hasPermission('campus:update')) {
    ElMessage.error('无修改校区权限')
    return
  }

  currentCampus.value = row
  campusDialogVisible.value = true
}

const handleSchoolSuccess = () => {
  loadSchools()
}

const handleCampusSuccess = () => {
  loadCampuses()
}

onMounted(() => {
  loadAll().catch((error) => {
    console.error('加载学校校区失败：', error)
    ElMessage.error('加载学校校区失败')
  })
})
</script>

<template>
  <div class="admin-organization-page">
    <ElCard shadow="never">
      <template #header>
        <div class="card-header">
          <span>学校校区管理</span>

          <div>
            <ElButton @click="loadAll">刷新</ElButton>
          </div>
        </div>
      </template>

      <ElTabs v-model="activeTab">
        <ElTabPane label="学校管理" name="school">
          <ElTable v-loading="schoolLoading" :data="schoolList" border row-key="schoolId">
            <ElTableColumn prop="schoolId" label="学校ID" width="100" fixed="left" />

            <ElTableColumn prop="schoolCode" label="学校编码" min-width="180" />

            <ElTableColumn prop="schoolName" label="学校名称" min-width="180" />

            <ElTableColumn prop="schoolStatus" label="状态" width="100">
              <template #default="{ row }">
                <ElTag :type="getOrgStatusTagType(row.schoolStatus)">
                  {{ getOptionLabel(ORG_STATUS_OPTIONS, row.schoolStatus) }}
                </ElTag>
              </template>
            </ElTableColumn>

            <ElTableColumn label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <ElButton
                  v-if="hasPermission('school:update')"
                  link
                  type="primary"
                  @click="handleEditSchool(row)"
                >
                  修改
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
        </ElTabPane>

        <ElTabPane label="校区管理" name="campus">
          <ElTable v-loading="campusLoading" :data="campusList" border row-key="campusId">
            <ElTableColumn prop="campusId" label="校区ID" width="100" fixed="left" />

            <ElTableColumn prop="schoolId" label="学校" min-width="180">
              <template #default="{ row }">
                {{ schoolMap.get(row.schoolId) || row.schoolId }}
              </template>
            </ElTableColumn>

            <ElTableColumn prop="campusCode" label="校区编码" min-width="160" />

            <ElTableColumn prop="campusName" label="校区名称" min-width="180" />

            <ElTableColumn prop="campusStatus" label="状态" width="100">
              <template #default="{ row }">
                <ElTag :type="getOrgStatusTagType(row.campusStatus)">
                  {{ getOptionLabel(ORG_STATUS_OPTIONS, row.campusStatus) }}
                </ElTag>
              </template>
            </ElTableColumn>

            <ElTableColumn label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <ElButton
                  v-if="hasPermission('campus:update')"
                  link
                  type="primary"
                  @click="handleEditCampus(row)"
                >
                  修改
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
        </ElTabPane>
      </ElTabs>
    </ElCard>

    <SchoolUpdateDialog
      v-model="schoolDialogVisible"
      :school="currentSchool"
      @success="handleSchoolSuccess"
    />

    <CampusUpdateDialog
      v-model="campusDialogVisible"
      :campus="currentCampus"
      @success="handleCampusSuccess"
    />
  </div>
</template>

<style scoped>
.admin-organization-page {
  padding: 16px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
</style>
