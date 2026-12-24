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

export interface SlowApiVO {
  requestMethod: string
  requestUrl: string
  requestCount: number
  avgExecutionTimeMs: number
  maxExecutionTimeMs: number
  errorCount: number
  errorRatePercent: number
}

export interface RateLimitStatusVO {
  limitPerMinute: number
  windowSeconds: number
  blockedLast1Hour: number
  failOpenTotal: number
  protectedPaths: string[]
}

export const getOpsOverview = () => {
  return request.get<any, { data: OpsOverviewVO }>('/admin/ops/overview')
}

export const getSlowApis = (limit = 10) => {
  return request.get<any, { data: SlowApiVO[] }>('/admin/ops/slow-apis', { params: { limit } })
}

export const getRateLimitStatus = () => {
  return request.get<any, { data: RateLimitStatusVO }>('/admin/ops/rate-limit-status')
}
