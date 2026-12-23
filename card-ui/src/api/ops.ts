import request from './request'

export interface OpsOverviewVO {
  active: {
    dau: number
    todaySwipeCount: number
    todayFocusCount: number
  }
  algorithm: {
    sm2Users: number
    fsrsUsers: number
    sm2Percent: number
    fsrsPercent: number
    calibratedUsers: number
  }
  ai: {
    last7DaysCalls: number
    last7DaysTokens: number
    last7DaysFailedOrDegraded: number
    failureDegradeRatePercent: number
    dailyUsage: {
      date: string
      callCount: number
      failedCount: number
      totalTokens: number
    }[]
  }
  backlog: {
    pendingCardDrafts: number
    pendingGraphEdges: number
    pendingFeedback: number
    totalPending: number
  }
  generatedAt: string
}

export const getOpsOverview = () => {
  return request.get<any, { data: OpsOverviewVO }>('/admin/ops/overview')
}
