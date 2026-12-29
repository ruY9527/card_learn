// v2.7 三端齐平 API Service（覆盖 v1.9 - v2.3 契约）
// 复用 HttpService（自动附加本地 token，EnvConfig 按 BuildProfile.isDebugMode() 切换环境）。
// 所有 JSON 字段名与后端 VO/DTO 严格逐字一致。

// ---------- v1.9 FSRS-4.5 ----------
export class V2GradeOption {
  grade: number = 0
  label: string = ''
  intervalDays: number = 0
  nextStability: number = 0
  nextDifficulty: number = 0
}

export class V2FsrsCardPreviewVO {
  cardId: number = 0
  schedulerAlgorithm: string = ''
  desiredRetention: number = 0
  currentRetrievabilityPercent: number = 0
  currentStability: number = 0
  currentDifficulty: number = 0
  currentState: string = ''
  options: V2GradeOption[] = []
}

export class V2DailyForecastItem {
  date: string = ''
  estimatedDueCount: number = 0
  expectedAvgRetentionPercent: number = 0
}

export class V2FsrsForecastVO {
  forecastDays: number = 0
  simulatedRetention: number = 0
  totalTrackedCards: number = 0
  avgDailyDue: number = 0
  dailyItems: V2DailyForecastItem[] = []
}

export class V2FsrsSettingsVO {
  schedulerAlgorithm: string = ''
  desiredRetention: number = 0
  migratedCardCount: number = 0
  totalProgressCount: number = 0
}

export class V2FsrsMigrateResultVO {
  migratedCount: number = 0
  schedulerAlgorithm: string = ''
  desiredRetention: number = 0
}

export class V2FsrsCalibrateResultVO {
  calibrated: boolean = false
  sampleCount: number = 0
  minRequiredSamples: number = 0
  observedRetentionPercent: number = 0
  baselineLoss: number = 0
  calibratedLoss: number = 0
  stabilityScaleFactor: number = 0
  calibratedAt: string = ''
  message: string = ''
}

// ---------- v1.9 备考路线图 ----------
export class V2TodayNewCardItem {
  cardId: number = 0
  subjectId: number = 0
  subjectName: string = ''
  chapterId: number = 0
  chapterName: string = ''
  frontContent: string = ''
  cardType: string = ''
}

export class V2RoadmapTodayVO {
  hasActiveRoadmap: boolean = false
  roadmapId: number = 0
  roadmapTitle: string = ''
  daysToExam: number = 0
  currentWeekIndex: number = 0
  dailyNewTarget: number = 0
  todayDueReviewCount: number = 0
  paceStatus: string = ''
  newCards: V2TodayNewCardItem[] = []
}

export class V2MilestoneVO {
  milestoneId: number = 0
  weekIndex: number = 0
  startDate: string = ''
  endDate: string = ''
  subjectId: number = 0
  subjectName: string = ''
  chapterId: number = 0
  chapterName: string = ''
  targetCards: number = 0
  completedCards: number = 0
  status: string = ''
}

export class V2RoadmapDetailVO {
  roadmapId: number = 0
  title: string = ''
  targetExamDate: string = ''
  daysToExam: number = 0
  subjectIds: number[] = []
  dailyNewCards: number = 0
  dailyMinutes: number = 0
  sprintReserveDays: number = 0
  totalTargetCards: number = 0
  totalCompletedCards: number = 0
  completionRatePercent: number = 0
  overloaded: boolean = false
  suggestedDailyNewCards: number = 0
  paceStatus: string = ''
  behindCards: number = 0
  status: string = ''
  lastReplannedAt: string = ''
  milestones: V2MilestoneVO[] = []
}

// ---------- v2.0 真题模考 ----------
export class V2ExamPaperVO {
  paperId: number = 0
  subjectId: number = 0
  title: string = ''
  examYear: number = 0
  paperType: string = ''
  durationMinutes: number = 0
  totalScore: number = 0
  questionCount: number = 0
  status: string = ''
  createTime: string = ''
  attemptCount: number = 0
  bestScore: number = 0
}

export class V2ExamQuestionVO {
  questionId: number = 0
  paperId: number = 0
  subjectId: number = 0
  chapterId: number = 0
  relatedCardId: number = 0
  questionNo: number = 0
  questionType: string = ''
  stem: string = ''
  optionsJson: string = ''
  score: number = 0
  difficultyLevel: number = 0
  userAnswer: string = ''
  answer: string = ''
  analysis: string = ''
  isCorrect: number = 0
  scoreAwarded: number = 0
  convertedCardId: number = 0
}

export class V2ExamStartVO {
  attemptId: number = 0
  paperId: number = 0
  title: string = ''
  durationMinutes: number = 0
  totalScore: number = 0
  startedAt: string = ''
  remainingSeconds: number = 0
  questions: V2ExamQuestionVO[] = []
}

export class V2TypeAccuracyItem {
  questionType: string = ''
  total: number = 0
  correct: number = 0
  accuracyPercent: number = 0
}

export class V2SubjectAccuracyItem {
  subjectId: number = 0
  total: number = 0
  correct: number = 0
  accuracyPercent: number = 0
}

export class V2ExamReportVO {
  attemptId: number = 0
  paperId: number = 0
  title: string = ''
  obtainedScore: number = 0
  totalScore: number = 0
  correctCount: number = 0
  wrongCount: number = 0
  pendingEssayCount: number = 0
  spentSeconds: number = 0
  submittedAt: string = ''
  typeAccuracies: V2TypeAccuracyItem[] = []
  subjectAccuracies: V2SubjectAccuracyItem[] = []
  questions: V2ExamQuestionVO[] = []
}

export class V2ExamAttemptSummaryVO {
  attemptId: number = 0
  paperId: number = 0
  paperTitle: string = ''
  status: string = ''
  obtainedScore: number = 0
  totalScore: number = 0
  correctCount: number = 0
  wrongCount: number = 0
  spentSeconds: number = 0
  startedAt: string = ''
  submittedAt: string = ''
}

// ---------- v2.0 知识图谱 ----------
export class V2GraphNodeVO {
  cardId: number = 0
  subjectId: number = 0
  chapterId: number = 0
  title: string = ''
  difficultyLevel: number = 0
  masteryStatus: number = 0
  depth: number = 0
}

export class V2GraphEdgeVO {
  edgeId: number = 0
  sourceCardId: number = 0
  targetCardId: number = 0
  edgeType: string = ''
  weight: number = 0
  reason: string = ''
  sourceType: string = ''
}

export class V2KnowledgeGraphVO {
  centerCardId: number = 0
  subjectId: number = 0
  nodes: V2GraphNodeVO[] = []
  edges: V2GraphEdgeVO[] = []
}

export class V2SimilarCardVO {
  cardId: number = 0
  subjectId: number = 0
  chapterId: number = 0
  frontContent: string = ''
  similarity: number = 0
  source: string = ''
}

// ---------- v2.1 卡组广场与自习室 ----------
export class V2PlazaDeckVO {
  deckId: number = 0
  ownerId: number = 0
  subjectId: number = 0
  deckName: string = ''
  description: string = ''
  coverTheme: string = ''
  shareCode: string = ''
  cloneCount: number = 0
  subscriberCount: number = 0
  ratingAvg: number = 0
  ratingCount: number = 0
  contentVersion: number = 0
  hotScore: number = 0
  subscribed: boolean = false
  syncedVersion: number = 0
  myRating: number = 0
  hasUpdate: boolean = false
  updateTime: string = ''
}

export class V2StudyGroupVO {
  groupId: number = 0
  groupName: string = ''
  description: string = ''
  subjectId: number = 0
  inviteCode: string = ''
  ownerId: number = 0
  maxMembers: number = 0
  memberCount: number = 0
  dailyTargetCards: number = 0
  isPublic: number = 0
  joined: boolean = false
  createTime: string = ''
}

export class V2RankItem {
  rank: number = 0
  userId: number = 0
  checkinDays: number = 0
  totalCards: number = 0
  checkedInToday: boolean = false
}

export class V2GroupRankingVO {
  groupId: number = 0
  totalMembers: number = 0
  todayCheckinCount: number = 0
  todayCheckinRatePercent: number = 0
  rankings: V2RankItem[] = []
}

// ---------- v2.2 语音听背 / v2.3 考前高危预测 ----------
export class V2AudioPlaylistItemVO {
  cardId: number = 0
  subjectId: number = 0
  chapterId: number = 0
  frontSpeech: string = ''
  backSpeech: string = ''
  pauseSeconds: number = 0
}

export class V2RiskCardItem {
  cardId: number = 0
  subjectId: number = 0
  frontContent: string = ''
  backContent: string = ''
  riskScore: number = 0
  riskLevel: string = ''
  retrievabilityPercent: number = 0
  failStreak: number = 0
}

export class V2SprintRiskReportVO {
  totalReturned: number = 0
  highRiskCount: number = 0
  mediumRiskCount: number = 0
  items: V2RiskCardItem[] = []
}

// ---------- 动态对象轻量接口 ----------
export interface V2MapResult {
  code: number
  message?: string
  data?: Record<string, Object>
}


export class V3TutorSessionVO {
  sessionId: number = 0
  cardId: number = 0
  subjectId: number = 0
  title: string = ''
  mode: string = ''
  messageCount: number = 0
  lastActiveAt: string = ''
  createTime: string = ''
}

export class V3RagSourceVO {
  cardId: number = 0
  frontTitle: string = ''
  relationType: string = ''
}

export class V3TutorMessageVO {
  messageId: number = 0
  sessionId: number = 0
  role: string = ''
  content: string = ''
  ragSources: V3RagSourceVO[] = []
  modelName: string = ''
  tokenUsed: number = 0
  createTime: string = ''
}

export class V3TutorReplyVO {
  sessionId: number = 0
  userMessage: V3TutorMessageVO = new V3TutorMessageVO()
  assistantMessage: V3TutorMessageVO = new V3TutorMessageVO()
  degraded: boolean = false
  degradeReason: string = ''
  remainingToday: number = 0
  messageCount: number = 0
}

export class V3FocusMemberVO {
  userId: number = 0
  nickname: string = ''
  avatar: string = ''
  subjectId: number = 0
  status: string = ''
  remainingMinutes: number = 0
  plannedMinutes: number = 0
  cheerCount: number = 0
}

export class V3GroupPresenceVO {
  groupId: number = 0
  focusingCount: number = 0
  members: V3FocusMemberVO[] = []
}

export class V3GroupCheerVO {
  groupId: number = 0
  targetUserId: number = 0
  counted: boolean = false
  cheerCount: number = 0
  message: string = ''
}

// ---------- v3.2 + v3.3 路线图 / 错题周报 / 晨报 / 多维筛卡 VO（字段名逐字对齐后端） ----------
export class V3RoadmapListItemVO {
  roadmapId: number = 0
  title: string = ''
  targetExamDate: string = ''
  daysToExam: number = 0
  status: string = ''
  dailyNewCards: number = 0
  sprintReserveDays: number = 0
  totalTargetCards: number = 0
  totalCompletedCards: number = 0
  completionRatePercent: number = 0
  createTime: string = ''
}

export class V3RoadmapMilestoneVO {
  milestoneId: number = 0
  weekIndex: number = 0
  startDate: string = ''
  endDate: string = ''
  subjectId: number = 0
  subjectName: string = ''
  chapterId: number = 0
  chapterName: string = ''
  targetCards: number = 0
  completedCards: number = 0
  status: string = ''
}

export class V3RoadmapDetailVO {
  roadmapId: number = 0
  title: string = ''
  targetExamDate: string = ''
  daysToExam: number = 0
  subjectIds: number[] = []
  dailyNewCards: number = 0
  dailyMinutes: number = 0
  sprintReserveDays: number = 0
  totalTargetCards: number = 0
  totalCompletedCards: number = 0
  completionRatePercent: number = 0
  overloaded: boolean = false
  suggestedDailyNewCards: number = 0
  paceStatus: string = ''
  behindCards: number = 0
  status: string = ''
  lastReplannedAt: string = ''
  milestones: V3RoadmapMilestoneVO[] = []
}

export class V3IcsExportVO {
  fileName: string = ''
  content: string = ''
  mimeType: string = ''
  eventCount: number = 0
}

export class V3WrongWeeklyDigestVO {
  rangeStart: string = ''
  rangeEnd: string = ''
  totalWrongCount: number = 0
  recentWrongCount: number = 0
  repeatFailCount: number = 0
  suggestedDailyCards: number = 0
  advice: string = ''
}

export class V3DailyBriefingVO {
  date: string = ''
  hasActiveRoadmap: boolean = false
  roadmapTitle: string = ''
  daysToExam: number = 0
  todayDueReviewCount: number = 0
  todayNewCardCount: number = 0
  recentWrongCount: number = 0
  currentStreak: number = 0
  advice: string = ''
  highRiskCards: V3BriefingHighRiskCardVO[] = []
}

export class V3BriefingHighRiskCardVO {
  cardId: number = 0
  subjectId: number = 0
  frontContent: string = ''
  riskScore: number = 0
  riskLevel: string = ''
  failStreak: number = 0
}

export class V3SmartFilterCardVO {
  cardId: number = 0
  subjectId: number = 0
  chapterId: number = 0
  cardType: string = ''
  frontContent: string = ''
  backContent: string = ''
  difficultyLevel: number = 0
  status: number = 0
  failStreak: number = 0
  clozeCount: number = 0
}

export class V3WeakTagVO {
  tagId: number = 0
  tagName: string = ''
  subjectId: number = 0
  totalCards: number = 0
  learnedCards: number = 0
  masteredCards: number = 0
  weakCards: number = 0
  masteryRatePercent: number = 0
  avgRetrievabilityPercent: number = 0
}

export class V3UnifiedSearchVO {
  keyword: string = ''
  cards: V3SearchCardHitVO[] = []
  chapters: V3SearchChapterHitVO[] = []
  questions: V3SearchQuestionHitVO[] = []
}

export class V3SearchCardHitVO {
  cardId: number = 0
  subjectId: number = 0
  chapterId: number = 0
  cardType: string = ''
  frontContent: string = ''
}

export class V3SearchChapterHitVO {
  chapterId: number = 0
  subjectId: number = 0
  chapterName: string = ''
  description: string = ''
}

export class V3SearchQuestionHitVO {
  questionId: number = 0
  paperId: number = 0
  paperTitle: string = ''
  subjectId: number = 0
  questionType: string = ''
  stem: string = ''
}
