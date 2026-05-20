<script setup lang="ts">
import { computed } from 'vue'
import type { AdminUserDetailVO } from '@/api/adminUser/types'
import {
  AUDIT_STATUS_OPTIONS,
  GENDER_OPTIONS,
  getAuditStatusTagType,
  getOptionLabel,
  getRunnerStatusTagType,
  getUserStatusTagType,
  getWalletStatusTagType,
  RUNNER_STATUS_OPTIONS,
  USER_STATUS_OPTIONS,
  WALLET_STATUS_OPTIONS
} from '@/constants/adminUser'

const props = defineProps<{
  modelValue: boolean
  detail: AdminUserDetailVO | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const userInfo = computed(() => props.detail?.userInfo || null)
const runnerApplication = computed(() => props.detail?.runnerApplication || null)
const wallet = computed(() => props.detail?.wallet || null)
</script>

<template>
  <ElDialog v-model="visible" title="用户详情" width="900px" destroy-on-close>
    <div v-if="detail" class="detail-container">
      <ElDivider content-position="left">基础信息</ElDivider>

      <ElDescriptions :column="2" border>
        <ElDescriptionsItem label="用户ID">
          {{ userInfo?.userId || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="学校/校区">
          {{ userInfo?.schoolId || '-' }} / {{ userInfo?.campusId || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="昵称">
          {{ userInfo?.nickname || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="手机号">
          {{ userInfo?.phone || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="真实姓名">
          {{ userInfo?.realName || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="学号">
          {{ userInfo?.studentNo || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="学院">
          {{ userInfo?.college || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="性别">
          {{ getOptionLabel(GENDER_OPTIONS, userInfo?.gender) }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="用户状态">
          <ElTag :type="getUserStatusTagType(userInfo?.userStatus)">
            {{ getOptionLabel(USER_STATUS_OPTIONS, userInfo?.userStatus) }}
          </ElTag>
        </ElDescriptionsItem>

        <ElDescriptionsItem label="跑腿员状态">
          <ElTag :type="getRunnerStatusTagType(userInfo?.runnerStatus)">
            {{ getOptionLabel(RUNNER_STATUS_OPTIONS, userInfo?.runnerStatus) }}
          </ElTag>
        </ElDescriptionsItem>

        <ElDescriptionsItem label="最近登录时间">
          {{ userInfo?.lastLoginTime || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="最近登录IP">
          {{ userInfo?.lastLoginIp || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="创建时间">
          {{ userInfo?.createTime || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="更新时间">
          {{ userInfo?.updateTime || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="备注" :span="2">
          {{ userInfo?.remark || '-' }}
        </ElDescriptionsItem>
      </ElDescriptions>

      <ElDivider content-position="left">最近一次跑腿员申请</ElDivider>

      <ElEmpty v-if="!runnerApplication" description="暂无跑腿员申请记录" />

      <ElDescriptions v-else :column="2" border>
        <ElDescriptionsItem label="申请ID">
          {{ runnerApplication.applicationId }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="申请单号">
          {{ runnerApplication.applicationNo }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="真实姓名">
          {{ runnerApplication.realName || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="手机号">
          {{ runnerApplication.phone || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="学号">
          {{ runnerApplication.studentNo || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="学院">
          {{ runnerApplication.college || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="宿舍楼">
          {{ runnerApplication.dormLocationName || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="学生证文件ID">
          {{ runnerApplication.studentCardFileId || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="审核状态">
          <ElTag :type="getAuditStatusTagType(runnerApplication.auditStatus)">
            {{ getOptionLabel(AUDIT_STATUS_OPTIONS, runnerApplication.auditStatus) }}
          </ElTag>
        </ElDescriptionsItem>

        <ElDescriptionsItem label="审核管理员">
          {{ runnerApplication.auditUser || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="审核时间">
          {{ runnerApplication.auditTime || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="申请时间">
          {{ runnerApplication.createTime || '-' }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="拒绝原因" :span="2">
          {{ runnerApplication.rejectReason || '-' }}
        </ElDescriptionsItem>
      </ElDescriptions>

      <ElDivider content-position="left">钱包信息</ElDivider>

      <ElEmpty v-if="!wallet" description="暂无钱包账户" />

      <ElDescriptions v-else :column="2" border>
        <ElDescriptionsItem label="钱包ID">
          {{ wallet.walletId }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="账户编号">
          {{ wallet.accountNo }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="可提现余额">
          {{ wallet.availableBalance }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="冻结金额">
          {{ wallet.frozenBalance }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="累计收入">
          {{ wallet.totalIncome }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="累计提现">
          {{ wallet.totalWithdraw }}
        </ElDescriptionsItem>

        <ElDescriptionsItem label="钱包状态">
          <ElTag :type="getWalletStatusTagType(wallet.accountStatus)">
            {{ getOptionLabel(WALLET_STATUS_OPTIONS, wallet.accountStatus) }}
          </ElTag>
        </ElDescriptionsItem>

        <ElDescriptionsItem label="创建时间">
          {{ wallet.createTime || '-' }}
        </ElDescriptionsItem>
      </ElDescriptions>
    </div>

    <template #footer>
      <ElButton @click="visible = false">关闭</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.detail-container {
  max-height: 650px;
  overflow-y: auto;
  padding-right: 8px;
}
</style>
