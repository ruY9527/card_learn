import request from './request'

export interface ShortcutItemConfig {
  key: string
  path: string
  icon: string
  title: string
  desc: string
  enabled: boolean
  primary: boolean
  sortOrder: number
}

export interface FocusPresetConfig {
  minutes: number
  label: string
}

export interface RoadmapTemplateConfig {
  id: string
  title: string
  targetExamDate: string
  dailyNewCards: number
  sprintReserveDays: number
  description: string
}

export interface LearnPlatformConfig {
  shortcuts: ShortcutItemConfig[]
  focus: {
    minAwardMinutes: number
    dailyAwardLimit: number
    awardExp: number
    dailyGoalMinutes: number
    presets: FocusPresetConfig[]
  }
  quiz: {
    defaultCount: number
    defaultTimeLimitMinutes: number
    defaultSyncToSm2: boolean
  }
  sprintRisk: {
    defaultTopK: number
    cheatSheetTopK: number
    highRiskThreshold: number
    mediumRiskThreshold: number
  }
  audio: {
    defaultLimit: number
    defaultRate: number
    defaultPauseSeconds: number
    sortStrategy: 'DIFFICULTY_DESC' | 'LATEST_DESC' | 'RANDOM'
  }
  roadmap: {
    defaultDailyNewCards: number
    defaultSprintReserveDays: number
    templates: RoadmapTemplateConfig[]
  }
  community: {
    allowPublicDeck: boolean
    allowCreateGroup: boolean
    maxCardsPerDeck: number
    defaultGroupMaxMembers: number
  }
}

export const getAdminLearnConfig = () =>
  request.get<any, { data: LearnPlatformConfig }>('/system/learn-config')

export const updateAdminLearnConfig = (data: LearnPlatformConfig) =>
  request.put<any, { data: LearnPlatformConfig }>('/system/learn-config', data)

export const resetAdminLearnConfig = () =>
  request.post<any, { data: LearnPlatformConfig }>('/system/learn-config/reset')

export const getLearnerPlatformConfig = () =>
  request.get<any, { data: LearnPlatformConfig }>('/learning/platform-config')

// ===== 卡组广场治理 =====
export interface AdminPlazaDeckItem {
  deckId: number
  userId: number
  ownerName: string
  deckName: string
  description?: string
  subjectId?: number | null
  coverTheme?: string
  isPublic: number
  shareCode?: string
  cloneCount: number
  subscriberCount: number
  ratingAvg: number
  ratingCount: number
  contentVersion: number
  cardCount: number
  createTime?: string
  updateTime?: string
}

export const adminListPlazaDecks = (params?: { isPublic?: number; subjectId?: number; keyword?: string }) =>
  request.get<any, { data: AdminPlazaDeckItem[] }>('/admin/plaza/decks', { params })

export const adminCreateOfficialDeck = (data: {
  deckName: string
  description?: string
  subjectId?: number
  coverTheme?: string
}) => request.post('/admin/plaza/decks/official', data)

export const adminUpdatePlazaDeck = (deckId: number, data: Record<string, any>) =>
  request.put(`/admin/plaza/decks/${deckId}`, data)

export const adminSetPlazaDeckVisibility = (deckId: number, isPublic: number) =>
  request.put(`/admin/plaza/decks/${deckId}/visibility`, { isPublic })

export const adminDeletePlazaDeck = (deckId: number) =>
  request.delete(`/admin/plaza/decks/${deckId}`)

// ===== 研友自习室治理 =====
export interface AdminStudyGroupItem {
  groupId: number
  groupName: string
  description?: string
  subjectId?: number | null
  inviteCode?: string
  ownerId: number
  ownerName: string
  maxMembers: number
  memberCount: number
  dailyTargetCards: number
  isPublic: number
  weeklyCheckins: number
  createTime?: string
}

export interface AdminGroupMemberItem {
  id: number
  userId: number
  nickname: string
  role: string
  joinedAt?: string
}

export const adminListStudyGroups = (params?: { isPublic?: number; subjectId?: number; keyword?: string }) =>
  request.get<any, { data: AdminStudyGroupItem[] }>('/admin/groups', { params })

export const adminUpdateStudyGroup = (groupId: number, data: Record<string, any>) =>
  request.put(`/admin/groups/${groupId}`, data)

export const adminListGroupMembers = (groupId: number) =>
  request.get<any, { data: AdminGroupMemberItem[] }>(`/admin/groups/${groupId}/members`)

export const adminRemoveGroupMember = (groupId: number, userId: number) =>
  request.delete(`/admin/groups/${groupId}/members/${userId}`)

export const adminDissolveStudyGroup = (groupId: number) =>
  request.delete(`/admin/groups/${groupId}`)

// ===== 知识图谱管理 =====
export interface CardPairSuggestionVO {
  sourceCardId: number
  targetCardId: number
  sourceTitle?: string
  targetTitle?: string
  similarity: number
  suggestedEdgeType?: string
  reason?: string
}

export const adminAddKnowledgeEdge = (data: {
  sourceCardId: number
  targetCardId: number
  edgeType: string
  weight?: number
  reason?: string
}) => request.post('/content/graph/edges', data)

export const adminDeleteKnowledgeEdge = (edgeId: number) =>
  request.delete(`/content/graph/edges/${edgeId}`)

export const adminSuggestKnowledgeEdges = (subjectId: number, minSimilarity = 0.35, limit = 20) =>
  request.get<any, { data: CardPairSuggestionVO[] }>(`/content/graph/suggest-edges/${subjectId}`, {
    params: { minSimilarity, limit }
  })

export const adminRebuildGraphEmbeddings = (subjectId?: number) =>
  request.post<any, { data: any }>('/content/graph/embeddings/rebuild', null, {
    params: subjectId ? { subjectId } : undefined
  })

// ===== 真题单题维护 =====
export interface AdminExamQuestionItem {
  questionId: number
  paperId: number
  subjectId?: number
  questionNo: number
  questionType: string
  stem: string
  optionsJson?: string
  answer: string
  analysis?: string
  score: number
  difficultyLevel: number
}

export const adminListExamQuestions = (paperId: number) =>
  request.get<any, { data: AdminExamQuestionItem[] }>(`/content/exam/papers/${paperId}/questions`)

export const adminUpdateExamQuestion = (questionId: number, data: Partial<AdminExamQuestionItem>) =>
  request.put(`/content/exam/questions/${questionId}`, data)

export const adminDeleteExamQuestion = (questionId: number) =>
  request.delete(`/content/exam/questions/${questionId}`)

// ===== 全站学习活跃监控 =====
export interface AdminLearningActivityStats {
  focus: {
    totalSessions: number
    completedSessions: number
    totalMinutes: number
    todayMinutes: number
    activeUsers: number
    completionRate: number
  }
  quiz: {
    totalSessions: number
    todaySessions: number
    avgScore: number
  }
  exam: {
    totalAttempts: number
    submittedAttempts: number
    avgScoreRate: number
  }
  roadmap: {
    totalRoadmaps: number
    activeRoadmaps: number
  }
  trend7d: {
    date: string
    label: string
    focusMinutes: number
    focusSessions: number
    quizSessions: number
    examAttempts: number
  }[]
}

export const getAdminLearningActivityStats = () =>
  request.get<any, { data: AdminLearningActivityStats }>('/admin/learning/activity-stats')
