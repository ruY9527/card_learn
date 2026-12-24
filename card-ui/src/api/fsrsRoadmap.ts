import request from './request'

export interface FsrsGradeOption {
  grade: number
  label: string
  intervalDays: number
  nextStability: number
  nextDifficulty: number
}

export interface FsrsCardPreviewVO {
  cardId: number
  schedulerAlgorithm: string
  desiredRetention: number
  currentRetrievabilityPercent: number
  currentStability?: number
  currentDifficulty?: number
  currentState: string
  options: FsrsGradeOption[]
}

export interface FsrsForecastVO {
  forecastDays: number
  simulatedRetention: number
  totalTrackedCards: number
  avgDailyDue: number
  dailyItems: { date: string; estimatedDueCount: number; expectedAvgRetentionPercent: number }[]
}

export interface FsrsSettingsVO {
  schedulerAlgorithm: string
  desiredRetention: number
  migratedCardCount: number
  totalProgressCount: number
}

export interface RoadmapMilestoneVO {
  milestoneId: number
  weekIndex: number
  startDate: string
  endDate: string
  subjectId: number
  subjectName?: string
  chapterId?: number
  chapterName?: string
  targetCards: number
  completedCards: number
  status: string
}

export interface RoadmapDetailVO {
  roadmapId: number
  title: string
  targetExamDate: string
  daysToExam: number
  subjectIds: number[]
  dailyNewCards: number
  dailyMinutes: number
  sprintReserveDays: number
  totalTargetCards: number
  totalCompletedCards: number
  completionRatePercent: number
  overloaded: boolean
  suggestedDailyNewCards: number
  paceStatus: string
  behindCards: number
  status: string
  milestones: RoadmapMilestoneVO[]
}

export interface RoadmapTodayVO {
  hasActiveRoadmap: boolean
  roadmapId?: number
  roadmapTitle?: string
  daysToExam?: number
  currentWeekIndex?: number
  dailyNewTarget?: number
  todayDueReviewCount: number
  paceStatus?: string
  newCards: {
    cardId: number
    subjectId: number
    subjectName?: string
    chapterId?: number
    chapterName?: string
    frontContent: string
    cardType: string
  }[]
}

export const previewFsrsCard = (cardId: number) =>
  request.get<any, { data: FsrsCardPreviewVO }>(`/learning/fsrs/preview/${cardId}`)

export const getFsrsForecast = (params: { days?: number; simulateRetention?: number }) =>
  request.get<any, { data: FsrsForecastVO }>('/learning/fsrs/retention-forecast', { params })

export const migrateToFsrs = (desiredRetention = 0.90) =>
  request.post<any, { data: { migratedCount: number; schedulerAlgorithm: string; desiredRetention: number } }>(
    '/learning/fsrs/migrate',
    { desiredRetention }
  )

export const getFsrsSettings = () =>
  request.get<any, { data: FsrsSettingsVO }>('/learning/fsrs/settings')

export const updateFsrsSettings = (data: { schedulerAlgorithm?: string; desiredRetention?: number }) =>
  request.put<any, { data: FsrsSettingsVO }>('/learning/fsrs/settings', data)

export const createRoadmap = (data: {
  title?: string
  targetExamDate: string
  subjectIds: number[]
  dailyNewCards: number
  dailyMinutes?: number
  sprintReserveDays: number
}) => request.post<any, { data: RoadmapDetailVO }>('/learning/roadmap', data)

export const getActiveRoadmap = () =>
  request.get<any, { data: RoadmapDetailVO | null }>('/learning/roadmap/active')

export const getTodayRoadmapTasks = () =>
  request.get<any, { data: RoadmapTodayVO }>('/learning/roadmap/today')

export const replanRoadmap = (data?: { targetExamDate?: string; dailyNewCards?: number; sprintReserveDays?: number }) =>
  request.post<any, { data: RoadmapDetailVO }>('/learning/roadmap/replan', data || {})

export const deleteRoadmap = (roadmapId: number) =>
  request.delete(`/learning/roadmap/${roadmapId}`)

export interface RoadmapListItemVO {
  roadmapId: number
  title: string
  targetExamDate: string
  daysToExam: number
  status: string
  dailyNewCards: number
  sprintReserveDays: number
  totalTargetCards: number
  totalCompletedCards: number
  completionRatePercent: number
  createTime?: string
}

export interface IcsExportVO {
  fileName: string
  content: string
  mimeType: string
  eventCount: number
}

export const listRoadmaps = () =>
  request.get<any, { data: RoadmapListItemVO[] }>('/learning/roadmap/list')

export const activateRoadmap = (roadmapId: number) =>
  request.post<any, { data: RoadmapDetailVO }>(`/learning/roadmap/${roadmapId}/activate`)

export const exportRoadmapIcs = () =>
  request.get<any, { data: IcsExportVO }>('/learning/roadmap/export-ics')

export interface FsrsCalibrateResultVO {
  calibrated: boolean
  sampleCount: number
  minRequiredSamples: number
  observedRetentionPercent: number
  baselineLoss: number
  calibratedLoss: number
  stabilityScaleFactor: number
  calibratedAt?: string
  message: string
}

export const calibrateFsrs = () =>
  request.post<any, { data: FsrsCalibrateResultVO }>('/learning/fsrs/calibrate')
