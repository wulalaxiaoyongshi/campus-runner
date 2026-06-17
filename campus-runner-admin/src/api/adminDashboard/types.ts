export type AdminDashboardOverviewVO = {
  todayOrderCount: number
  todayCompletedOrderCount: number
  waitingAcceptOrderCount: number
  processingComplaintCount: number
  pendingRunnerApplicationCount: number
  pendingWithdrawCount: number
  todayPlatformIncome: number | string
}
