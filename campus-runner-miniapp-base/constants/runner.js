/**
 * 跑腿员申请常量。
 */

const RUNNER_STATUS = {
  NOT_APPLIED: 0,
  AUDITING: 1,
  CERTIFIED: 2,
  REJECTED: 3,
  FROZEN: 4
}

const AUDIT_STATUS = {
  PENDING: 0,
  APPROVED: 1,
  REJECTED: 2,
  CANCELED: 3
}

const RUNNER_STATUS_TEXT = {
  0: '未申请',
  1: '审核中',
  2: '已认证',
  3: '已拒绝',
  4: '已冻结'
}

const AUDIT_STATUS_TEXT = {
  0: '待审核',
  1: '审核通过',
  2: '审核拒绝',
  3: '已撤销'
}

function getRunnerStatusText(status) {
  return RUNNER_STATUS_TEXT[status] || '未知状态'
}

function getAuditStatusText(status) {
  if (status === undefined || status === null) return '暂无申请'
  return AUDIT_STATUS_TEXT[status] || '未知状态'
}

function canApplyRunner(runnerStatus) {
  return runnerStatus === RUNNER_STATUS.NOT_APPLIED || runnerStatus === RUNNER_STATUS.REJECTED
}

module.exports = {
  RUNNER_STATUS,
  AUDIT_STATUS,
  RUNNER_STATUS_TEXT,
  AUDIT_STATUS_TEXT,
  getRunnerStatusText,
  getAuditStatusText,
  canApplyRunner
}